package com.mathmentor.problem;

import java.util.UUID;

import com.mathmentor.common.ApiException;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Problems are private to the user who created them. Every lookup is scoped to the owner,
 * so someone else's problem is reported as not found rather than forbidden.
 */
@Service
public class ProblemService {

	static final int MAX_PAGE_SIZE = 100;

	private final ProblemRepository problems;

	public ProblemService(ProblemRepository problems) {
		this.problems = problems;
	}

	@Transactional
	public Problem create(UUID userId, CreateProblemRequest request) {
		String title = (request.title() == null || request.title().isBlank()) ? null : request.title().strip();
		return this.problems.save(new Problem(userId, title, request.inputLatex().strip()));
	}

	/** Newest first. Out-of-range paging values are clamped instead of rejected. */
	@Transactional(readOnly = true)
	public Page<Problem> list(UUID userId, int page, int size) {
		PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
				Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id")));
		return this.problems.findByUserId(userId, pageRequest);
	}

	@Transactional(readOnly = true)
	public Problem get(UUID userId, UUID problemId) {
		return this.problems.findByIdAndUserId(problemId, userId).orElseThrow(() -> ApiException.notFound("Problem"));
	}

	@Transactional
	public void setTopic(UUID userId, UUID problemId, String topic) {
		get(userId, problemId).setTopic(topic);
	}

	@Transactional
	public void delete(UUID userId, UUID problemId) {
		this.problems.delete(get(userId, problemId));
	}

}
