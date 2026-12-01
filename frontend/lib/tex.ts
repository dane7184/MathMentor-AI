import katex from "katex";

export type TexResult = { ok: true; html: string } | { ok: false; message: string };

/**
 * Commands the MathLive editor emits that KaTeX does not know. Mapping them here lets
 * the preview render exactly what the student typed.
 */
const MATHLIVE_MACROS: Record<string, string> = {
  "\\placeholder": "\\square",
  "\\differentialD": "\\mathrm{d}",
  "\\capitalDifferentialD": "\\mathrm{D}",
  "\\exponentialE": "\\mathrm{e}",
  "\\imaginaryI": "\\mathrm{i}",
  "\\imaginaryJ": "\\mathrm{j}",
};

/**
 * Renders LaTeX to an HTML string. KaTeX escapes its input and `trust` stays off, so the
 * result is safe to inject even when the LaTeX came from the user.
 */
export function renderTex(latex: string, options: { display?: boolean } = {}): TexResult {
  try {
    const html = katex.renderToString(latex, {
      displayMode: options.display ?? false,
      throwOnError: true,
      output: "htmlAndMathml",
      strict: "ignore",
      // KaTeX mutates the macros object, so every call gets its own copy.
      macros: { ...MATHLIVE_MACROS },
    });
    return { ok: true, html };
  } catch (error) {
    const raw = error instanceof Error ? error.message : "";
    const message = raw.replace(/^KaTeX parse error:\s*/, "") || "This expression could not be rendered.";
    return { ok: false, message };
  }
}
