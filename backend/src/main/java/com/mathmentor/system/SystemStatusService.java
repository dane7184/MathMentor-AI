package com.mathmentor.system;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.sql.DataSource;

import com.mathmentor.mathengine.MathEngineClient;
import com.mathmentor.mathengine.MathEngineHealth;
import com.mathmentor.system.SystemStatusResponse.ComponentStatus;
import com.mathmentor.system.SystemStatusResponse.Status;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

/**
 * Reports whether the backend's dependencies are actually reachable. Every component is
 * probed on each call; nothing is assumed or cached.
 */
@Service
public class SystemStatusService {

	private static final Logger log = LoggerFactory.getLogger(SystemStatusService.class);

	private static final int DATABASE_VALIDATION_TIMEOUT_SECONDS = 2;

	private final DataSource dataSource;

	private final MathEngineClient mathEngineClient;

	private final String applicationName;

	private final String version;

	public SystemStatusService(DataSource dataSource, MathEngineClient mathEngineClient,
			@Value("${spring.application.name}") String applicationName,
			ObjectProvider<BuildProperties> buildProperties) {
		this.dataSource = dataSource;
		this.mathEngineClient = mathEngineClient;
		this.applicationName = applicationName;
		BuildProperties build = buildProperties.getIfAvailable();
		this.version = (build != null) ? build.getVersion() : "unknown";
	}

	public SystemStatusResponse getStatus() {
		Map<String, ComponentStatus> components = new LinkedHashMap<>();
		components.put("database", checkDatabase());
		components.put("mathEngine", checkMathEngine());

		boolean allUp = components.values().stream().allMatch((component) -> component.status() == Status.UP);
		return new SystemStatusResponse(this.applicationName, this.version, allUp ? Status.UP : Status.DEGRADED,
				components);
	}

	private ComponentStatus checkDatabase() {
		try (Connection connection = this.dataSource.getConnection()) {
			if (!connection.isValid(DATABASE_VALIDATION_TIMEOUT_SECONDS)) {
				return ComponentStatus.down("Connection validation failed");
			}
			DatabaseMetaData metaData = connection.getMetaData();
			return ComponentStatus.up(metaData.getDatabaseProductName() + " " + metaData.getDatabaseProductVersion());
		}
		catch (SQLException ex) {
			log.warn("Database status check failed: {}", ex.getMessage());
			return ComponentStatus.down("Database is unreachable");
		}
	}

	private ComponentStatus checkMathEngine() {
		try {
			MathEngineHealth health = this.mathEngineClient.health();
			if (!health.isOk()) {
				return ComponentStatus.down("Math engine reported status '" + health.status() + "'");
			}
			return ComponentStatus.up("v" + health.version() + ", SymPy " + health.sympyVersion());
		}
		catch (RestClientException ex) {
			log.warn("Math engine status check failed: {}", ex.getMessage());
			return ComponentStatus.down("Math engine is unreachable");
		}
	}

}
