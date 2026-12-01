package com.mathmentor.ai;

/**
 * A model that can look at an image. Like {@link TutorModel} this is a provider
 * abstraction: it reads what is on the page and reports it; it does not solve anything.
 */
public interface VisionModel {

	/**
	 * Produces a value of the given type from instructions and an image.
	 * @param mediaType the image's MIME type, for example {@code image/png}
	 * @param type a record or class describing the JSON the model must return
	 * @throws AiUnavailableException if the model cannot be reached or is not configured
	 * @throws AiDeclinedException if the model declines to answer
	 */
	<T> T describeImage(String instructions, byte[] image, String mediaType, Class<T> type);

}
