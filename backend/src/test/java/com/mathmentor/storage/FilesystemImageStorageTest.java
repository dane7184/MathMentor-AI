package com.mathmentor.storage;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FilesystemImageStorageTest {

	@TempDir
	Path directory;

	private static byte[] bytes(String text) {
		return text.getBytes(StandardCharsets.UTF_8);
	}

	@Test
	void storesReadsReplacesAndDeletesContent() {
		ImageStorage storage = new FilesystemImageStorage(this.directory.resolve("images"));

		assertThat(storage.get("user-1/a.png")).isEmpty();

		storage.put("user-1/a.png", bytes("first"), "image/png");
		assertThat(storage.get("user-1/a.png")).contains(bytes("first"));

		storage.put("user-1/a.png", bytes("second"), "image/png");
		assertThat(storage.get("user-1/a.png")).contains(bytes("second"));

		storage.delete("user-1/a.png");
		assertThat(storage.get("user-1/a.png")).isEmpty();
		storage.delete("user-1/a.png");
	}

	@Test
	void keepsContentUnderItsDirectoryAndLeavesNoTemporaryFiles() throws Exception {
		Path root = this.directory.resolve("images");
		ImageStorage storage = new FilesystemImageStorage(root);

		storage.put("user-1/a.png", bytes("content"), "image/png");

		try (Stream<Path> files = Files.walk(root)) {
			assertThat(files.filter(Files::isRegularFile)).containsExactly(root.resolve("user-1").resolve("a.png"));
		}
	}

	@Test
	void contentSurvivesANewInstanceOnTheSameDirectory() {
		new FilesystemImageStorage(this.directory).put("a.png", bytes("kept"), "image/png");

		assertThat(new FilesystemImageStorage(this.directory).get("a.png")).contains(bytes("kept"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "../outside.png", "user/../../outside.png", "/etc/passwd", "user\\..\\outside.png",
			"C:/Windows/win.ini", "user//a.png", "user/a.png/", "", " ", "a b.png", "user/..", "..", "a\u0000.png" })
	void refusesKeysThatCouldLeaveTheDirectory(String key) throws Exception {
		Path root = this.directory.resolve("images");
		ImageStorage storage = new FilesystemImageStorage(root);
		Files.writeString(this.directory.resolve("outside.png"), "secret");

		assertThatThrownBy(() -> storage.put(key, bytes("x"), "image/png")).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> storage.get(key)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> storage.delete(key)).isInstanceOf(IllegalArgumentException.class);

		assertThat(Files.readString(this.directory.resolve("outside.png"))).isEqualTo("secret");
	}

	@Test
	void refusesANullKey() {
		ImageStorage storage = new FilesystemImageStorage(this.directory);

		assertThatThrownBy(() -> storage.get(null)).isInstanceOf(IllegalArgumentException.class);
	}

}
