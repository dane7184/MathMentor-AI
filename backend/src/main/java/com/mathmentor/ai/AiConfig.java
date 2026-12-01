package com.mathmentor.ai;

import com.mathmentor.ai.anthropic.AnthropicTutorModel;
import com.mathmentor.ai.anthropic.AnthropicVisionModel;
import com.mathmentor.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Chooses the model implementations from {@code mathmentor.ai.provider}. */
@Configuration
public class AiConfig {

	private static final Logger log = LoggerFactory.getLogger(AiConfig.class);

	@Bean
	TutorModel tutorModel(AppProperties properties) {
		AppProperties.Ai ai = properties.ai();
		return switch (ai.provider()) {
			case ANTHROPIC -> {
				log.info("Tutor model: Anthropic {}", ai.model());
				yield new AnthropicTutorModel(ai);
			}
			case NONE -> {
				log.info("Tutor model: none configured (set LLM_PROVIDER and LLM_API_KEY to enable the tutor)");
				yield new DisabledTutorModel();
			}
		};
	}

	@Bean
	VisionModel visionModel(AppProperties properties) {
		AppProperties.Ai ai = properties.ai();
		return switch (ai.provider()) {
			case ANTHROPIC -> {
				log.info("Vision model: Anthropic {}", ai.effectiveVisionModel());
				yield new AnthropicVisionModel(ai);
			}
			case NONE -> new DisabledVisionModel();
		};
	}

}
