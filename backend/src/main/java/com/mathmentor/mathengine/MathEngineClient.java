package com.mathmentor.mathengine;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.mathmentor.config.AppProperties;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * HTTP client for the Python math engine. This is the only class that knows the engine's
 * URL and wire format.
 */
@Component
public class MathEngineClient {

	private final RestClient restClient;

	public MathEngineClient(AppProperties properties) {
		AppProperties.MathEngine config = properties.mathEngine();
		SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(config.connectTimeout());
		requestFactory.setReadTimeout(config.readTimeout());
		this.restClient = RestClient.builder().baseUrl(config.baseUrl()).requestFactory(requestFactory).build();
	}

	/**
	 * Fetches the engine's health.
	 * @throws RestClientException if the engine is unreachable or answers with an error
	 */
	public MathEngineHealth health() {
		MathEngineHealth health = this.restClient.get().uri("/health").retrieve().body(MathEngineHealth.class);
		if (health == null) {
			throw new RestClientException("Math engine returned an empty health response");
		}
		return health;
	}

	/**
	 * Asks the engine to perform an operation on a problem.
	 * @param variable the variable to work with, or null to let the engine choose
	 * @throws MathEngineRejectedException if the engine cannot work the problem out
	 * @throws MathEngineUnavailableException if the engine is unreachable, busy or failed
	 */
	public MathEngineComputation compute(MathOperation operation, String latex, String variable) {
		MathEngineComputation computation = post("/v1/compute",
				new ComputeRequest(operation.wireName(), latex, variable), MathEngineComputation.class);
		if (computation.resultLatex() == null) {
			throw new MathEngineUnavailableException("Math engine returned an empty result", null);
		}
		return computation;
	}

	/**
	 * Asks the engine what a problem is and what can be done with it, without solving it.
	 * @throws MathEngineRejectedException if the engine cannot read the problem
	 * @throws MathEngineUnavailableException if the engine is unreachable, busy or failed
	 */
	public MathEngineInspection inspect(String latex) {
		MathEngineInspection inspection = post("/v1/inspect", new InspectRequest(latex), MathEngineInspection.class);
		if (inspection.kind() == null) {
			throw new MathEngineUnavailableException("Math engine returned an empty inspection", null);
		}
		return inspection;
	}

	/**
	 * Asks the engine for practice questions with verified answers.
	 * @param topic and difficulty in the engine's spelling (lower case)
	 * @throws MathEngineRejectedException if the engine cannot generate them
	 * @throws MathEngineUnavailableException if the engine is unreachable, busy or failed
	 */
	public MathEnginePractice generatePractice(String topic, String difficulty, int count) {
		MathEnginePractice practice = post("/v1/practice/generate", new PracticeRequest(topic, difficulty, count),
				MathEnginePractice.class);
		if (practice.questions().isEmpty()) {
			throw new MathEngineUnavailableException("Math engine returned no practice questions", null);
		}
		return practice;
	}

	/**
	 * Asks the engine whether an answer to a question is right.
	 * @throws MathEngineRejectedException if the answer cannot be read as mathematics
	 * @throws MathEngineUnavailableException if the engine is unreachable, busy or failed
	 */
	public MathEngineAnswerCheck checkAnswer(MathOperation operation, String questionLatex, String answerLatex,
			String variable) {
		MathEngineAnswerCheck check = post("/v1/practice/check",
				new CheckRequest(operation.wireName(), questionLatex, answerLatex, variable),
				MathEngineAnswerCheck.class);
		if (check.correct() == null) {
			throw new MathEngineUnavailableException("Math engine returned an empty answer check", null);
		}
		return check;
	}

	/**
	 * Asks the engine to sample a function of one variable for plotting.
	 * @throws MathEngineRejectedException if the expression cannot be plotted
	 * @throws MathEngineUnavailableException if the engine is unreachable, busy or failed
	 */
	public MathEnginePlot plot(String latex, double xMin, double xMax, int points) {
		MathEnginePlot plot = post("/v1/plot", new PlotRequest(latex, xMin, xMax, points), MathEnginePlot.class);
		if (plot.points() == null) {
			throw new MathEngineUnavailableException("Math engine returned an empty plot", null);
		}
		return plot;
	}

	private <T> T post(String path, Object body, Class<T> responseType) {
		try {
			return this.restClient.post()
				.uri(path)
				.contentType(MediaType.APPLICATION_JSON)
				.body(body)
				.exchange((request, response) -> {
					if (response.getStatusCode().is2xxSuccessful()) {
						T result = response.bodyTo(responseType);
						if (result == null) {
							throw new MathEngineUnavailableException("Math engine returned an empty response", null);
						}
						return result;
					}
					if (response.getStatusCode().value() == HttpStatus.UNPROCESSABLE_CONTENT.value()) {
						throw rejection(response.bodyTo(ErrorBody.class));
					}
					throw new MathEngineUnavailableException(
							"Math engine answered with HTTP " + response.getStatusCode().value(), null);
				});
		}
		catch (RestClientException ex) {
			throw new MathEngineUnavailableException("Math engine could not be reached", ex);
		}
	}

	private static MathEngineRejectedException rejection(ErrorBody body) {
		if (body == null || body.error() == null || body.error().code() == null) {
			// A 422 without our error shape is the engine's request validation, which only a
			// bug in this client can trigger; the user still gets a usable message.
			return new MathEngineRejectedException("CANNOT_COMPUTE", "The math engine could not read this problem.");
		}
		return new MathEngineRejectedException(body.error().code(), body.error().message());
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	private record ComputeRequest(String operation, String latex, String variable) {
	}

	private record InspectRequest(String latex) {
	}

	private record PracticeRequest(String topic, String difficulty, int count) {
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	private record CheckRequest(String operation, @JsonProperty("question_latex") String questionLatex,
			@JsonProperty("answer_latex") String answerLatex, String variable) {
	}

	private record PlotRequest(String latex, @JsonProperty("x_min") double xMin, @JsonProperty("x_max") double xMax,
			int points) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	private record ErrorBody(ErrorDetail error) {

		@JsonIgnoreProperties(ignoreUnknown = true)
		private record ErrorDetail(String code, String message) {
		}

	}

}
