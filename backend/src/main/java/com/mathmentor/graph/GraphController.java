package com.mathmentor.graph;

import com.mathmentor.common.ApiResponse;
import com.mathmentor.mathengine.MathEngineClient;
import com.mathmentor.mathengine.MathEngineErrors;
import com.mathmentor.mathengine.MathEnginePlot;
import com.mathmentor.mathengine.MathEngineRejectedException;
import com.mathmentor.mathengine.MathEngineUnavailableException;
import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Graphs of functions. The math engine evaluates the function; this only passes the
 * request on, so what is drawn comes from the same place as every other result.
 */
@RestController
@RequestMapping("/api/v1/graphs")
public class GraphController {

	private static final double DEFAULT_X_MIN = -10;

	private static final double DEFAULT_X_MAX = 10;

	private static final int DEFAULT_POINTS = 300;

	private final MathEngineClient mathEngine;

	public GraphController(MathEngineClient mathEngine) {
		this.mathEngine = mathEngine;
	}

	@PostMapping("/plot")
	public ApiResponse<PlotResponse> plot(@Valid @RequestBody PlotRequest request) {
		double xMin = (request.xMin() != null) ? request.xMin() : DEFAULT_X_MIN;
		double xMax = (request.xMax() != null) ? request.xMax() : DEFAULT_X_MAX;
		int points = (request.points() != null) ? request.points() : DEFAULT_POINTS;
		try {
			MathEnginePlot plot = this.mathEngine.plot(request.latex().strip(), xMin, xMax, points);
			return ApiResponse.ok(new PlotResponse(plot.inputLatex(), plot.variable(), xMin, xMax, plot.points()));
		}
		catch (MathEngineRejectedException ex) {
			throw MathEngineErrors.from(ex);
		}
		catch (MathEngineUnavailableException ex) {
			throw MathEngineErrors.from(ex);
		}
	}

}
