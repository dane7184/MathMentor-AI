package com.mathmentor.support;

import org.junit.jupiter.api.BeforeEach;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

/**
 * Base for tests that exercise the HTTP API of the whole application, including the
 * security filter chain, against a real PostgreSQL.
 */
@SpringBootTest
@Import(PostgresTestConfiguration.class)
public abstract class ApiIntegrationTest {

	@Autowired
	private WebApplicationContext context;

	protected MockMvc mockMvc;

	protected ApiTestClient api;

	@BeforeEach
	void setUpMockMvc() {
		this.mockMvc = MockMvcBuilders.webAppContextSetup(this.context).apply(springSecurity()).build();
		this.api = new ApiTestClient(this.mockMvc);
	}

}
