"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowLeft, CircleCheck, CircleX } from "lucide-react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useState, type FormEvent } from "react";

import { ErrorNotice } from "@/components/notice";
import { Tex } from "@/components/tex";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { MathField } from "@/features/workspace/components/math-field";
import { api, ApiRequestError } from "@/lib/api";
import type { AttemptResult, PracticeQuestion, PracticeSet as PracticeSetData } from "@/types/domain";

/** A practice set: its questions, each with a place to answer. */
export function PracticeSet() {
  const { setId } = useParams<{ setId: string }>();
  const set = useQuery({
    queryKey: ["practice-set", setId],
    queryFn: ({ signal }) => api<PracticeSetData>(`/practice/sets/${setId}`, { signal }),
  });

  const back = (
    <Link href="/practice" className="inline-flex items-center gap-1.5 text-sm text-muted-foreground hover:text-foreground">
      <ArrowLeft className="size-4" aria-hidden="true" />
      Practice
    </Link>
  );

  if (set.isPending) return <Skeleton aria-label="Loading practice set" className="h-64" />;
  if (set.isError) {
    const missing = set.error instanceof ApiRequestError && [400, 404].includes(set.error.status);
    return (
      <div className="space-y-4">
        {back}
        {missing ? <p className="text-muted-foreground">This practice set does not exist, or it was deleted.</p> : <ErrorNotice error={set.error} />}
      </div>
    );
  }

  const questions = set.data.questions ?? [];
  return (
    <div className="space-y-6">
      {back}
      <header className="flex flex-wrap items-end justify-between gap-3">
        <div className="space-y-1">
          <h1 className="font-display text-3xl font-semibold tracking-tight">{set.data.topicLabel}</h1>
          <p className="text-muted-foreground">
            Type your answer as you would write it. Several solutions can be separated by commas.
          </p>
        </div>
        <Badge variant={set.data.solvedCount === set.data.questionCount ? "success" : "outline"}>
          {set.data.solvedCount} of {set.data.questionCount} solved
        </Badge>
      </header>
      <ol className="space-y-4">
        {questions.map((question) => (
          <li key={question.id}>
            <Question setId={setId} question={question} />
          </li>
        ))}
      </ol>
    </div>
  );
}

function Question({ setId, question }: { setId: string; question: PracticeQuestion }) {
  const queryClient = useQueryClient();
  const [answer, setAnswer] = useState("");

  const attempt = useMutation({
    mutationFn: () =>
      api<AttemptResult>(`/practice/sets/${setId}/questions/${question.id}/attempts`, {
        method: "POST",
        json: { answerLatex: answer },
      }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["practice-set", setId] });
      void queryClient.invalidateQueries({ queryKey: ["practice-sets"] });
      void queryClient.invalidateQueries({ queryKey: ["practice-progress"] });
    },
  });

  function onSubmit(event: FormEvent) {
    event.preventDefault();
    if (answer.trim()) attempt.mutate();
  }

  const last = attempt.data;
  const outOfAttempts = !question.solved && last?.attemptsLeft === 0;
  const canAnswer = !question.solved && !outOfAttempts;

  return (
    <article className="space-y-4 rounded-xl border bg-card p-5">
      <header className="flex items-start justify-between gap-3">
        <div className="min-w-0 space-y-2">
          <p className="text-sm text-muted-foreground">
            <span className="font-medium text-foreground">Question {question.position}.</span> {question.instruction}
          </p>
          <div className="overflow-x-auto overflow-y-hidden text-xl">
            <Tex latex={question.questionLatex} display />
          </div>
        </div>
        {question.solved && (
          <Badge variant="success">
            <CircleCheck className="size-3.5" aria-hidden="true" />
            Solved
          </Badge>
        )}
      </header>

      {canAnswer && (
        <form onSubmit={onSubmit} className="space-y-3">
          <MathField value={answer} onChange={setAnswer} label={`Answer to question ${question.position}`} />
          <Button type="submit" disabled={attempt.isPending || answer.trim() === ""}>
            {attempt.isPending ? "Checking…" : "Check answer"}
          </Button>
        </form>
      )}

      <div aria-live="polite" className="space-y-3">
        {/* An answer that could not be read is not an attempt; say what was wrong with it. */}
        <ErrorNotice error={attempt.error} />
        {last && !attempt.isPending && !attempt.error && !last.correct && (
          <p className="flex items-center gap-2 text-sm text-danger-foreground">
            <CircleX className="size-4 shrink-0" aria-hidden="true" />
            Not quite.
            {last.attemptsLeft > 0
              ? ` ${last.attemptsLeft} ${last.attemptsLeft === 1 ? "attempt" : "attempts"} left.`
              : " No attempts left."}
          </p>
        )}
        {question.answerLatex && (
          <div className="rounded-lg bg-muted px-4 py-3">
            <p className="text-xs font-medium tracking-wide text-muted-foreground uppercase">
              {question.solved ? "Answer" : "The answer"}
            </p>
            <div className="overflow-x-auto overflow-y-hidden text-lg">
              <Tex latex={question.answerLatex} display />
            </div>
          </div>
        )}
      </div>
    </article>
  );
}
