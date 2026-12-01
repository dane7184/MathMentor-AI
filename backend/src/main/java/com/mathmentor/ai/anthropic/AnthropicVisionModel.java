package com.mathmentor.ai.anthropic;

import java.util.Base64;
import java.util.List;

import com.anthropic.client.AnthropicClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.models.beta.messages.BetaBase64ImageSource;
import com.anthropic.models.beta.messages.BetaContentBlockParam;
import com.anthropic.models.beta.messages.BetaImageBlockParam;
import com.anthropic.models.beta.messages.BetaMessageParam;
import com.anthropic.models.beta.messages.BetaTextBlockParam;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredMessage;
import com.anthropic.models.beta.messages.StructuredMessageCreateParams;
import com.mathmentor.ai.AiUnavailableException;
import com.mathmentor.ai.VisionModel;
import com.mathmentor.config.AppProperties;

/** {@link VisionModel} backed by Claude through the official Anthropic SDK. */
public class AnthropicVisionModel implements VisionModel {

	private final AnthropicClient client;

	private final AppProperties.Ai settings;

	public AnthropicVisionModel(AppProperties.Ai settings) {
		this.settings = settings;
		this.client = AnthropicSupport.client(settings);
	}

	@Override
	public <T> T describeImage(String instructions, byte[] image, String mediaType, Class<T> type) {
		BetaImageBlockParam imageBlock = BetaImageBlockParam.builder()
			.source(BetaBase64ImageSource.builder()
				.mediaType(BetaBase64ImageSource.MediaType.of(mediaType))
				.data(Base64.getEncoder().encodeToString(image))
				.build())
			.build();

		MessageCreateParams.Builder builder = MessageCreateParams.builder()
			.model(this.settings.effectiveVisionModel())
			.maxTokens(this.settings.maxOutputTokens())
			.system(instructions)
			// The image comes first, then the request about it.
			.addMessage(BetaMessageParam.ofUserOfContentBlockParams(List.of(BetaContentBlockParam.ofImage(imageBlock),
					BetaContentBlockParam
						.ofText(BetaTextBlockParam.builder().text("Read this image as instructed.").build()))));
		if (this.settings.refusalFallback()) {
			builder.addBeta(AnthropicSupport.FALLBACK_BETA).fallbacksDefault();
		}
		// The SDK derives the JSON schema from the class and parses the reply into it.
		StructuredMessageCreateParams<T> params = builder.outputConfig(type).build();

		StructuredMessage<T> message = AnthropicSupport.call(() -> this.client.beta().messages().create(params));
		AnthropicSupport.checkStopReason(message.stopReason().orElse(null));
		try {
			return message.content()
				.stream()
				.flatMap((block) -> block.text().stream())
				.map((text) -> text.text())
				.findFirst()
				.orElseThrow(() -> new AiUnavailableException("The model returned no structured output", null));
		}
		catch (AnthropicException ex) {
			throw new AiUnavailableException("The model's structured output could not be read", ex);
		}
	}

}
