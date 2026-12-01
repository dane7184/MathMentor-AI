package com.mathmentor.image;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ImageFormatTest {

	static final byte[] PNG = bytes(0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13);

	static final byte[] JPEG = bytes(0xFF, 0xD8, 0xFF, 0xE0, 0, 16, 'J', 'F', 'I', 'F');

	static final byte[] GIF = bytes('G', 'I', 'F', '8', '9', 'a', 1, 0, 1, 0);

	static final byte[] WEBP = bytes('R', 'I', 'F', 'F', 36, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' ');

	static byte[] bytes(int... values) {
		byte[] result = new byte[values.length];
		for (int i = 0; i < values.length; i++) {
			result[i] = (byte) values[i];
		}
		return result;
	}

	@Test
	void recognisesEachSupportedFormatFromItsSignature() {
		assertThat(ImageFormat.detect(PNG)).contains(ImageFormat.PNG);
		assertThat(ImageFormat.detect(JPEG)).contains(ImageFormat.JPEG);
		assertThat(ImageFormat.detect(GIF)).contains(ImageFormat.GIF);
		assertThat(ImageFormat.detect(bytes('G', 'I', 'F', '8', '7', 'a'))).contains(ImageFormat.GIF);
		assertThat(ImageFormat.detect(WEBP)).contains(ImageFormat.WEBP);
	}

	@Test
	void rejectsEverythingElse() {
		assertThat(ImageFormat.detect(null)).isEmpty();
		assertThat(ImageFormat.detect(new byte[0])).isEmpty();
		assertThat(ImageFormat.detect(bytes(0x89, 'P', 'N'))).isEmpty();
		assertThat(ImageFormat.detect("<svg xmlns='http://www.w3.org/2000/svg'/>".getBytes(StandardCharsets.UTF_8)))
			.isEmpty();
		assertThat(ImageFormat.detect("<html><script>alert(1)</script>".getBytes(StandardCharsets.UTF_8))).isEmpty();
		assertThat(ImageFormat.detect("%PDF-1.7".getBytes(StandardCharsets.UTF_8))).isEmpty();
		// A RIFF container that is not WebP (this is the start of a WAV file).
		assertThat(ImageFormat.detect(bytes('R', 'I', 'F', 'F', 36, 0, 0, 0, 'W', 'A', 'V', 'E'))).isEmpty();
	}

	@Test
	void eachFormatHasTheContentTypeAndExtensionItIsServedAndStoredWith() {
		assertThat(ImageFormat.PNG.contentType()).isEqualTo("image/png");
		assertThat(ImageFormat.JPEG.contentType()).isEqualTo("image/jpeg");
		assertThat(ImageFormat.JPEG.extension()).isEqualTo("jpg");
		assertThat(ImageFormat.WEBP.contentType()).isEqualTo("image/webp");
		assertThat(ImageFormat.GIF.contentType()).isEqualTo("image/gif");
	}

}
