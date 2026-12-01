import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render as renderBare, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import type { ReactElement } from "react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import {
  getRecentExpressions,
  resetRecentExpressionsCache,
  saveRecentExpression,
} from "@/lib/recent-expressions";

import { MathWorkspace } from "./math-workspace";

let searchParams = new URLSearchParams();

const push = vi.fn();

vi.mock("next/navigation", () => ({
  useSearchParams: () => searchParams,
  usePathname: () => "/workspace",
  useRouter: () => ({ push }),
}));

/** Who the fake server says is signed in; null for nobody. */
let signedInUser: { id: string; email: string; displayName: string } | null = null;
/** Requests the page made, other than asking who is signed in. */
let requests: { method: string; path: string; body: unknown }[] = [];

function envelope(status: number, data: unknown): Response {
  const body = status < 400 ? { success: true, data } : { success: false, error: data };
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
}

const SOLUTION = {
  id: "s1",
  problemId: "p1",
  operation: "SOLVE",
  status: "COMPLETED",
  inputLatex: "2 x + 5 = 15",
  variable: "x",
  resultLatex: "x = 5",
  verified: true,
  verification: "The solution satisfies the original equation when substituted back in.",
  steps: [
    { number: 1, description: "Subtract 5 from both sides.", expressionLatex: "2 x = 10", explanation: null, verified: true },
    { number: 2, description: "Divide both sides by 2.", expressionLatex: "x = 5", explanation: null, verified: true },
  ],
  concepts: [],
  createdAt: "2026-12-01T00:00:00Z",
};

function render(ui: ReactElement) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  return renderBare(<QueryClientProvider client={client}>{ui}</QueryClientProvider>);
}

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
  signedInUser = null;
  requests = [];
  vi.stubGlobal(
    "fetch",
    vi.fn(async (url: string, init?: RequestInit) => {
      const path = String(url).replace("/api/backend", "");
      if (path === "/users/me") {
        return signedInUser ? envelope(200, signedInUser) : envelope(401, { code: "UNAUTHORIZED", message: "x" });
      }
      const body = typeof init?.body === "string" ? JSON.parse(init.body) : null;
      requests.push({ method: init?.method ?? "GET", path, body });
      if (path === "/problems") return envelope(201, { id: "p1", inputLatex: body.inputLatex });
      if (path === "/problems/p1/solutions") {
        return body.operation === "FACTOR"
          ? envelope(422, { code: "NOT_AN_EXPRESSION", message: "Only an expression can be factored." })
          : envelope(201, SOLUTION);
      }
      return envelope(404, { code: "NOT_FOUND", message: "Not Found." });
    }),
  );
});

afterEach(() => {
  vi.unstubAllGlobals();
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

  it("asks a visitor who is not signed in to sign in before solving", async () => {
    render(<MathWorkspace />);

    expect(await screen.findByRole("heading", { name: "Sign in to continue" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Sign in" })).toHaveAttribute("href", "/login?next=%2Fworkspace");
    expect(screen.queryByRole("button", { name: "Solve" })).not.toBeInTheDocument();
  });

  it("saves the problem and shows the engine's steps and verified answer", async () => {
    signedInUser = { id: "u1", email: "ada@example.com", displayName: "Ada" };
    render(<MathWorkspace />);
    const solve = await screen.findByRole("button", { name: "Solve" });
    expect(solve).toBeDisabled();

    await userEvent.type(screen.getByLabelText("Math problem"), "2x+5=15");
    await userEvent.click(solve);

    expect(await screen.findByText("Subtract 5 from both sides.")).toBeInTheDocument();
    expect(screen.getByText("Divide both sides by 2.")).toBeInTheDocument();
    expect(screen.getByText("Verified")).toBeInTheDocument();
    expect(screen.getByText("The solution satisfies the original equation when substituted back in.")).toBeInTheDocument();
    expect(requests).toEqual([
      { method: "POST", path: "/problems", body: { inputLatex: "2x+5=15" } },
      { method: "POST", path: "/problems/p1/solutions", body: { operation: "SOLVE" } },
    ]);
  });

  it("saves a problem once however many operations are run on it, and shows why one failed", async () => {
    signedInUser = { id: "u1", email: "ada@example.com", displayName: "Ada" };
    render(<MathWorkspace />);
    await userEvent.type(screen.getByLabelText("Math problem"), "2x+5=15");

    await userEvent.click(await screen.findByRole("button", { name: "Solve" }));
    await screen.findByText("Verified");
    await userEvent.click(screen.getByRole("button", { name: "Factor" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Only an expression can be factored.");
    await waitFor(() => expect(requests.filter((request) => request.path === "/problems")).toHaveLength(1));
    expect(requests.map((request) => request.body)).toContainEqual({ operation: "FACTOR" });
  });
});
