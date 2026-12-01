package com.mathmentor.practice;

import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Reads how a user is doing in practice, per topic, in one query. */
@Repository
public class PracticeProgressRepository {

	private static final String PER_TOPIC = """
			SELECT s.topic,
			       count(DISTINCT q.id)                                    AS questions,
			       count(DISTINCT a.question_id)                           AS attempted,
			       count(DISTINCT a.question_id) FILTER (WHERE a.correct)  AS solved,
			       count(DISTINCT q.id) FILTER (WHERE first.correct)       AS solved_first_try
			FROM practice_sets s
			JOIN practice_questions q ON q.practice_set_id = s.id
			LEFT JOIN practice_attempts a ON a.question_id = q.id
			LEFT JOIN LATERAL (SELECT x.correct
			                   FROM practice_attempts x
			                   WHERE x.question_id = q.id
			                   ORDER BY x.created_at, x.id
			                   LIMIT 1) first ON true
			WHERE s.user_id = ?
			GROUP BY s.topic""";

	private final JdbcTemplate jdbcTemplate;

	public PracticeProgressRepository(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	/**
	 * @param questions questions generated for the user in this topic
	 * @param attempted questions answered at least once
	 * @param solved questions eventually answered correctly
	 * @param solvedFirstTry questions answered correctly on the first attempt
	 */
	public record TopicProgress(PracticeTopic topic, long questions, long attempted, long solved,
			long solvedFirstTry) {
	}

	public List<TopicProgress> findByUser(UUID userId) {
		return this.jdbcTemplate.query(PER_TOPIC,
				(row, index) -> new TopicProgress(PracticeTopic.valueOf(row.getString("topic")),
						row.getLong("questions"), row.getLong("attempted"), row.getLong("solved"),
						row.getLong("solved_first_try")),
				userId);
	}

}
