import { curvePaths, ticks, verticalRange } from "@/features/graphs/geometry";
import type { Plot } from "@/types/domain";

const WIDTH = 640;
const HEIGHT = 360;
const MARGIN = { top: 12, right: 16, bottom: 28, left: 44 };

function format(value: number): string {
  return Number(value.toPrecision(4)).toString();
}

/** A line chart of a sampled function. The points come from the math engine. */
export function FunctionGraph({ plot }: { plot: Plot }) {
  const innerWidth = WIDTH - MARGIN.left - MARGIN.right;
  const innerHeight = HEIGHT - MARGIN.top - MARGIN.bottom;
  const x = { min: plot.xMin, max: plot.xMax };
  const y = verticalRange(plot.points);
  const paths = curvePaths(plot.points, x, y, innerWidth, innerHeight);

  const toX = (value: number) => ((value - x.min) / (x.max - x.min)) * innerWidth;
  const toY = (value: number) => innerHeight - ((value - y.min) / (y.max - y.min)) * innerHeight;
  const xTicks = ticks(x, 8);
  const yTicks = ticks(y, 6);
  const defined = plot.points.filter(([, value]) => value !== null).length;

  return (
    <figure className="space-y-2">
      <svg
        viewBox={`0 0 ${WIDTH} ${HEIGHT}`}
        role="img"
        aria-label={`Graph of the function for ${plot.variable} from ${format(x.min)} to ${format(x.max)}`}
        className="w-full rounded-lg border bg-card"
      >
        <defs>
          <clipPath id="plot-area">
            <rect width={innerWidth} height={innerHeight} />
          </clipPath>
        </defs>
        <g transform={`translate(${MARGIN.left},${MARGIN.top})`}>
          {xTicks.map((tick) => (
            <g key={`x${tick}`}>
              <line x1={toX(tick)} x2={toX(tick)} y1={0} y2={innerHeight} className="stroke-border" strokeWidth={1} />
              <text x={toX(tick)} y={innerHeight + 18} textAnchor="middle" className="fill-muted-foreground text-[11px]">
                {format(tick)}
              </text>
            </g>
          ))}
          {yTicks.map((tick) => (
            <g key={`y${tick}`}>
              <line x1={0} x2={innerWidth} y1={toY(tick)} y2={toY(tick)} className="stroke-border" strokeWidth={1} />
              <text x={-8} y={toY(tick) + 4} textAnchor="end" className="fill-muted-foreground text-[11px]">
                {format(tick)}
              </text>
            </g>
          ))}
          {/* The axes, where they fall inside the chart. */}
          {y.min < 0 && y.max > 0 && (
            <line x1={0} x2={innerWidth} y1={toY(0)} y2={toY(0)} className="stroke-foreground/50" strokeWidth={1.25} />
          )}
          {x.min < 0 && x.max > 0 && (
            <line x1={toX(0)} x2={toX(0)} y1={0} y2={innerHeight} className="stroke-foreground/50" strokeWidth={1.25} />
          )}
          <g clipPath="url(#plot-area)">
            {paths.map((path, index) => (
              <path
                key={index}
                d={path}
                fill="none"
                className="stroke-primary"
                strokeWidth={2.25}
                strokeLinejoin="round"
                strokeLinecap="round"
              />
            ))}
          </g>
        </g>
      </svg>
      <figcaption className="text-sm text-muted-foreground">
        {defined === 0
          ? "The function has no real values in this range."
          : defined < plot.points.length
            ? "Gaps are where the function has no real value, or is too large to draw."
            : `Horizontal axis: ${plot.variable}.`}
      </figcaption>
    </figure>
  );
}
