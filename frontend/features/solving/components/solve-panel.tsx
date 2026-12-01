"use client";

import { useMutation } from "@tanstack/react-query";
import { ChartLine, MessagesSquare } from "lucide-react";
import { useRouter } from "next/navigation";
import { useRef, useState } from "react";

import { ErrorNotice } from "@/components/notice";
import { Button } from "@/components/ui/button";
import { SignedIn } from "@/features/auth/components/sign-in-gate";
import { FunctionGraph } from "@/features/graphs/components/function-graph";
import { api } from "@/lib/api";
import {
  OPERATION_LABELS,
  OPERATIONS,
  type ChatSession,
  type Operation,
  type Plot,
  type Problem,
  type Solution,
} from "@/types/domain";

import { SolutionView } from "./solution-view";

interface SolvePanelProps {
  /** The problem in the editor. */
  latex: string;
  /** The uploaded photo the problem was read from, if any. */
  imageId: string | null;
}

/**
 * Sends the problem in the editor to the math engine and shows what comes back. Every
 * operation, and the graph, is computed by the engine; nothing is worked out in the browser.
 */
export function SolvePanel(props: SolvePanelProps) {
  return (
    <SignedIn reason="Solving, graphs and the tutor work on problems saved to your account.">
      <SignedInSolvePanel {...props} />
    </SignedIn>
  );
}

function SignedInSolvePanel({ latex, imageId }: SolvePanelProps) {
  const router = useRouter();
  const [solutions, setSolutions] = useState<Solution[]>([]);
  const [plot, setPlot] = useState<Plot | null>(null);
  // The saved problem for the text currently in the editor, so that running several
  // operations on one problem does not save it several times.
  const saved = useRef<{ key: string; problem: Problem } | null>(null);

  const source = latex.trim();
  const isEmpty = source === "";

  async function saveProblem(): Promise<Problem> {
    const key = `${imageId ?? ""}|${source}`;
    if (saved.current?.key === key) return saved.current.problem;
    const problem = await api<Problem>("/problems", {
      method: "POST",
      json: { inputLatex: source, ...(imageId ? { imageId } : {}) },
    });
    saved.current = { key, problem };
    return problem;
  }

  const run = useMutation({
    mutationFn: async (operation: Operation) => {
      const problem = await saveProblem();
      return api<Solution>(`/problems/${problem.id}/solutions`, { method: "POST", json: { operation } });
    },
    onSuccess: (solution) => setSolutions((current) => [solution, ...current].slice(0, 6)),
  });

  const graph = useMutation({
    mutationFn: () => api<Plot>("/graphs/plot", { method: "POST", json: { latex: source } }),
    onSuccess: setPlot,
  });

  const askTutor = useMutation({
    mutationFn: async () => {
      const problem = await saveProblem();
      return api<ChatSession>("/tutor/sessions", { method: "POST", json: { problemId: problem.id } });
    },
    onSuccess: (session) => router.push(`/tutor/${session.id}`),
  });

  const busy = run.isPending || graph.isPending || askTutor.isPending;

  return (
    <div className="space-y-5">
      <div role="group" aria-label="What to do with the problem" className="flex flex-wrap gap-2">
        {OPERATIONS.map((operation) => (
          <Button
            key={operation}
            variant={operation === "SOLVE" ? "primary" : "outline"}
            disabled={isEmpty || busy}
            onClick={() => run.mutate(operation)}
          >
            {run.isPending && run.variables === operation ? "Working…" : OPERATION_LABELS[operation]}
          </Button>
        ))}
        <Button variant="outline" disabled={isEmpty || busy} onClick={() => graph.mutate()}>
          <ChartLine aria-hidden="true" />
          {graph.isPending ? "Plotting…" : "Graph"}
        </Button>
        <Button variant="ghost" disabled={isEmpty || busy} onClick={() => askTutor.mutate()}>
          <MessagesSquare aria-hidden="true" />
          Ask the tutor
        </Button>
      </div>

      {isEmpty && <p className="text-sm text-muted-foreground">Write a problem above, then choose what to do with it.</p>}

      <ErrorNotice error={run.error ?? graph.error ?? askTutor.error} />

      {plot && <FunctionGraph plot={plot} />}

      <div aria-live="polite" className="space-y-4">
        {solutions.map((solution) => (
          <SolutionView
            key={solution.id}
            solution={solution}
            onExplained={(explained) =>
              setSolutions((current) => current.map((item) => (item.id === explained.id ? explained : item)))
            }
          />
        ))}
      </div>
    </div>
  );
}
