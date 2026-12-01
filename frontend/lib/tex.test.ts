import { describe, expect, it } from "vitest";

import { renderTex } from "./tex";

describe("renderTex", () => {
  it("renders valid LaTeX to KaTeX markup", () => {
    const result = renderTex("x^2 + 1");

    expect(result.ok).toBe(true);
    if (result.ok) expect(result.html).toContain('class="katex"');
  });

  it("wraps display formulas in a display container", () => {
    const result = renderTex("\\frac{1}{2}", { display: true });

    expect(result.ok && result.html.includes("katex-display")).toBe(true);
  });

  it("reports invalid LaTeX instead of throwing", () => {
    const result = renderTex("\\frac{1}{");

    expect(result.ok).toBe(false);
    if (!result.ok) {
      expect(result.message).not.toBe("");
      expect(result.message).not.toMatch(/^KaTeX parse error/);
    }
  });

  it("renders the commands MathLive emits that KaTeX lacks", () => {
    for (const latex of ["\\frac{\\placeholder{}}{2}", "\\int x\\,\\differentialD x", "\\exponentialE^{x}"]) {
      expect(renderTex(latex).ok, latex).toBe(true);
    }
  });

  it("escapes markup in the input", () => {
    const result = renderTex("\\text{<img src=x onerror=alert(1)>}");

    expect(result.ok).toBe(true);
    if (result.ok) expect(result.html).not.toContain("<img");
  });
});
