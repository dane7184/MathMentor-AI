package com.mathmentor.ai;

/** Used when no provider is configured: every request reports that the model is off. */
public class DisabledVisionModel implements VisionModel {

	@Override
	public <T> T describeImage(String instructions, byte[] image, String mediaType, Class<T> type) {
		throw AiUnavailableException.notConfigured();
	}

}
