"use client";

import { useMutation, useQuery } from "@tanstack/react-query";
import { MessagesSquare } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";

import { ErrorNotice } from "@/components/notice";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { api } from "@/lib/api";
import { formatDateTime } from "@/lib/format";
import type { ChatSession, Page } from "@/types/domain";

/** Start a conversation with the tutor, or return to an earlier one. */
export function TutorHome() {
  const router = useRouter();
  const sessions = useQuery({
    queryKey: ["tutor-sessions"],
    queryFn: ({ signal }) => api<Page<ChatSession>>("/tutor/sessions?size=20", { signal }),
  });
  const start = useMutation({
    mutationFn: () => api<ChatSession>("/tutor/sessions", { method: "POST", json: {} }),
    onSuccess: (session) => router.push(`/tutor/${session.id}`),
  });

  return (
    <div className="space-y-6">
      <div className="space-y-3">
        <Button size="lg" disabled={start.isPending} onClick={() => start.mutate()}>
          <MessagesSquare aria-hidden="true" />
          {start.isPending ? "Starting…" : "New conversation"}
        </Button>
        <ErrorNotice error={start.error} />
      </div>

      <Card>
        <CardHeader>
          <CardTitle as="h2">Your conversations</CardTitle>
        </CardHeader>
        <CardContent>
          {sessions.isPending ? (
            <Skeleton aria-label="Loading conversations" className="h-24" />
          ) : sessions.isError ? (
            <ErrorNotice error={sessions.error} />
          ) : sessions.data.items.length === 0 ? (
            <p className="text-sm text-muted-foreground">
              No conversations yet. Start one here, or use “Ask the tutor” on a problem to talk about that problem.
            </p>
          ) : (
            <ul className="-mx-3 space-y-1">
              {sessions.data.items.map((session) => (
                <li key={session.id}>
                  <Link href={`/tutor/${session.id}`} className="block rounded-lg px-3 py-2.5 hover:bg-muted">
                    <span className="block truncate font-medium">{session.title ?? "New conversation"}</span>
                    <span className="text-sm text-muted-foreground">
                      {formatDateTime(session.createdAt)}
                      {session.problemId ? " · about a problem" : ""}
                    </span>
                  </Link>
                </li>
              ))}
            </ul>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
