"use client";

import { useMutation } from "@tanstack/react-query";
import { CircleCheck, CircleHelp, Sparkles } from "lucide-react";

import { MathText } from "@/components/math-text";
import { ErrorNotice } from "@/components/notice";
import { Tex } from "@/components/tex";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { api } from "@/lib/api";
import { OPERATION_LABELS, type Solution } from "@/types/domain";

interface SolutionViewProps {
  solution: Solution;
  /** Called with the solution after the tutor has added explanations to it. */
  onExplained?: (solution: Solution) => void;
}

/**
 * One result from the math engine: the problem as it was read, the steps, the answer, and
 * whether the engine could confirm it. An unverified result is always labelled as such.
 */
export function SolutionView({ solution, onExplained }: SolutionViewProps) {
  const explain = useMutation({
    mutationFn: () =>
      api<Solution>(`/problems/${solution.problemId}/solutions/${solution.id}/explanation`, { method: "POST" }),
    onSuccess: (explained) => onExplained?.(explained),
  });

  const explained = solution.steps.some((step) => step.explanation);
  // The last step restates the answer; with only that step there is no working to show.
  const working = solution.steps.length > 1 ? solution.steps : [];

  return (
    <article className="space-y-5 rounded-xl border bg-card p-5">
      <header className="space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h3 className="font-semibold">{OPERATION_LABELS[solution.operation]}</h3>
          {solution.verified ? (
            <Badge variant="success">
              <CircleCheck className="size-3.5" aria-hidden="true" />
              Verified
            </Badge>
          ) : (
            <Badge variant="warning">
              <CircleHelp className="size-3.5" aria-hidden="true" />
              Not verified
            </Badge>
          )}
        </div>
        <Tex latex={solution.inputLatex} display className="text-lg" />
      </header>

      {working.length > 0 && (
        <ol className="space-y-4 border-t pt-4">
          {working.map((step) => (
            <li key={step.number} className="flex gap-3">
              <span
                aria-hidden="true"
                className="flex size-7 shrink-0 items-center justify-center rounded-full bg-secondary text-sm font-semibold"
              >
                {step.number}
              </span>
              <div className="min-w-0 flex-1 space-y-1.5">
                <p className="text-sm">
                  <span className="sr-only">Step {step.number}: </span>
                  {step.description}
                  {!step.verified && <span className="text-warning-foreground"> (not verified)</span>}
                </p>
                <Tex latex={step.expressionLatex} display className="text-lg" />
                {step.explanation && (
                  <MathText text={step.explanation} className="rounded-lg bg-muted px-3 py-2 text-sm" />
                )}
              </div>
            </li>
          ))}
        </ol>
      )}

      <div className={solution.verified ? "rounded-lg bg-success p-4 text-success-foreground" : "rounded-lg bg-warning p-4 text-warning-foreground"}>
        <p className="text-xs font-medium tracking-wide uppercase">Answer</p>
        <Tex latex={solution.resultLatex} display className="py-1 text-xl" />
        <p className="text-sm">{solution.verification}</p>
      </div>

      {working.length === 0 && solution.steps[0]?.explanation && (
        <MathText text={solution.steps[0].explanation} className="rounded-lg bg-muted px-3 py-2 text-sm" />
      )}

      {solution.concepts.length > 0 && (
        <ul aria-label="Concepts" className="flex flex-wrap gap-1.5">
          {solution.concepts.map((concept) => (
            <li key={concept}>
              <Badge variant="outline">{concept}</Badge>
            </li>
          ))}
        </ul>
      )}

      <div className="space-y-3">
        <Button variant="outline" size="sm" disabled={explain.isPending} onClick={() => explain.mutate()}>
          <Sparkles aria-hidden="true" />
          {explain.isPending ? "Explaining…" : explained ? "Explain again" : "Explain the steps"}
        </Button>
        <ErrorNotice error={explain.error} />
      </div>
    </article>
  );
}
