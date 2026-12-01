package com.mathmentor.graph;

import java.util.List;

/**
 * @param inputLatex the expression as the math engine read it
 * @param variable the variable on the horizontal axis
 * @param points [x, y] pairs in order of x. y is null where the function has no real
 * value or is too large to draw; a client should break the line there
 */
public record PlotResponse(String inputLatex, String variable, double xMin, double xMax, List<List<Double>> points) {
}
