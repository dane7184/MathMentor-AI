package com.mathmentor.mathengine;

import com.mathmentor.config.AppProperties;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * HTTP client for the Python math engine. This is the only class that knows the engine's
 * URL and wire format; calculation endpoints are added here in Phase 4.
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

}
