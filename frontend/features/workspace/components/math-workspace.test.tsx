import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import {
  getRecentExpressions,
  resetRecentExpressionsCache,
  saveRecentExpression,
} from "@/lib/recent-expressions";

import { MathWorkspace } from "./math-workspace";

let searchParams = new URLSearchParams();

vi.mock("next/navigation", () => ({
  useSearchParams: () => searchParams,
}));

// jsdom cannot compute styles for KaTeX's MathML, which accessible-name queries need, so
// buttons show the LaTeX source here. The preview still renders through real KaTeX.
vi.mock("@/components/tex", () => ({
  Tex: ({ latex }: { latex: string }) => <span>{latex}</span>,
}));

// MathLive needs a real browser. The stand-in is a text box with the same contract.
vi.mock("./math-field", () => ({
  MathField: ({
    value,
    onChange,
    label,
  }: {
    value: string;
    onChange: (latex: string) => void;
    label: string;
  }) => <input aria-label={label} value={value} onChange={(event) => onChange(event.target.value)} />,
}));

beforeEach(() => {
  searchParams = new URLSearchParams();
  window.localStorage.clear();
  resetRecentExpressionsCache();
});

describe("MathWorkspace", () => {
  it("starts empty with the actions disabled", () => {
    render(<MathWorkspace />);

    expect(screen.getByText("Start typing to see your problem here.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Save" })).toBeDisabled();
    expect(screen.getByRole("button", { name: "Copy LaTeX" })).toBeDisabled();
    expect(screen.getByRole("button", { name: "Clear" })).toBeDisabled();
  });

  it("loads the expression given in the URL", () => {
    searchParams = new URLSearchParams({ expr: "x^2=4" });

    render(<MathWorkspace />);

    expect(screen.getByLabelText("Math problem")).toHaveValue("x^2=4");
  });

  it("shows the typed expression as a preview and as LaTeX", async () => {
    const { container } = render(<MathWorkspace />);

    await userEvent.type(screen.getByLabelText("Math problem"), "x+1");

    expect(container.querySelector(".katex")).not.toBeNull();
    expect(container.querySelector("pre")).toHaveTextContent("x+1");
  });

  it("explains invalid input instead of rendering it", async () => {
    render(<MathWorkspace />);

    await userEvent.type(screen.getByLabelText("Math problem"), "\\frac");

    expect(screen.getByText(/This can't be displayed yet/)).toBeInTheDocument();
  });

  it("loads an example into the editor", async () => {
    render(<MathWorkspace />);

    await userEvent.click(screen.getByRole("button", { name: /Quadratic equation/ }));

    expect(screen.getByLabelText("Math problem")).toHaveValue("x^2-5x+6=0");
  });

  it("saves the expression and lists it under Recent", async () => {
    render(<MathWorkspace />);

    await userEvent.type(screen.getByLabelText("Math problem"), "y=2");
    await userEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(screen.getByRole("status")).toHaveTextContent("Saved to your recent expressions.");
    expect(getRecentExpressions().map((entry) => entry.latex)).toEqual(["y=2"]);
    expect(screen.getByRole("button", { name: "Load expression y=2" })).toBeInTheDocument();
  });

  it("loads and removes a saved expression", async () => {
    saveRecentExpression("a=1");
    render(<MathWorkspace />);

    await userEvent.click(screen.getByRole("button", { name: "Load expression a=1" }));
    expect(screen.getByLabelText("Math problem")).toHaveValue("a=1");

    await userEvent.click(screen.getByRole("button", { name: "Remove expression a=1" }));
    expect(screen.queryByRole("button", { name: "Load expression a=1" })).not.toBeInTheDocument();
    expect(screen.getByText("Expressions you save will be listed here.")).toBeInTheDocument();
  });

  it("clears the editor", async () => {
    render(<MathWorkspace />);
    const editor = screen.getByLabelText("Math problem");

    await userEvent.type(editor, "x");
    await userEvent.click(screen.getByRole("button", { name: "Clear" }));

    expect(editor).toHaveValue("");
    expect(screen.getByRole("button", { name: "Save" })).toBeDisabled();
  });

  it("says that solving is not available yet", () => {
    render(<MathWorkspace />);

    const heading = screen.getByRole("heading", { name: "Step-by-step solution" });
    const card = heading.closest("div.rounded-xl");
    expect(card).not.toBeNull();
    expect(within(card as HTMLElement).getByText("Not available yet")).toBeInTheDocument();
  });
});
