package com.mathmentor.storage;

import java.net.URI;
import java.util.Optional;

import com.mathmentor.config.AppProperties;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

/**
 * Stores images in an S3-compatible bucket: AWS S3, or a service such as MinIO when an
 * endpoint is configured. The bucket must already exist; it is not created here.
 */
public class S3ImageStorage implements ImageStorage, AutoCloseable {

	private final S3Client client;

	private final String bucket;

	public S3ImageStorage(AppProperties.Storage.S3 settings) {
		this.bucket = settings.bucket();
		S3ClientBuilder builder = S3Client.builder()
			.region(Region.of((settings.region() != null && !settings.region().isBlank()) ? settings.region()
					: "us-east-1"))
			.credentialsProvider(StaticCredentialsProvider
				.create(AwsBasicCredentials.create(settings.accessKey(), settings.secretKey())));
		if (settings.endpoint() != null && !settings.endpoint().isBlank()) {
			// S3-compatible services are addressed as endpoint/bucket/key, not bucket.endpoint/key.
			builder.endpointOverride(URI.create(settings.endpoint())).forcePathStyle(true);
		}
		this.client = builder.build();
	}

	@Override
	public void put(String key, byte[] content, String contentType) {
		try {
			this.client.putObject((request) -> request.bucket(this.bucket).key(key).contentType(contentType),
					RequestBody.fromBytes(content));
		}
		catch (SdkException ex) {
			throw new StorageUnavailableException("Cannot write image " + key, ex);
		}
	}

	@Override
	public Optional<byte[]> get(String key) {
		try {
			return Optional
				.of(this.client.getObjectAsBytes((request) -> request.bucket(this.bucket).key(key)).asByteArray());
		}
		catch (NoSuchKeyException ex) {
			return Optional.empty();
		}
		catch (SdkException ex) {
			throw new StorageUnavailableException("Cannot read image " + key, ex);
		}
	}

	@Override
	public void delete(String key) {
		try {
			this.client.deleteObject((request) -> request.bucket(this.bucket).key(key));
		}
		catch (SdkException ex) {
			throw new StorageUnavailableException("Cannot delete image " + key, ex);
		}
	}

	@Override
	public void close() {
		this.client.close();
	}

}
