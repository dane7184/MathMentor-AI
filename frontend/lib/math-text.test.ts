import { describe, expect, it } from "vitest";

import { parseMathText } from "./math-text";

describe("parseMathText", () => {
  it("returns plain text as one segment", () => {
    expect(parseMathText("Subtract 5 from both sides.")).toEqual([
      { type: "text", value: "Subtract 5 from both sides." },
    ]);
    expect(parseMathText("")).toEqual([]);
  });

  it("splits inline mathematics out of a sentence", () => {
    expect(parseMathText("So \\(x = 5\\) is the answer.")).toEqual([
      { type: "text", value: "So " },
      { type: "math", value: "x = 5", display: false },
      { type: "text", value: " is the answer." },
    ]);
  });

  it("recognises displayed mathematics", () => {
    expect(parseMathText("The formula is\n\\[\n x = \\frac{-b}{2a} \n\\]\nfor short.")).toEqual([
      { type: "text", value: "The formula is\n" },
      { type: "math", value: "x = \\frac{-b}{2a}", display: true },
      { type: "text", value: "\nfor short." },
    ]);
  });

  it("handles several formulas and formulas at either end", () => {
    expect(parseMathText("\\(a\\) and \\(b\\)")).toEqual([
      { type: "math", value: "a", display: false },
      { type: "text", value: " and " },
      { type: "math", value: "b", display: false },
    ]);
  });

  it("keeps brackets that belong to the LaTeX itself", () => {
    expect(parseMathText("\\(\\left(x+1\\right)^2\\)")).toEqual([
      { type: "math", value: "\\left(x+1\\right)^2", display: false },
    ]);
  });

  it("leaves an unclosed delimiter as text", () => {
    expect(parseMathText("Then \\(x = 5 and nothing closes it")).toEqual([
      { type: "text", value: "Then \\(x = 5 and nothing closes it" },
    ]);
  });

  it("does not treat ordinary brackets or dollar amounts as mathematics", () => {
    expect(parseMathText("It costs $5 (or $6).")).toEqual([{ type: "text", value: "It costs $5 (or $6)." }]);
  });
});
