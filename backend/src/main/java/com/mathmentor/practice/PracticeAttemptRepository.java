package com.mathmentor.practice;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PracticeAttemptRepository extends JpaRepository<PracticeAttempt, UUID> {

	List<PracticeAttempt> findByUserIdAndQuestionIdOrderByCreatedAtDesc(UUID userId, UUID questionId);

	/** Every attempt on the given questions, for building per-question summaries. */
	List<PracticeAttempt> findByQuestionIdIn(Collection<UUID> questionIds);

	/** Per practice set: its id, how many questions it has, and how many have been solved. */
	@Query("""
			select q.practiceSet.id as setId, count(distinct q.id) as questions,
			       count(distinct case when a.correct = true then q.id end) as solved
			from PracticeQuestion q left join PracticeAttempt a on a.questionId = q.id
			where q.practiceSet.id in :setIds
			group by q.practiceSet.id""")
	List<SetCounts> countBySet(@Param("setIds") Collection<UUID> setIds);

	interface SetCounts {

		UUID getSetId();

		long getQuestions();

		long getSolved();

	}

}
