package com.mathmentor.system;

import java.util.Map;

import com.mathmentor.system.SystemStatusResponse.ComponentStatus;
import com.mathmentor.system.SystemStatusResponse.Status;
import org.junit.jupiter.api.Test;

import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Checks the HTTP contract of the status endpoint without starting the application. */
class SystemStatusControllerTest {

	private final SystemStatusService service = mock(SystemStatusService.class);

	private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new SystemStatusController(this.service)).build();

	@Test
	void wrapsStatusInTheApiEnvelope() throws Exception {
		given(this.service.getStatus()).willReturn(new SystemStatusResponse("mathmentor-backend", "0.1.0",
				Status.DEGRADED, Map.of("database", ComponentStatus.up("PostgreSQL 17"), "mathEngine",
						ComponentStatus.down("Math engine is unreachable"))));

		this.mockMvc.perform(get("/api/v1/system/status"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.error").doesNotExist())
			.andExpect(jsonPath("$.timestamp").exists())
			.andExpect(jsonPath("$.data.status").value("DEGRADED"))
			.andExpect(jsonPath("$.data.components.database.status").value("UP"))
			.andExpect(jsonPath("$.data.components.mathEngine.status").value("DOWN"))
			.andExpect(jsonPath("$.data.components.mathEngine.detail").value("Math engine is unreachable"));
	}

}
