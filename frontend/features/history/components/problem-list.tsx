"use client";

import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Camera, Trash2 } from "lucide-react";
import Link from "next/link";
import { useState } from "react";

import { ErrorNotice } from "@/components/notice";
import { Tex } from "@/components/tex";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { api } from "@/lib/api";
import { formatDateTime } from "@/lib/format";
import type { Page, Problem } from "@/types/domain";

interface ProblemListProps {
  /** Show only the newest few, without paging or deleting (for the dashboard). */
  preview?: number;
}

/** The signed-in user's saved problems, newest first. */
export function ProblemList({ preview }: ProblemListProps) {
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const size = preview ?? 10;

  const problems = useQuery({
    queryKey: ["problems", { page, size }],
    queryFn: ({ signal }) => api<Page<Problem>>(`/problems?page=${page}&size=${size}`, { signal }),
    placeholderData: keepPreviousData,
  });

  const remove = useMutation({
    mutationFn: (id: string) => api<void>(`/problems/${id}`, { method: "DELETE" }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["problems"] }),
  });

  if (problems.isPending) return <Skeleton aria-label="Loading problems" className="h-48" />;
  if (problems.isError) return <ErrorNotice error={problems.error} />;

  const { items, totalPages, totalItems } = problems.data;
  if (totalItems === 0) {
    return (
      <p className="text-sm text-muted-foreground">
        Nothing here yet. Problems you solve in the{" "}
        <Link href="/workspace" className="font-medium text-primary underline-offset-4 hover:underline">
          workspace
        </Link>{" "}
        are kept here.
      </p>
    );
  }

  return (
    <div className="space-y-4">
      <ErrorNotice error={remove.error} />
      <ul className="divide-y">
        {items.map((problem) => (
          <li key={problem.id} className="flex items-center gap-2 py-3">
            <Link
              href={`/history/${problem.id}`}
              className="-mx-2 block min-w-0 flex-1 rounded-lg px-2 py-1.5 hover:bg-muted"
              aria-label={`Open problem ${problem.inputLatex}`}
            >
              <div className="overflow-x-auto overflow-y-hidden">
                <Tex latex={problem.inputLatex} />
              </div>
              <div className="mt-1.5 flex flex-wrap items-center gap-2 text-xs text-muted-foreground">
                <span>{formatDateTime(problem.createdAt)}</span>
                {problem.topic && <Badge variant="outline">{problem.topic}</Badge>}
                {problem.source === "IMAGE" && (
                  <Badge variant="outline">
                    <Camera className="size-3" aria-hidden="true" />
                    From a photo
                  </Badge>
                )}
              </div>
            </Link>
            {!preview && (
              <Button
                variant="ghost"
                size="icon"
                className="text-muted-foreground"
                aria-label={`Delete problem ${problem.inputLatex}`}
                disabled={remove.isPending}
                onClick={() => {
                  if (window.confirm("Delete this problem and its solutions? This cannot be undone.")) {
                    remove.mutate(problem.id);
                  }
                }}
              >
                <Trash2 aria-hidden="true" />
              </Button>
            )}
          </li>
        ))}
      </ul>

      {!preview && totalPages > 1 && (
        <nav aria-label="Pages" className="flex items-center justify-between gap-3">
          <Button variant="outline" size="sm" disabled={page === 0} onClick={() => setPage(page - 1)}>
            Newer
          </Button>
          <p className="text-sm text-muted-foreground">
            Page {page + 1} of {totalPages}
          </p>
          <Button variant="outline" size="sm" disabled={page + 1 >= totalPages} onClick={() => setPage(page + 1)}>
            Older
          </Button>
        </nav>
      )}
    </div>
  );
}
