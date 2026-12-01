export type FormulaTopic =
  | "algebra"
  | "exponents-logarithms"
  | "trigonometry"
  | "derivatives"
  | "integrals";

export interface Formula {
  id: string;
  topic: FormulaTopic;
  name: string;
  latex: string;
  /** When it applies, or what the symbols mean. */
  note?: string;
  /** Extra words a student might search for. */
  keywords: string[];
}

export const FORMULA_TOPICS: readonly { id: FormulaTopic; label: string }[] = [
  { id: "algebra", label: "Algebra" },
  { id: "exponents-logarithms", label: "Exponents and logarithms" },
  { id: "trigonometry", label: "Trigonometry" },
  { id: "derivatives", label: "Derivatives" },
  { id: "integrals", label: "Integrals" },
];

/** A curated reference. Every entry is a standard identity; none is generated. */
export const FORMULAS: readonly Formula[] = [
  // Algebra
  {
    id: "quadratic-formula",
    topic: "algebra",
    name: "Quadratic formula",
    latex: "x = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}",
    note: "Solves ax² + bx + c = 0 when a ≠ 0.",
    keywords: ["roots", "solve", "equation", "second degree"],
  },
  {
    id: "discriminant",
    topic: "algebra",
    name: "Discriminant",
    latex: "\\Delta = b^2 - 4ac",
    note: "Positive: two real solutions. Zero: one. Negative: none.",
    keywords: ["quadratic", "number of solutions", "delta"],
  },
  {
    id: "difference-of-squares",
    topic: "algebra",
    name: "Difference of squares",
    latex: "a^2 - b^2 = (a - b)(a + b)",
    keywords: ["factor", "factoring", "factorise"],
  },
  {
    id: "square-of-sum",
    topic: "algebra",
    name: "Square of a sum",
    latex: "(a + b)^2 = a^2 + 2ab + b^2",
    keywords: ["expand", "binomial", "perfect square"],
  },
  {
    id: "square-of-difference",
    topic: "algebra",
    name: "Square of a difference",
    latex: "(a - b)^2 = a^2 - 2ab + b^2",
    keywords: ["expand", "binomial", "perfect square"],
  },
  {
    id: "sum-of-cubes",
    topic: "algebra",
    name: "Sum of cubes",
    latex: "a^3 + b^3 = (a + b)(a^2 - ab + b^2)",
    keywords: ["factor", "factoring", "cubic"],
  },
  {
    id: "difference-of-cubes",
    topic: "algebra",
    name: "Difference of cubes",
    latex: "a^3 - b^3 = (a - b)(a^2 + ab + b^2)",
    keywords: ["factor", "factoring", "cubic"],
  },

  // Exponents and logarithms
  {
    id: "product-of-powers",
    topic: "exponents-logarithms",
    name: "Product of powers",
    latex: "a^m \\cdot a^n = a^{m+n}",
    keywords: ["exponent", "index", "multiply"],
  },
  {
    id: "power-of-power",
    topic: "exponents-logarithms",
    name: "Power of a power",
    latex: "\\left(a^m\\right)^n = a^{mn}",
    keywords: ["exponent", "index"],
  },
  {
    id: "negative-exponent",
    topic: "exponents-logarithms",
    name: "Negative exponent",
    latex: "a^{-n} = \\frac{1}{a^n}",
    note: "For a ≠ 0.",
    keywords: ["reciprocal", "index"],
  },
  {
    id: "log-product",
    topic: "exponents-logarithms",
    name: "Logarithm of a product",
    latex: "\\log_a(xy) = \\log_a x + \\log_a y",
    note: "For x, y > 0.",
    keywords: ["log", "ln", "multiply"],
  },
  {
    id: "log-power",
    topic: "exponents-logarithms",
    name: "Logarithm of a power",
    latex: "\\log_a\\left(x^n\\right) = n \\log_a x",
    note: "For x > 0.",
    keywords: ["log", "ln", "exponent"],
  },
  {
    id: "change-of-base",
    topic: "exponents-logarithms",
    name: "Change of base",
    latex: "\\log_a x = \\frac{\\ln x}{\\ln a}",
    keywords: ["log", "ln", "natural logarithm", "calculator"],
  },

  // Trigonometry
  {
    id: "pythagorean-identity",
    topic: "trigonometry",
    name: "Pythagorean identity",
    latex: "\\sin^2\\theta + \\cos^2\\theta = 1",
    keywords: ["sine", "cosine", "identity"],
  },
  {
    id: "tangent",
    topic: "trigonometry",
    name: "Tangent",
    latex: "\\tan\\theta = \\frac{\\sin\\theta}{\\cos\\theta}",
    note: "Where cos θ ≠ 0.",
    keywords: ["tan", "sine", "cosine", "ratio"],
  },
  {
    id: "sine-of-sum",
    topic: "trigonometry",
    name: "Sine of a sum or difference",
    latex: "\\sin(a \\pm b) = \\sin a \\cos b \\pm \\cos a \\sin b",
    keywords: ["addition formula", "angle sum", "compound angle"],
  },
  {
    id: "cosine-of-sum",
    topic: "trigonometry",
    name: "Cosine of a sum or difference",
    latex: "\\cos(a \\pm b) = \\cos a \\cos b \\mp \\sin a \\sin b",
    keywords: ["addition formula", "angle sum", "compound angle"],
  },
  {
    id: "double-angle-sine",
    topic: "trigonometry",
    name: "Double angle: sine",
    latex: "\\sin 2\\theta = 2 \\sin\\theta \\cos\\theta",
    keywords: ["double angle", "identity"],
  },
  {
    id: "double-angle-cosine",
    topic: "trigonometry",
    name: "Double angle: cosine",
    latex: "\\cos 2\\theta = \\cos^2\\theta - \\sin^2\\theta",
    keywords: ["double angle", "identity"],
  },

  // Derivatives
  {
    id: "power-rule",
    topic: "derivatives",
    name: "Power rule",
    latex: "\\frac{d}{dx}\\, x^n = n x^{n-1}",
    keywords: ["differentiate", "polynomial", "exponent"],
  },
  {
    id: "product-rule",
    topic: "derivatives",
    name: "Product rule",
    latex: "(fg)' = f'g + fg'",
    keywords: ["differentiate", "multiply", "leibniz"],
  },
  {
    id: "quotient-rule",
    topic: "derivatives",
    name: "Quotient rule",
    latex: "\\left(\\frac{f}{g}\\right)' = \\frac{f'g - fg'}{g^2}",
    note: "Where g ≠ 0.",
    keywords: ["differentiate", "divide", "fraction"],
  },
  {
    id: "chain-rule",
    topic: "derivatives",
    name: "Chain rule",
    latex: "\\frac{d}{dx}\\, f\\big(g(x)\\big) = f'\\big(g(x)\\big)\\, g'(x)",
    keywords: ["differentiate", "composite", "function of a function"],
  },
  {
    id: "derivative-sine",
    topic: "derivatives",
    name: "Derivative of sine",
    latex: "\\frac{d}{dx}\\, \\sin x = \\cos x",
    keywords: ["differentiate", "trig", "sin"],
  },
  {
    id: "derivative-cosine",
    topic: "derivatives",
    name: "Derivative of cosine",
    latex: "\\frac{d}{dx}\\, \\cos x = -\\sin x",
    keywords: ["differentiate", "trig", "cos"],
  },
  {
    id: "derivative-exponential",
    topic: "derivatives",
    name: "Derivative of the exponential",
    latex: "\\frac{d}{dx}\\, e^x = e^x",
    keywords: ["differentiate", "exp", "e"],
  },
  {
    id: "derivative-logarithm",
    topic: "derivatives",
    name: "Derivative of the natural logarithm",
    latex: "\\frac{d}{dx}\\, \\ln x = \\frac{1}{x}",
    note: "For x > 0.",
    keywords: ["differentiate", "log", "ln"],
  },

  // Integrals
  {
    id: "integral-power",
    topic: "integrals",
    name: "Power rule for integrals",
    latex: "\\int x^n \\, dx = \\frac{x^{n+1}}{n+1} + C",
    note: "For n ≠ −1.",
    keywords: ["integrate", "antiderivative", "polynomial"],
  },
  {
    id: "integral-reciprocal",
    topic: "integrals",
    name: "Integral of 1/x",
    latex: "\\int \\frac{1}{x} \\, dx = \\ln|x| + C",
    keywords: ["integrate", "antiderivative", "logarithm", "ln"],
  },
  {
    id: "integral-exponential",
    topic: "integrals",
    name: "Integral of the exponential",
    latex: "\\int e^x \\, dx = e^x + C",
    keywords: ["integrate", "antiderivative", "exp"],
  },
  {
    id: "integral-sine",
    topic: "integrals",
    name: "Integral of sine",
    latex: "\\int \\sin x \\, dx = -\\cos x + C",
    keywords: ["integrate", "antiderivative", "trig", "sin"],
  },
  {
    id: "integral-cosine",
    topic: "integrals",
    name: "Integral of cosine",
    latex: "\\int \\cos x \\, dx = \\sin x + C",
    keywords: ["integrate", "antiderivative", "trig", "cos"],
  },
  {
    id: "integration-by-parts",
    topic: "integrals",
    name: "Integration by parts",
    latex: "\\int u \\, dv = uv - \\int v \\, du",
    keywords: ["integrate", "product", "parts"],
  },
  {
    id: "fundamental-theorem",
    topic: "integrals",
    name: "Fundamental theorem of calculus",
    latex: "\\int_a^b f(x) \\, dx = F(b) - F(a)",
    note: "Where F is an antiderivative of f.",
    keywords: ["definite integral", "evaluate", "area"],
  },
];
