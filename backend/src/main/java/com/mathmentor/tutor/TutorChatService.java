package com.mathmentor.tutor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mathmentor.ai.AiDeclinedException;
import com.mathmentor.ai.AiUnavailableException;
import com.mathmentor.ai.ChatTurn;
import com.mathmentor.ai.TutorModel;
import com.mathmentor.common.ApiException;
import com.mathmentor.problem.Problem;
import com.mathmentor.problem.ProblemRepository;
import com.mathmentor.problem.ProblemService;
import com.mathmentor.solution.Solution;
import com.mathmentor.solution.SolutionRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Conversations between a student and the tutor. A session belongs to one user and may be
 * about one of their problems, in which case the tutor is given that problem and the
 * engine's solutions of it.
 */
@Service
public class TutorChatService {

	static final int MAX_PAGE_SIZE = 100;

	/** A conversation this long has lost its thread; the student should start a new one. */
	static final int MAX_MESSAGES_PER_SESSION = 200;

	/** How much of the conversation the model is shown. Older messages are left out. */
	static final int HISTORY_WINDOW = 40;

	private static final int TITLE_LENGTH = 60;

	static final String INSTRUCTIONS = """
			You are MathMentor, a mathematics tutor talking with a student. Your aim is that the \
			student can solve this kind of problem alone next time, so help them think rather than \
			handing over answers: when they are working on a problem, start with a question or a hint \
			about the next step, and give more only when they ask for it or are clearly stuck. When \
			they ask for the full solution or to check their work, give it directly.

			Never calculate results yourself. Language models make arithmetic and algebra mistakes \
			that look convincing, and a student cannot tell. Every result you state must come from \
			the compute tool or from the engine results given below. If the tool reports an error, \
			tell the student what the engine could not do; do not fill the gap with your own working. \
			If a result is marked as not verified, say so. You may reason about method, explain why a \
			step is valid, and point out where a student's own working goes wrong, checking their \
			claimed results with the tool.

			Keep replies short and in plain language suited to a school or early university student. \
			Write mathematics as LaTeX, inline between \\( and \\) and displayed between \\[ and \\]. \
			Stay on mathematics and how to learn it; if asked about something else, say briefly that \
			you can only help with mathematics.""";

	private final ChatSessionRepository sessions;

	private final ChatMessageRepository messages;

	private final ProblemService problemService;

	private final ProblemRepository problems;

	private final SolutionRepository solutions;

	private final TutorModel tutorModel;

	private final MathEngineTool mathEngineTool;

	private final TransactionTemplate transaction;

	public TutorChatService(ChatSessionRepository sessions, ChatMessageRepository messages,
			ProblemService problemService, ProblemRepository problems, SolutionRepository solutions,
			TutorModel tutorModel, MathEngineTool mathEngineTool, TransactionTemplate transaction) {
		this.sessions = sessions;
		this.messages = messages;
		this.problemService = problemService;
		this.problems = problems;
		this.solutions = solutions;
		this.tutorModel = tutorModel;
		this.mathEngineTool = mathEngineTool;
		this.transaction = transaction;
	}

	public ChatSession create(UUID userId, CreateChatSessionRequest request) {
		if (request.problemId() != null) {
			// Throws "not found" unless the problem exists and belongs to this user.
			this.problemService.get(userId, request.problemId());
		}
		String title = (request.title() == null || request.title().isBlank()) ? null : request.title().strip();
		return this.sessions.save(new ChatSession(userId, request.problemId(), title));
	}

	/** Newest first. Out-of-range paging values are clamped instead of rejected. */
	public Page<ChatSession> list(UUID userId, int page, int size) {
		return this.sessions.findByUserId(userId, PageRequest.of(Math.max(page, 0),
				Math.clamp(size, 1, MAX_PAGE_SIZE), Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id"))));
	}

	public ChatSession get(UUID userId, UUID sessionId) {
		return this.sessions.findByIdAndUserId(sessionId, userId)
			.orElseThrow(() -> ApiException.notFound("Chat session"));
	}

	public List<ChatMessage> messages(UUID userId, UUID sessionId) {
		return this.messages.findBySessionIdOrderByPositionAsc(get(userId, sessionId).getId());
	}

	public void delete(UUID userId, UUID sessionId) {
		this.sessions.delete(get(userId, sessionId));
	}

	/**
	 * Sends the student's message to the tutor and stores both it and the reply. If the
	 * tutor cannot answer, nothing is stored, so the student can simply send it again.
	 * <p>
	 * The model call happens outside any transaction; it can take many seconds.
	 */
	public ChatSessionResponse.Exchange send(UUID userId, UUID sessionId, SendChatMessageRequest request) {
		ChatSession session = get(userId, sessionId);
		String content = request.content().strip();
		List<ChatMessage> earlier = this.messages.findBySessionIdOrderByPositionAsc(session.getId());
		requireRoom(earlier.size());

		List<ChatTurn> history = new ArrayList<>();
		for (ChatMessage message : earlier.subList(Math.max(0, earlier.size() - HISTORY_WINDOW), earlier.size())) {
			history.add((message.getRole() == ChatRole.USER) ? ChatTurn.user(message.getContent())
					: ChatTurn.tutor(message.getContent()));
		}
		history.add(ChatTurn.user(content));

		String reply;
		try {
			reply = this.tutorModel.reply(instructions(session), history, List.of(this.mathEngineTool.definition()),
					this.mathEngineTool);
		}
		catch (AiUnavailableException ex) {
			throw TutorErrors.from(ex);
		}
		catch (AiDeclinedException ex) {
			throw TutorErrors.from(ex);
		}

		return this.transaction.execute((status) -> {
			// Lock the session so a concurrent send cannot take the same positions.
			ChatSession locked = this.sessions.findForUpdate(sessionId, userId)
				.orElseThrow(() -> ApiException.notFound("Chat session"));
			int last = this.messages.findLastPosition(locked.getId());
			requireRoom(last);
			ChatMessage userMessage = this.messages
				.save(new ChatMessage(locked.getId(), last + 1, ChatRole.USER, content));
			ChatMessage tutorMessage = this.messages
				.save(new ChatMessage(locked.getId(), last + 2, ChatRole.ASSISTANT, reply));
			if (locked.getTitle() == null) {
				locked.setTitle((content.length() <= TITLE_LENGTH) ? content : content.substring(0, TITLE_LENGTH) + "…");
			}
			return new ChatSessionResponse.Exchange(ChatSessionResponse.ChatMessageResponse.from(userMessage),
					ChatSessionResponse.ChatMessageResponse.from(tutorMessage));
		});
	}

	private static void requireRoom(int messageCount) {
		if (messageCount + 2 > MAX_MESSAGES_PER_SESSION) {
			throw new ApiException(HttpStatus.CONFLICT, "CHAT_SESSION_FULL",
					"This conversation has reached its limit. Start a new one to continue.");
		}
	}

	/** The tutor's instructions, plus the problem under discussion and what the engine found. */
	String instructions(ChatSession session) {
		if (session.getProblemId() == null) {
			return INSTRUCTIONS;
		}
		Problem problem = this.problems.findByIdAndUserId(session.getProblemId(), session.getUserId()).orElse(null);
		if (problem == null) {
			return INSTRUCTIONS;
		}
		StringBuilder text = new StringBuilder(INSTRUCTIONS);
		text.append("\n\nThe student is working on this problem (LaTeX): ").append(problem.getInputLatex()).append('\n');
		List<Solution> found = this.solutions.findByProblemIdOrderByCreatedAtDesc(problem.getId());
		if (found.isEmpty()) {
			text.append("The math engine has not been run on it yet; use the compute tool when you need a result.\n");
		}
		else {
			text.append("Engine results for it, which the student may already have seen:\n");
			for (Solution solution : found) {
				text.append("\n").append(ExplanationService.describe(problem, solution));
			}
		}
		return text.toString();
	}

}
