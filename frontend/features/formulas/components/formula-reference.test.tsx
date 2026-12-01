import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { FORMULAS } from "../data";
import { FormulaReference } from "./formula-reference";

// jsdom cannot compute styles for KaTeX's MathML; show the LaTeX source instead.
vi.mock("@/components/tex", () => ({
  Tex: ({ latex }: { latex: string }) => <span>{latex}</span>,
}));

describe("FormulaReference", () => {
  it("lists every formula to begin with", () => {
    render(<FormulaReference />);

    expect(screen.getByRole("status")).toHaveTextContent(`${FORMULAS.length} formulas`);
    expect(screen.getByRole("heading", { name: "Quadratic formula" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "All" })).toHaveAttribute("aria-pressed", "true");
  });

  it("narrows the list as the student types", async () => {
    render(<FormulaReference />);

    await userEvent.type(screen.getByRole("searchbox", { name: "Search formulas" }), "chain");

    expect(screen.getByRole("status")).toHaveTextContent("1 formula");
    expect(screen.getByRole("heading", { name: "Chain rule" })).toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: "Quadratic formula" })).not.toBeInTheDocument();
  });

  it("filters by topic", async () => {
    render(<FormulaReference />);

    await userEvent.click(screen.getByRole("button", { name: "Trigonometry" }));

    expect(screen.getByRole("button", { name: "Trigonometry" })).toHaveAttribute("aria-pressed", "true");
    expect(screen.getByRole("button", { name: "All" })).toHaveAttribute("aria-pressed", "false");
    expect(screen.getByRole("heading", { name: "Pythagorean identity" })).toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: "Chain rule" })).not.toBeInTheDocument();
  });

  it("says so when nothing matches", async () => {
    render(<FormulaReference />);

    await userEvent.type(screen.getByRole("searchbox"), "zzzz");

    expect(screen.getByRole("status")).toHaveTextContent("0 formulas");
    expect(screen.getByText(/No formula matches/)).toBeInTheDocument();
  });
});
