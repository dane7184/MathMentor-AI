"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowLeft, MessagesSquare, PenLine } from "lucide-react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";

import { ErrorNotice } from "@/components/notice";
import { Tex } from "@/components/tex";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { SolutionView } from "@/features/solving/components/solution-view";
import { api, ApiRequestError, imageContentUrl } from "@/lib/api";
import { formatDateTime } from "@/lib/format";
import type { ChatSession, Problem, Solution } from "@/types/domain";

/** One saved problem with everything the math engine has done with it. */
export function ProblemDetail() {
  const { problemId } = useParams<{ problemId: string }>();
  const router = useRouter();
  const queryClient = useQueryClient();

  const problem = useQuery({
    queryKey: ["problem", problemId],
    queryFn: ({ signal }) => api<Problem>(`/problems/${problemId}`, { signal }),
  });
  const solutions = useQuery({
    queryKey: ["solutions", problemId],
    queryFn: ({ signal }) => api<Solution[]>(`/problems/${problemId}/solutions`, { signal }),
  });

  const askTutor = useMutation({
    mutationFn: () => api<ChatSession>("/tutor/sessions", { method: "POST", json: { problemId } }),
    onSuccess: (session) => router.push(`/tutor/${session.id}`),
  });

  const back = (
    <Link href="/history" className="inline-flex items-center gap-1.5 text-sm text-muted-foreground hover:text-foreground">
      <ArrowLeft className="size-4" aria-hidden="true" />
      History
    </Link>
  );

  if (problem.isPending) return <Skeleton aria-label="Loading problem" className="h-64" />;
  if (problem.isError) {
    const missing = problem.error instanceof ApiRequestError && [400, 404].includes(problem.error.status);
    return (
      <div className="space-y-4">
        {back}
        {missing ? <p className="text-muted-foreground">This problem does not exist, or it was deleted.</p> : <ErrorNotice error={problem.error} />}
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {back}
      <header className="space-y-3">
        <div className="overflow-x-auto overflow-y-hidden rounded-xl border bg-card p-5 text-2xl">
          <Tex latex={problem.data.inputLatex} display />
        </div>
        <p className="text-sm text-muted-foreground">
          Saved {formatDateTime(problem.data.createdAt)}
          {problem.data.topic ? ` · ${problem.data.topic}` : ""}
        </p>
        {problem.data.imageId && (
          // The photo is served only to its owner, through this site's own server.
          // eslint-disable-next-line @next/next/no-img-element
          <img
            src={imageContentUrl(problem.data.imageId)}
            alt="The photo this problem was read from"
            className="max-h-64 rounded-lg border"
          />
        )}
        <div className="flex flex-wrap gap-2">
          <Button asChild variant="outline" size="sm">
            <Link href={`/workspace?expr=${encodeURIComponent(problem.data.inputLatex)}`}>
              <PenLine aria-hidden="true" />
              Open in the workspace
            </Link>
          </Button>
          <Button variant="outline" size="sm" disabled={askTutor.isPending} onClick={() => askTutor.mutate()}>
            <MessagesSquare aria-hidden="true" />
            Ask the tutor
          </Button>
        </div>
        <ErrorNotice error={askTutor.error} />
      </header>

      <section aria-labelledby="solutions-heading" className="space-y-4">
        <h2 id="solutions-heading" className="text-lg font-semibold">
          What the engine found
        </h2>
        {solutions.isPending ? (
          <Skeleton aria-label="Loading solutions" className="h-40" />
        ) : solutions.isError ? (
          <ErrorNotice error={solutions.error} />
        ) : solutions.data.length === 0 ? (
          <p className="text-sm text-muted-foreground">
            Nothing yet. Open the problem in the workspace to solve it.
          </p>
        ) : (
          solutions.data.map((solution) => (
            <SolutionView
              key={solution.id}
              solution={solution}
              onExplained={(explained) =>
                queryClient.setQueryData<Solution[]>(["solutions", problemId], (current) =>
                  current?.map((item) => (item.id === explained.id ? explained : item)),
                )
              }
            />
          ))
        )}
      </section>
    </div>
  );
}
