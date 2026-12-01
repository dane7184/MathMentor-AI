package com.mathmentor.storage;

import java.net.URI;
import java.nio.charset.StandardCharsets;

import com.mathmentor.config.AppProperties;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MinIOContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runs against MinIO, an S3-compatible server, in a container (needs Docker). */
@Testcontainers
class S3ImageStorageTest {

	private static final String BUCKET = "mathmentor-test";

	// MinIO is no longer published on Docker Hub; Chainguard's build offers only "latest".
	@Container
	static MinIOContainer minio = new MinIOContainer(
			DockerImageName.parse("cgr.dev/chainguard/minio:latest").asCompatibleSubstituteFor("minio/minio"));

	@BeforeAll
	static void createBucket() {
		try (S3Client client = S3Client.builder()
			.endpointOverride(URI.create(minio.getS3URL()))
			.forcePathStyle(true)
			.region(Region.US_EAST_1)
			.credentialsProvider(StaticCredentialsProvider
				.create(AwsBasicCredentials.create(minio.getUserName(), minio.getPassword())))
			.build()) {
			client.createBucket((request) -> request.bucket(BUCKET));
		}
	}

	private static S3ImageStorage storage(String bucket, String secretKey) {
		return new S3ImageStorage(
				new AppProperties.Storage.S3(minio.getS3URL(), "us-east-1", bucket, minio.getUserName(), secretKey));
	}

	private static byte[] bytes(String text) {
		return text.getBytes(StandardCharsets.UTF_8);
	}

	@Test
	void storesReadsReplacesAndDeletesContent() {
		try (S3ImageStorage storage = storage(BUCKET, minio.getPassword())) {
			assertThat(storage.get("user-1/a.png")).isEmpty();

			storage.put("user-1/a.png", bytes("first"), "image/png");
			assertThat(storage.get("user-1/a.png")).contains(bytes("first"));

			storage.put("user-1/a.png", bytes("second"), "image/png");
			assertThat(storage.get("user-1/a.png")).contains(bytes("second"));

			storage.delete("user-1/a.png");
			assertThat(storage.get("user-1/a.png")).isEmpty();
			storage.delete("user-1/a.png");
		}
	}

	@Test
	void reportsAMissingBucketOrWrongCredentialsAsUnavailable() {
		try (S3ImageStorage missingBucket = storage("no-such-bucket", minio.getPassword())) {
			assertThatThrownBy(() -> missingBucket.put("a.png", bytes("x"), "image/png"))
				.isInstanceOf(StorageUnavailableException.class);
			assertThatThrownBy(() -> missingBucket.get("a.png")).isInstanceOf(StorageUnavailableException.class);
		}
		try (S3ImageStorage wrongSecret = storage(BUCKET, "not-the-secret")) {
			assertThatThrownBy(() -> wrongSecret.put("a.png", bytes("x"), "image/png"))
				.isInstanceOf(StorageUnavailableException.class);
		}
	}

}
