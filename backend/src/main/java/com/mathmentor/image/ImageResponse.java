package com.mathmentor.image;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * An uploaded image and what was read from it.
 *
 * @param recognition what the vision model saw
 * @param engineCheck whether the math engine can work with the recognised LaTeX; null when
 * no mathematics was recognised
 */
public record ImageResponse(UUID id, String contentType, int sizeBytes, Recognition recognition,
		EngineCheck engineCheck, Instant createdAt) {

	/**
	 * @param containsMath false if the model found no mathematics in the image
	 * @param latex the transcription; null if none
	 * @param note what the model suggests double-checking; null if nothing
	 */
	public record Recognition(boolean containsMath, String latex, String note) {
	}

	/**
	 * The math engine's reading of the recognised LaTeX. It is produced when the image is
	 * uploaded or read, not stored.
	 *
	 * @param status {@code READABLE}, {@code UNREADABLE} (the engine rejects it; see the
	 * error fields) or {@code UNAVAILABLE} (the engine could not be asked)
	 * @param kind {@code equation}, {@code inequality} or {@code expression}
	 * @param operations the operations that make sense, as accepted by the solutions API
	 */
	public record EngineCheck(Status status, String inputLatex, String kind, List<String> variables,
			List<String> operations, String errorCode, String errorMessage) {

		public enum Status {

			READABLE, UNREADABLE, UNAVAILABLE

		}

	}

	public static ImageResponse from(ProblemImage image, EngineCheck engineCheck) {
		return new ImageResponse(image.getId(), image.getContentType(), image.getSizeBytes(),
				new Recognition(image.getRecognizedLatex() != null, image.getRecognizedLatex(),
						image.getRecognitionNote()),
				engineCheck, image.getCreatedAt());
	}

}
