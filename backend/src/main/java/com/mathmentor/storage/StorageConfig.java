package com.mathmentor.storage;

import java.nio.file.Path;

import com.mathmentor.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Chooses the {@link ImageStorage} implementation from {@code mathmentor.storage.type}. */
@Configuration
public class StorageConfig {

	private static final Logger log = LoggerFactory.getLogger(StorageConfig.class);

	@Bean
	ImageStorage imageStorage(AppProperties properties) {
		AppProperties.Storage storage = properties.storage();
		return switch (storage.type()) {
			case FILESYSTEM -> {
				Path directory = Path.of(storage.directory());
				log.info("Image storage: directory {}", directory.toAbsolutePath());
				yield new FilesystemImageStorage(directory);
			}
			case S3 -> {
				log.info("Image storage: S3 bucket {}", storage.s3().bucket());
				yield new S3ImageStorage(storage.s3());
			}
		};
	}

}
