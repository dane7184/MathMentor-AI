import { describe, expect, it } from "vitest";

import { curvePaths, ticks, verticalRange, type PlotPoint } from "./geometry";

const X = { min: 0, max: 10 };
const Y = { min: 0, max: 10 };

describe("curvePaths", () => {
  it("draws one path through consecutive points, with y pointing up", () => {
    const points: PlotPoint[] = [
      [0, 0],
      [5, 5],
      [10, 10],
    ];

    expect(curvePaths(points, X, Y, 100, 100)).toEqual(["M0.00,100.00 L50.00,50.00 L100.00,0.00"]);
  });

  it("lifts the pen where a value is missing", () => {
    const points: PlotPoint[] = [
      [0, 1],
      [1, 2],
      [2, null],
      [3, 2],
      [4, 1],
    ];

    const paths = curvePaths(points, X, Y, 100, 100);

    expect(paths).toHaveLength(2);
    expect(paths[0].startsWith("M0.00")).toBe(true);
    expect(paths[1].startsWith("M30.00")).toBe(true);
  });

  it("lifts the pen across a jump that spans the chart, as at a pole", () => {
    const points: PlotPoint[] = [
      [4, 0.5],
      [4.9, 0.2],
      [5.1, 9.8],
      [6, 9.5],
    ];

    expect(curvePaths(points, X, Y, 100, 100)).toHaveLength(2);
  });

  it("drops a stretch that is a single point", () => {
    const points: PlotPoint[] = [
      [0, null],
      [1, 5],
      [2, null],
    ];

    expect(curvePaths(points, X, Y, 100, 100)).toEqual([]);
  });
});

describe("verticalRange", () => {
  it("covers the values with some padding", () => {
    const points: PlotPoint[] = Array.from({ length: 101 }, (_, i) => [i, i]);

    const range = verticalRange(points);

    expect(range.min).toBeLessThan(5);
    expect(range.max).toBeGreaterThan(95);
  });

  it("ignores the extremes near a pole so the rest of the curve stays visible", () => {
    const points: PlotPoint[] = Array.from({ length: 200 }, (_, i) => {
      const x = (i - 100) / 10 + 0.05;
      return [x, 1 / x];
    });

    const range = verticalRange(points);

    expect(range.max).toBeLessThan(10);
    expect(range.min).toBeGreaterThan(-10);
  });

  it("gives a constant room above and below, and copes with no values at all", () => {
    expect(verticalRange([[0, 5], [1, 5]])).toEqual({ min: 2, max: 8 });
    expect(verticalRange([[0, 0], [1, 0]])).toEqual({ min: -1.2, max: 1.2 });
    expect(verticalRange([[0, null]])).toEqual({ min: -1, max: 1 });
  });
});

describe("ticks", () => {
  it("picks round numbers across the range", () => {
    expect(ticks({ min: -10, max: 10 })).toEqual([-10, -5, 0, 5, 10]);
    expect(ticks({ min: 0, max: 1 })).toEqual([0, 0.2, 0.4, 0.6, 0.8, 1]);
    expect(ticks({ min: -0.3, max: 0.3 })).toEqual([-0.3, -0.2, -0.1, 0, 0.1, 0.2, 0.3]);
    expect(ticks({ min: -0.25, max: 0.25 })).toEqual([-0.2, -0.1, 0, 0.1, 0.2]);
  });

  it("returns nothing for an empty range", () => {
    expect(ticks({ min: 1, max: 1 })).toEqual([]);
  });
});
