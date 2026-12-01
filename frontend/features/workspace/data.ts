export interface ExampleProblem {
  topic: string;
  latex: string;
}

/** Starting points offered in the workspace, one per problem type the tutor will cover. */
export const EXAMPLE_PROBLEMS: readonly ExampleProblem[] = [
  { topic: "Linear equation", latex: "2x+5=15" },
  { topic: "Quadratic equation", latex: "x^2-5x+6=0" },
  { topic: "Simplify", latex: "\\frac{x^2-1}{x-1}" },
  { topic: "Derivative", latex: "\\frac{d}{dx}\\left(x^3\\sin x\\right)" },
  { topic: "Definite integral", latex: "\\int_0^1 x^2\\,dx" },
  { topic: "Limit", latex: "\\lim_{x\\to0}\\frac{\\sin x}{x}" },
];

export interface SymbolShortcut {
  /** Accessible name of the button. */
  name: string;
  /** What the button shows. */
  display: string;
  /** What is inserted; #@ is the current selection, #? an empty slot (MathLive syntax). */
  insert: string;
}

export const SYMBOL_SHORTCUTS: readonly SymbolShortcut[] = [
  { name: "Fraction", display: "\\frac{a}{b}", insert: "\\frac{#@}{#?}" },
  { name: "Power", display: "x^n", insert: "#@^{#?}" },
  { name: "Square root", display: "\\sqrt{x}", insert: "\\sqrt{#0}" },
  { name: "Integral", display: "\\int", insert: "\\int_{#?}^{#?}" },
  { name: "Sum", display: "\\sum", insert: "\\sum_{#?}^{#?}" },
  { name: "Pi", display: "\\pi", insert: "\\pi" },
  { name: "Theta", display: "\\theta", insert: "\\theta" },
  { name: "Infinity", display: "\\infty", insert: "\\infty" },
  { name: "Less than or equal to", display: "\\le", insert: "\\le" },
  { name: "Greater than or equal to", display: "\\ge", insert: "\\ge" },
  { name: "Not equal to", display: "\\ne", insert: "\\ne" },
];
