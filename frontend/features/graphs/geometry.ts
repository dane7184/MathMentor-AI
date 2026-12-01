export type PlotPoint = [number, number | null];

export interface Range {
  min: number;
  max: number;
}

/**
 * The vertical range to draw. A function with a pole (1/x) or steep growth has values far
 * outside where anything interesting happens, and scaling to them flattens the rest of the
 * curve. So the range covers the middle 90% of the values, padded a little; whatever falls
 * outside is clipped by the chart.
 */
export function verticalRange(points: readonly PlotPoint[]): Range {
  const values = points
    .map(([, y]) => y)
    .filter((y): y is number => y !== null)
    .sort((a, b) => a - b);
  if (values.length === 0) return { min: -1, max: 1 };

  const at = (fraction: number) => values[Math.min(values.length - 1, Math.floor(fraction * values.length))];
  let min = at(0.05);
  let max = at(0.95);
  if (min === max) {
    // A constant, or nearly: give it room so the line sits mid-chart.
    const room = Math.abs(min) > 0 ? Math.abs(min) * 0.5 : 1;
    min -= room;
    max += room;
  }
  const padding = (max - min) * 0.1;
  return { min: min - padding, max: max + padding };
}

/**
 * SVG path data for a sampled function, one sub-path per unbroken stretch. The pen lifts
 * wherever a value is missing, and also between two neighbours that jump across most of
 * the chart, which is what a pole looks like once sampled (1/x just left and right of 0).
 */
export function curvePaths(
  points: readonly PlotPoint[],
  x: Range,
  y: Range,
  width: number,
  height: number,
): string[] {
  const toX = (value: number) => ((value - x.min) / (x.max - x.min)) * width;
  const toY = (value: number) => height - ((value - y.min) / (y.max - y.min)) * height;
  const jump = (y.max - y.min) * 0.9;

  const paths: string[] = [];
  let current: string[] = [];
  let previous: number | null = null;

  const finish = () => {
    if (current.length > 1) paths.push(current.join(" "));
    current = [];
  };

  for (const [px, py] of points) {
    if (py === null) {
      finish();
      previous = null;
      continue;
    }
    if (previous !== null && Math.abs(py - previous) > jump) finish();
    current.push(`${current.length === 0 ? "M" : "L"}${toX(px).toFixed(2)},${toY(py).toFixed(2)}`);
    previous = py;
  }
  finish();
  return paths;
}

/** Round numbers to label an axis with: about `count` of them across the range. */
export function ticks(range: Range, count = 6): number[] {
  const span = range.max - range.min;
  if (!(span > 0)) return [];
  const rough = span / count;
  const magnitude = 10 ** Math.floor(Math.log10(rough));
  const step = [1, 2, 5, 10].map((factor) => factor * magnitude).find((candidate) => candidate >= rough)!;
  const result: number[] = [];
  // The small allowances keep an end such as -0.3 from being lost to rounding (-0.30000000000000004).
  for (let value = Math.ceil(range.min / step - 1e-9) * step; value <= range.max + step * 1e-9; value += step) {
    // Avoid -0 and floating point residue such as 0.30000000000000004.
    result.push(Number(value.toFixed(10)) + 0);
  }
  return result;
}
