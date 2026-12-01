package com.mathmentor.practice;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.mathmentor.common.ApiException;
import com.mathmentor.common.PageResponse;
import com.mathmentor.mathengine.MathEngineAnswerCheck;
import com.mathmentor.mathengine.MathEngineClient;
import com.mathmentor.mathengine.MathEngineErrors;
import com.mathmentor.mathengine.MathEnginePractice;
import com.mathmentor.mathengine.MathEngineRejectedException;
import com.mathmentor.mathengine.MathEngineUnavailableException;
import com.mathmentor.mathengine.MathOperation;
import com.mathmentor.practice.PracticeAttemptRepository.SetCounts;
import com.mathmentor.practice.PracticeResponses.AttemptResponse;
import com.mathmentor.practice.PracticeResponses.ProgressResponse;
import com.mathmentor.practice.PracticeResponses.QuestionResponse;
import com.mathmentor.practice.PracticeResponses.SetResponse;
import com.mathmentor.practice.PracticeResponses.TopicProgressResponse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Practice: sets of questions on a topic, and the student's answers to them.
 * <p>
 * Questions, their answers and the marking all come from the math engine. This class
 * stores them and decides what the student may see: a question's answer stays hidden
 * until they have solved it or used the attempts after which it is revealed.
 */
@Service
public class PracticeService {

	static final int MAX_PAGE_SIZE = 100;

	/** After this many wrong answers the correct one is shown. */
	static final int REVEAL_AFTER_ATTEMPTS = 3;

	/** A question accepts no more answers after this many. */
	static final int MAX_ATTEMPTS = 10;

	private final PracticeSetRepository sets;

	private final PracticeAttemptRepository attempts;

	private final PracticeProgressRepository progress;

	private final MathEngineClient mathEngine;

	public PracticeService(PracticeSetRepository sets, PracticeAttemptRepository attempts,
			PracticeProgressRepository progress, MathEngineClient mathEngine) {
		this.sets = sets;
		this.attempts = attempts;
		this.progress = progress;
		this.mathEngine = mathEngine;
	}

	/** Generates a new set. The engine call happens before anything is written. */
	public SetResponse create(UUID userId, CreatePracticeSetRequest request) {
		MathEnginePractice generated;
		try {
			generated = this.mathEngine.generatePractice(request.topic().wireName(),
					request.difficulty().name().toLowerCase(Locale.ROOT), request.countOrDefault());
		}
		catch (MathEngineRejectedException ex) {
			throw MathEngineErrors.from(ex);
		}
		catch (MathEngineUnavailableException ex) {
			throw MathEngineErrors.from(ex);
		}

		PracticeSet set = new PracticeSet(userId, request.topic(), request.difficulty());
		for (MathEnginePractice.Question question : generated.questions()) {
			set.addQuestion(MathOperation.valueOf(question.operation().toUpperCase(Locale.ROOT)), question.variable(),
					question.instruction(), question.questionLatex(), question.answerLatex());
		}
		PracticeSet saved = this.sets.save(set);
		return detail(saved, List.of());
	}

	/** Newest first, with how far the student has got in each set. */
	@Transactional(readOnly = true)
	public PageResponse<SetResponse> list(UUID userId, int page, int size) {
		Page<PracticeSet> found = this.sets.findByUserId(userId, PageRequest.of(Math.max(page, 0),
				Math.clamp(size, 1, MAX_PAGE_SIZE), Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id"))));
		Map<UUID, SetCounts> counts = found.isEmpty() ? Map.of()
				: this.attempts.countBySet(found.map(PracticeSet::getId).getContent())
					.stream()
					.collect(Collectors.toMap(SetCounts::getSetId, (count) -> count));
		return PageResponse.from(found, (set) -> {
			SetCounts count = counts.get(set.getId());
			return new SetResponse(set.getId(), set.getTopic(), set.getTopic().label(), set.getDifficulty(),
					(count != null) ? count.getQuestions() : 0, (count != null) ? count.getSolved() : 0,
					set.getCreatedAt(), null);
		});
	}

	@Transactional(readOnly = true)
	public SetResponse get(UUID userId, UUID setId) {
		PracticeSet set = find(userId, setId);
		List<UUID> questionIds = set.getQuestions().stream().map(PracticeQuestion::getId).toList();
		return detail(set, this.attempts.findByQuestionIdIn(questionIds));
	}

	public void delete(UUID userId, UUID setId) {
		this.sets.delete(find(userId, setId));
	}

	/**
	 * Marks an answer and records the attempt. An answer the engine cannot read is an
	 * error, not an attempt: a typo should not cost the student a try.
	 */
	public AttemptResponse attempt(UUID userId, UUID setId, UUID questionId, AttemptRequest request) {
		PracticeQuestion question = findQuestion(userId, setId, questionId);
		List<PracticeAttempt> earlier = this.attempts.findByUserIdAndQuestionIdOrderByCreatedAtDesc(userId,
				questionId);
		if (earlier.stream().anyMatch(PracticeAttempt::isCorrect)) {
			throw new ApiException(HttpStatus.CONFLICT, "ALREADY_SOLVED", "You have already solved this question.");
		}
		if (earlier.size() >= MAX_ATTEMPTS) {
			throw new ApiException(HttpStatus.CONFLICT, "NO_ATTEMPTS_LEFT",
					"This question has no attempts left. Try a new set.");
		}

		String answer = request.answerLatex().strip();
		MathEngineAnswerCheck check;
		try {
			check = this.mathEngine.checkAnswer(question.getOperation(), question.getQuestionLatex(), answer,
					question.getVariable());
		}
		catch (MathEngineRejectedException ex) {
			throw MathEngineErrors.from(ex);
		}
		catch (MathEngineUnavailableException ex) {
			throw MathEngineErrors.from(ex);
		}

		this.attempts.save(new PracticeAttempt(questionId, userId, answer, check.correct()));
		int attemptNumber = earlier.size() + 1;
		return new AttemptResponse(check.correct(), attemptNumber, check.correct() ? 0 : MAX_ATTEMPTS - attemptNumber,
				revealed(check.correct(), attemptNumber) ? question.getAnswerLatex() : null);
	}

	public ProgressResponse progress(UUID userId) {
		Map<PracticeTopic, PracticeProgressRepository.TopicProgress> byTopic = this.progress.findByUser(userId)
			.stream()
			.collect(Collectors.toMap(PracticeProgressRepository.TopicProgress::topic, (row) -> row));
		// Every topic is listed, including those not started, in a fixed order.
		List<TopicProgressResponse> topics = Arrays.stream(PracticeTopic.values()).map((topic) -> {
			PracticeProgressRepository.TopicProgress row = byTopic.get(topic);
			return (row != null)
					? new TopicProgressResponse(topic, topic.label(), row.questions(), row.attempted(), row.solved(),
							row.solvedFirstTry())
					: new TopicProgressResponse(topic, topic.label(), 0, 0, 0, 0);
		}).toList();
		return new ProgressResponse(topics, topics.stream().mapToLong(TopicProgressResponse::questions).sum(),
				topics.stream().mapToLong(TopicProgressResponse::attempted).sum(),
				topics.stream().mapToLong(TopicProgressResponse::solved).sum(),
				topics.stream().mapToLong(TopicProgressResponse::solvedFirstTry).sum());
	}

	private PracticeSet find(UUID userId, UUID setId) {
		return this.sets.findByIdAndUserId(setId, userId).orElseThrow(() -> ApiException.notFound("Practice set"));
	}

	private PracticeQuestion findQuestion(UUID userId, UUID setId, UUID questionId) {
		return this.sets.findWithQuestionsByIdAndUserId(setId, userId)
			.orElseThrow(() -> ApiException.notFound("Practice set"))
			.getQuestions()
			.stream()
			.filter((question) -> question.getId().equals(questionId))
			.findFirst()
			.orElseThrow(() -> ApiException.notFound("Question"));
	}

	private static boolean revealed(boolean solved, int attempts) {
		return solved || attempts >= REVEAL_AFTER_ATTEMPTS;
	}

	private static SetResponse detail(PracticeSet set, List<PracticeAttempt> attempts) {
		Map<UUID, List<PracticeAttempt>> byQuestion = attempts.stream()
			.collect(Collectors.groupingBy(PracticeAttempt::getQuestionId));
		List<QuestionResponse> questions = set.getQuestions()
			.stream()
			.sorted(Comparator.comparingInt(PracticeQuestion::getPosition))
			.map((question) -> {
				List<PracticeAttempt> own = byQuestion.getOrDefault(question.getId(), List.of());
				boolean solved = own.stream().anyMatch(PracticeAttempt::isCorrect);
				return new QuestionResponse(question.getId(), question.getPosition(), question.getInstruction(),
						question.getQuestionLatex(), own.size(), solved,
						revealed(solved, own.size()) ? question.getAnswerLatex() : null);
			})
			.toList();
		long solvedCount = questions.stream().filter(QuestionResponse::solved).count();
		return new SetResponse(set.getId(), set.getTopic(), set.getTopic().label(), set.getDifficulty(),
				questions.size(), solvedCount, set.getCreatedAt(), questions);
	}

}
