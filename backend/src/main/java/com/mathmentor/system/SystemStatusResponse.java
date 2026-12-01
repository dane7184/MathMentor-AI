package com.mathmentor.system;

import java.util.Map;

public record SystemStatusResponse(String application, String version, Status status,
		Map<String, ComponentStatus> components) {

	public enum Status {

		UP, DEGRADED, DOWN

	}

	public record ComponentStatus(Status status, String detail) {

		public static ComponentStatus up(String detail) {
			return new ComponentStatus(Status.UP, detail);
		}

		public static ComponentStatus down(String detail) {
			return new ComponentStatus(Status.DOWN, detail);
		}

	}

}
