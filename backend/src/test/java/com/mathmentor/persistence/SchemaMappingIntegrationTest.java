package com.mathmentor.persistence;

import java.util.List;
import java.util.UUID;

import com.mathmentor.practice.Difficulty;
import com.mathmentor.practice.PracticeAttempt;
import com.mathmentor.practice.PracticeAttemptRepository;
import com.mathmentor.practice.PracticeSet;
import com.mathmentor.practice.PracticeSetRepository;
import com.mathmentor.practice.PracticeTopic;
import com.mathmentor.mathengine.MathOperation;
import com.mathmentor.problem.Problem;
import com.mathmentor.problem.ProblemRepository;
import com.mathmentor.solution.Solution;
import com.mathmentor.solution.SolutionRepository;
import com.mathmentor.solution.SolutionStatus;
import com.mathmentor.support.PostgresTestConfiguration;
import com.mathmentor.tutor.ChatMessage;
import com.mathmentor.tutor.ChatMessageRepository;
import com.mathmentor.tutor.ChatRole;
import com.mathmentor.tutor.ChatSession;
import com.mathmentor.tutor.ChatSessionRepository;
import com.mathmentor.user.User;
import com.mathmentor.user.UserRepository;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Checks that the entities that have no endpoints yet (solutions, chat, practice) really
 * round-trip through the schema in V2, and that the database enforces its own rules.
 * Starting the context already proves Hibernate's validation of every mapping.
 */
@SpringBootTest
@Import(PostgresTestConfiguration.class)
class SchemaMappingIntegrationTest {

	@Autowired
	UserRepository users;

	@Autowired
	ProblemRepository problems;

	@Autowired
	SolutionRepository solutions;

	@Autowired
	ChatSessionRepository chatSessions;

	@Autowired
	ChatMessageRepository chatMessages;

	@Autowired
	PracticeSetRepository practiceSets;

	@Autowired
	PracticeAttemptRepository practiceAttempts;

	@Autowired
	TransactionTemplate transaction;

	@Autowired
	JdbcTemplate jdbcTemplate;

	private User newUser() {
		return this.users.save(new User("mapping-" + UUID.randomUUID() + "@example.com", "hash", "Mapping Test"));
	}

	@Test
	void auditColumnsAreFilledIn() {
		User user = newUser();

		assertThat(user.getId()).isNotNull();
		assertThat(user.getCreatedAt()).isNotNull();
		assertThat(user.getUpdatedAt()).isNotNull();
	}

	@Test
	void solutionRoundTripsWithItsStepsAndConcepts() {
		Problem problem = this.problems.save(new Problem(newUser().getId(), null, "2x+5=15"));
		Solution solution = new Solution(problem.getId(), "SOLVE");
		solution.addStep("Subtract 5 from both sides.", "2x=10", true);
		solution.addStep("Divide both sides by 2.", "x=5", true);
		solution.complete("2 x + 5 = 15", "x", "x=5", true, "Substituted back in.");
		solution.setConcepts(List.of("linear equations", "inverse operations"));
		UUID id = this.solutions.save(solution).getId();

		this.transaction.executeWithoutResult((status) -> {
			Solution loaded = this.solutions.findById(id).orElseThrow();
			assertThat(loaded.getStatus()).isEqualTo(SolutionStatus.COMPLETED);
			assertThat(loaded.getFinalAnswerLatex()).isEqualTo("x=5");
			assertThat(loaded.isVerified()).isTrue();
			assertThat(loaded.getConcepts()).containsExactly("linear equations", "inverse operations");
			assertThat(loaded.getVariable()).isEqualTo("x");
			assertThat(loaded.getVerificationDetail()).isEqualTo("Substituted back in.");
			assertThat(loaded.getSteps()).extracting("stepNumber", "description", "expressionLatex")
				.containsExactly(tuple(1, "Subtract 5 from both sides.", "2x=10"),
						tuple(2, "Divide both sides by 2.", "x=5"));
		});
		assertThat(this.solutions.findByProblemIdOrderByCreatedAtDesc(problem.getId())).hasSize(1);
	}

	@Test
	void chatSessionKeepsItsMessagesInOrderAndSurvivesItsProblem() {
		User user = newUser();
		Problem problem = this.problems.save(new Problem(user.getId(), null, "x^2=4"));
		ChatSession session = this.chatSessions.save(new ChatSession(user.getId(), problem.getId(), "Square roots"));
		// Saved out of order: the stored position decides the order, not the time of saving.
		this.chatMessages.save(new ChatMessage(session.getId(), 2, ChatRole.ASSISTANT, "Because (-2)^2 is also 4."));
		this.chatMessages.save(new ChatMessage(session.getId(), 1, ChatRole.USER, "Why are there two answers?"));

		assertThat(this.chatMessages.findBySessionIdOrderByPositionAsc(session.getId())).extracting(ChatMessage::getRole)
			.containsExactly(ChatRole.USER, ChatRole.ASSISTANT);
		assertThat(this.chatMessages.findLastPosition(session.getId())).isEqualTo(2);
		assertThatThrownBy(
				() -> this.chatMessages.saveAndFlush(new ChatMessage(session.getId(), 2, ChatRole.USER, "Duplicate")))
			.isInstanceOf(DataIntegrityViolationException.class);

		this.problems.deleteById(problem.getId());

		ChatSession afterDelete = this.chatSessions.findByIdAndUserId(session.getId(), user.getId()).orElseThrow();
		assertThat(afterDelete.getProblemId()).isNull();
	}

	@Test
	void practiceSetRoundTripsWithQuestionsAndAttempts() {
		User user = newUser();
		PracticeSet set = new PracticeSet(user.getId(), PracticeTopic.LINEAR_EQUATIONS, Difficulty.EASY);
		set.addQuestion(MathOperation.SOLVE, "x", "Solve for x.", "x+1=3", "x=2");
		set.addQuestion(MathOperation.SOLVE, "x", "Solve for x.", "2x=8", "x=4");
		UUID setId = this.practiceSets.save(set).getId();

		UUID questionId = this.transaction.execute((status) -> {
			PracticeSet loaded = this.practiceSets.findByIdAndUserId(setId, user.getId()).orElseThrow();
			assertThat(loaded.getDifficulty()).isEqualTo(Difficulty.EASY);
			assertThat(loaded.getQuestions()).extracting("position", "answerLatex")
				.containsExactly(tuple(1, "x=2"),
						tuple(2, "x=4"));
			return loaded.getQuestions().get(0).getId();
		});

		this.practiceAttempts.save(new PracticeAttempt(questionId, user.getId(), "x=3", false));
		this.practiceAttempts.save(new PracticeAttempt(questionId, user.getId(), "x=2", true));

		assertThat(this.practiceAttempts.findByUserIdAndQuestionIdOrderByCreatedAtDesc(user.getId(), questionId))
			.hasSize(2);
	}

	@Test
	void deletingAUserDeletesEverythingTheyOwn() {
		User user = newUser();
		Problem problem = this.problems.save(new Problem(user.getId(), null, "x=1"));
		Solution solution = new Solution(problem.getId(), "SOLVE");
		solution.addStep("State the solution.", "x=1", false);
		this.solutions.save(solution);
		ChatSession session = this.chatSessions.save(new ChatSession(user.getId(), null, null));
		this.chatMessages.save(new ChatMessage(session.getId(), 1, ChatRole.USER, "Hello"));
		PracticeSet set = new PracticeSet(user.getId(), PracticeTopic.FACTORING, Difficulty.HARD);
		set.addQuestion(MathOperation.FACTOR, "x", "Factor completely.", "x^2-1", "(x-1)(x+1)");
		this.practiceSets.save(set);

		this.jdbcTemplate.update("DELETE FROM users WHERE id = ?", user.getId());

		assertThat(this.problems.findById(problem.getId())).isEmpty();
		assertThat(this.solutions.findById(solution.getId())).isEmpty();
		assertThat(this.chatSessions.findById(session.getId())).isEmpty();
		assertThat(this.practiceSets.findById(set.getId())).isEmpty();
		assertThat(this.jdbcTemplate.queryForObject(
				"SELECT (SELECT count(*) FROM solution_steps WHERE solution_id = ?) + (SELECT count(*) FROM chat_messages WHERE session_id = ?)",
				Integer.class, solution.getId(), session.getId()))
			.isZero();
	}

	@Test
	void theDatabaseRejectsValuesOutsideItsConstraints() {
		User user = newUser();

		assertThatThrownBy(() -> this.jdbcTemplate.update("UPDATE users SET role = 'TEACHER' WHERE id = ?", user.getId()))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> this.jdbcTemplate.update(
				"INSERT INTO users (email, password_hash, display_name) VALUES (?, 'hash', 'Duplicate')",
				user.getEmail().toUpperCase()))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> this.jdbcTemplate
			.update("INSERT INTO problems (user_id, input_latex) VALUES (?, '')", user.getId()))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

}
