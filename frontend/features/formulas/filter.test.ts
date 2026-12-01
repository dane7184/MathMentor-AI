import { describe, expect, it } from "vitest";

import { renderTex } from "@/lib/tex";

import { FORMULAS, FORMULA_TOPICS } from "./data";
import { filterFormulas } from "./filter";

const names = (topic: Parameters<typeof filterFormulas>[1], query: string) =>
  filterFormulas(FORMULAS, topic, query).map((formula) => formula.name);

describe("filterFormulas", () => {
  it("returns everything when there is no topic and no search", () => {
    expect(filterFormulas(FORMULAS, "all", "")).toHaveLength(FORMULAS.length);
    expect(filterFormulas(FORMULAS, "all", "   ")).toHaveLength(FORMULAS.length);
  });

  it("limits results to a topic", () => {
    const derivatives = filterFormulas(FORMULAS, "derivatives", "");

    expect(derivatives.length).toBeGreaterThan(0);
    expect(derivatives.every((formula) => formula.topic === "derivatives")).toBe(true);
  });

  it("matches the name, the note and the keywords, ignoring case", () => {
    expect(names("all", "QUADRATIC formula")).toEqual(["Quadratic formula"]);
    expect(names("all", "where f is an antiderivative")).toEqual(["Fundamental theorem of calculus"]);
    expect(names("all", "leibniz")).toEqual(["Product rule"]);
  });

  it("requires every word of the search to match", () => {
    expect(names("all", "double angle")).toEqual(["Double angle: sine", "Double angle: cosine"]);
    expect(names("all", "double sine")).toEqual(["Double angle: sine"]);
    expect(names("all", "double banana")).toEqual([]);
  });

  it("matches from the start of a word, so sine does not find cosine", () => {
    expect(names("trigonometry", "sin")).not.toContain("Double angle: cosine");
    expect(names("all", "cos")).toContain("Derivative of cosine");
    expect(names("all", "cos")).not.toContain("Derivative of sine");
    expect(names("all", "fact")).toContain("Difference of squares");
  });

  it("combines the topic with the search", () => {
    expect(names("derivatives", "sin")).toEqual(["Derivative of sine"]);
    expect(names("integrals", "sin")).toEqual(["Integral of sine"]);
    expect(names("algebra", "sin")).toEqual([]);
  });
});

describe("the formula reference", () => {
  it("has unique ids and only known topics", () => {
    const topics = new Set(FORMULA_TOPICS.map((topic) => topic.id));

    expect(new Set(FORMULAS.map((formula) => formula.id)).size).toBe(FORMULAS.length);
    for (const formula of FORMULAS) expect(topics.has(formula.topic), formula.id).toBe(true);
  });

  it("has at least one formula in every topic", () => {
    for (const topic of FORMULA_TOPICS) {
      expect(filterFormulas(FORMULAS, topic.id, "").length, topic.label).toBeGreaterThan(0);
    }
  });

  it("contains only LaTeX that can be typeset", () => {
    for (const formula of FORMULAS) {
      expect(renderTex(formula.latex, { display: true }).ok, formula.id).toBe(true);
    }
  });
});
