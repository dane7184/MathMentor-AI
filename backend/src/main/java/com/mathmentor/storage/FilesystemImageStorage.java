package com.mathmentor.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Stores images as files under one directory. Suitable for a single server; use
 * {@link S3ImageStorage} when several instances must share the images.
 */
public class FilesystemImageStorage implements ImageStorage {

	private static final Pattern SAFE_KEY = Pattern.compile("[A-Za-z0-9._-]+(/[A-Za-z0-9._-]+)*");

	private final Path root;

	public FilesystemImageStorage(Path root) {
		this.root = root.toAbsolutePath().normalize();
		try {
			Files.createDirectories(this.root);
		}
		catch (IOException ex) {
			throw new StorageUnavailableException("Cannot create the image directory " + this.root, ex);
		}
	}

	@Override
	public void put(String key, byte[] content, String contentType) {
		Path target = resolve(key);
		try {
			Files.createDirectories(target.getParent());
			// Write beside the target and move into place, so a reader never sees half a file.
			Path temporary = Files.createTempFile(target.getParent(), "upload-", ".tmp");
			try {
				Files.write(temporary, content);
				Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			}
			finally {
				Files.deleteIfExists(temporary);
			}
		}
		catch (IOException ex) {
			throw new StorageUnavailableException("Cannot write image " + key, ex);
		}
	}

	@Override
	public Optional<byte[]> get(String key) {
		try {
			return Optional.of(Files.readAllBytes(resolve(key)));
		}
		catch (NoSuchFileException ex) {
			return Optional.empty();
		}
		catch (IOException ex) {
			throw new StorageUnavailableException("Cannot read image " + key, ex);
		}
	}

	@Override
	public void delete(String key) {
		try {
			Files.deleteIfExists(resolve(key));
		}
		catch (IOException ex) {
			throw new StorageUnavailableException("Cannot delete image " + key, ex);
		}
	}

	/** Maps a key to a file, refusing anything that could point outside the root. */
	private Path resolve(String key) {
		if (key == null || !SAFE_KEY.matcher(key).matches() || key.contains("..")) {
			throw new IllegalArgumentException("Invalid storage key");
		}
		Path resolved = this.root.resolve(key).normalize();
		if (!resolved.startsWith(this.root)) {
			throw new IllegalArgumentException("Invalid storage key");
		}
		return resolved;
	}

}
