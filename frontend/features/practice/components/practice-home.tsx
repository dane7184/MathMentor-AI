"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";

import { ErrorNotice } from "@/components/notice";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { SelectField } from "@/components/ui/field";
import { Skeleton } from "@/components/ui/skeleton";
import { api } from "@/lib/api";
import { formatDateTime } from "@/lib/format";
import type {
  Difficulty,
  Page,
  PracticeOptions,
  PracticeProgress,
  PracticeSet,
  PracticeTopic,
} from "@/types/domain";

const DIFFICULTY_LABELS: Record<Difficulty, string> = { EASY: "Easy", MEDIUM: "Medium", HARD: "Hard" };

/** Start a practice set, see progress per topic, and return to earlier sets. */
export function PracticeHome() {
  return (
    <div className="space-y-6">
      <div className="grid gap-6 lg:grid-cols-[20rem_minmax(0,1fr)]">
        <StartSet />
        <ProgressTable />
      </div>
      <RecentSets />
    </div>
  );
}

function StartSet() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [topic, setTopic] = useState<PracticeTopic>("LINEAR_EQUATIONS");
  const [difficulty, setDifficulty] = useState<Difficulty>("EASY");
  const [count, setCount] = useState(5);

  const options = useQuery({
    queryKey: ["practice-options"],
    queryFn: ({ signal }) => api<PracticeOptions>("/practice/options", { signal }),
    staleTime: Infinity,
  });

  const start = useMutation({
    mutationFn: () => api<PracticeSet>("/practice/sets", { method: "POST", json: { topic, difficulty, count } }),
    onSuccess: (set) => {
      queryClient.setQueryData(["practice-set", set.id], set);
      void queryClient.invalidateQueries({ queryKey: ["practice-sets"] });
      void queryClient.invalidateQueries({ queryKey: ["practice-progress"] });
      router.push(`/practice/${set.id}`);
    },
  });

  function onSubmit(event: FormEvent) {
    event.preventDefault();
    start.mutate();
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle as="h2">New practice set</CardTitle>
        <CardDescription>Questions are generated fresh each time.</CardDescription>
      </CardHeader>
      <CardContent>
        {options.isPending ? (
          <Skeleton aria-label="Loading options" className="h-56" />
        ) : options.isError ? (
          <ErrorNotice error={options.error} />
        ) : (
          <form onSubmit={onSubmit} className="space-y-4">
            <SelectField label="Topic" value={topic} onChange={(event) => setTopic(event.target.value as PracticeTopic)}>
              {options.data.topics.map((option) => (
                <option key={option.topic} value={option.topic}>
                  {option.label}
                </option>
              ))}
            </SelectField>
            <SelectField
              label="Difficulty"
              value={difficulty}
              onChange={(event) => setDifficulty(event.target.value as Difficulty)}
            >
              {options.data.difficulties.map((option) => (
                <option key={option} value={option}>
                  {DIFFICULTY_LABELS[option]}
                </option>
              ))}
            </SelectField>
            <SelectField label="Questions" value={count} onChange={(event) => setCount(Number(event.target.value))}>
              {[3, 5, 10].filter((value) => value <= options.data.maxQuestions).map((value) => (
                <option key={value} value={value}>
                  {value}
                </option>
              ))}
            </SelectField>
            <ErrorNotice error={start.error} />
            <Button type="submit" className="w-full" disabled={start.isPending}>
              {start.isPending ? "Generating…" : "Start"}
            </Button>
          </form>
        )}
      </CardContent>
    </Card>
  );
}

export function ProgressTable() {
  const progress = useQuery({
    queryKey: ["practice-progress"],
    queryFn: ({ signal }) => api<PracticeProgress>("/practice/progress", { signal }),
  });

  return (
    <Card>
      <CardHeader>
        <CardTitle as="h2">Progress</CardTitle>
        <CardDescription>Questions you have solved, by topic.</CardDescription>
      </CardHeader>
      <CardContent>
        {progress.isPending ? (
          <Skeleton aria-label="Loading progress" className="h-56" />
        ) : progress.isError ? (
          <ErrorNotice error={progress.error} />
        ) : progress.data.questions === 0 ? (
          <p className="text-sm text-muted-foreground">No practice yet. Start a set to see your progress here.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b text-left text-muted-foreground">
                  <th scope="col" className="py-2 pr-3 font-medium">Topic</th>
                  <th scope="col" className="px-3 py-2 text-right font-medium">Solved</th>
                  <th scope="col" className="px-3 py-2 text-right font-medium">First try</th>
                  <th scope="col" className="py-2 pl-3 text-right font-medium">Questions</th>
                </tr>
              </thead>
              <tbody className="divide-y">
                {progress.data.topics
                  .filter((topic) => topic.questions > 0)
                  .map((topic) => (
                    <tr key={topic.topic}>
                      <th scope="row" className="py-2.5 pr-3 text-left font-medium">{topic.label}</th>
                      <td className="px-3 py-2.5 text-right tabular-nums">{topic.solved}</td>
                      <td className="px-3 py-2.5 text-right tabular-nums">{topic.solvedFirstTry}</td>
                      <td className="py-2.5 pl-3 text-right tabular-nums">{topic.questions}</td>
                    </tr>
                  ))}
              </tbody>
              <tfoot>
                <tr className="border-t font-medium">
                  <th scope="row" className="py-2.5 pr-3 text-left">All topics</th>
                  <td className="px-3 py-2.5 text-right tabular-nums">{progress.data.solved}</td>
                  <td className="px-3 py-2.5 text-right tabular-nums">{progress.data.solvedFirstTry}</td>
                  <td className="py-2.5 pl-3 text-right tabular-nums">{progress.data.questions}</td>
                </tr>
              </tfoot>
            </table>
          </div>
        )}
      </CardContent>
    </Card>
  );
}

function RecentSets() {
  const sets = useQuery({
    queryKey: ["practice-sets"],
    queryFn: ({ signal }) => api<Page<PracticeSet>>("/practice/sets?size=10", { signal }),
  });

  return (
    <Card>
      <CardHeader>
        <CardTitle as="h2">Your sets</CardTitle>
      </CardHeader>
      <CardContent>
        {sets.isPending ? (
          <Skeleton aria-label="Loading sets" className="h-24" />
        ) : sets.isError ? (
          <ErrorNotice error={sets.error} />
        ) : sets.data.items.length === 0 ? (
          <p className="text-sm text-muted-foreground">Sets you start are listed here so you can come back to them.</p>
        ) : (
          <ul className="-mx-3 space-y-1">
            {sets.data.items.map((set) => (
              <li key={set.id}>
                <Link
                  href={`/practice/${set.id}`}
                  className="flex flex-wrap items-center justify-between gap-2 rounded-lg px-3 py-2.5 hover:bg-muted"
                >
                  <span>
                    <span className="font-medium">{set.topicLabel}</span>{" "}
                    <span className="text-sm text-muted-foreground">
                      · {DIFFICULTY_LABELS[set.difficulty]} · {formatDateTime(set.createdAt)}
                    </span>
                  </span>
                  <Badge variant={set.solvedCount === set.questionCount ? "success" : "outline"}>
                    {set.solvedCount} of {set.questionCount} solved
                  </Badge>
                </Link>
              </li>
            ))}
          </ul>
        )}
      </CardContent>
    </Card>
  );
}
