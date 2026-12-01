package com.mathmentor.system;

import com.mathmentor.system.SystemStatusResponse.Status;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boots the whole application against a real PostgreSQL (Testcontainers, needs Docker)
 * and a math engine URL that nothing listens on.
 */
@Testcontainers
@SpringBootTest(properties = "mathmentor.math-engine.base-url=http://localhost:1")
class SystemStatusIntegrationTest {

	@Container
	@ServiceConnection
	static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

	@Autowired
	SystemStatusService systemStatusService;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void flywayAppliesTheBaselineMigration() {
		Integer applied = this.jdbcTemplate
			.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE version = '1' AND success", Integer.class);

		assertThat(applied).isEqualTo(1);
	}

	@Test
	void reportsDatabaseUpAndUnreachableMathEngineDown() {
		SystemStatusResponse status = this.systemStatusService.getStatus();

		assertThat(status.components().get("database").status()).isEqualTo(Status.UP);
		assertThat(status.components().get("database").detail()).startsWith("PostgreSQL");
		assertThat(status.components().get("mathEngine").status()).isEqualTo(Status.DOWN);
		assertThat(status.status()).isEqualTo(Status.DEGRADED);
	}

}
