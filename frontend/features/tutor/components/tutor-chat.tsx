"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowLeft, Send } from "lucide-react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from "react";

import { MathText } from "@/components/math-text";
import { ErrorNotice, Notice } from "@/components/notice";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { api, ApiRequestError } from "@/lib/api";
import { cn } from "@/lib/utils";
import type { ChatExchange, ChatSession } from "@/types/domain";

const MAX_LENGTH = 4000;

/** One conversation with the tutor. */
export function TutorChat() {
  const { sessionId } = useParams<{ sessionId: string }>();
  const queryClient = useQueryClient();
  const [draft, setDraft] = useState("");
  const end = useRef<HTMLDivElement>(null);

  const session = useQuery({
    queryKey: ["tutor-session", sessionId],
    queryFn: ({ signal }) => api<ChatSession>(`/tutor/sessions/${sessionId}`, { signal }),
  });

  const send = useMutation({
    mutationFn: (content: string) =>
      api<ChatExchange>(`/tutor/sessions/${sessionId}/messages`, { method: "POST", json: { content } }),
    onSuccess: (exchange) => {
      setDraft("");
      queryClient.setQueryData<ChatSession>(["tutor-session", sessionId], (current) =>
        current
          ? {
              ...current,
              title: current.title ?? exchange.userMessage.content.slice(0, 60),
              messages: [...(current.messages ?? []), exchange.userMessage, exchange.tutorMessage],
            }
          : current,
      );
      void queryClient.invalidateQueries({ queryKey: ["tutor-sessions"] });
    },
  });

  const messageCount = session.data?.messages?.length ?? 0;
  useEffect(() => {
    // Keep the newest message, or the "thinking" line, in view.
    end.current?.scrollIntoView({ block: "end" });
  }, [messageCount, send.isPending]);

  function submit() {
    const content = draft.trim();
    if (content && !send.isPending) send.mutate(content);
  }

  function onSubmit(event: FormEvent) {
    event.preventDefault();
    submit();
  }

  function onKeyDown(event: KeyboardEvent<HTMLTextAreaElement>) {
    // Enter sends; Shift+Enter makes a new line.
    if (event.key === "Enter" && !event.shiftKey && !event.nativeEvent.isComposing) {
      event.preventDefault();
      submit();
    }
  }

  const back = (
    <Link href="/tutor" className="inline-flex items-center gap-1.5 text-sm text-muted-foreground hover:text-foreground">
      <ArrowLeft className="size-4" aria-hidden="true" />
      Tutor
    </Link>
  );

  if (session.isPending) return <Skeleton aria-label="Loading conversation" className="h-64" />;
  if (session.isError) {
    const missing = session.error instanceof ApiRequestError && [400, 404].includes(session.error.status);
    return (
      <div className="space-y-4">
        {back}
        {missing ? <p className="text-muted-foreground">This conversation does not exist, or it was deleted.</p> : <ErrorNotice error={session.error} />}
      </div>
    );
  }

  const messages = session.data.messages ?? [];
  const notConfigured = send.error instanceof ApiRequestError && send.error.code === "AI_NOT_CONFIGURED";

  return (
    <div className="space-y-5">
      {back}
      <header className="space-y-1">
        <h1 className="font-display text-2xl font-semibold tracking-tight">{session.data.title ?? "New conversation"}</h1>
        {session.data.problemId && (
          <p className="text-sm text-muted-foreground">
            About{" "}
            <Link href={`/history/${session.data.problemId}`} className="font-medium text-primary underline-offset-4 hover:underline">
              one of your problems
            </Link>
            . The tutor can see it and what the math engine found.
          </p>
        )}
      </header>

      <div aria-live="polite" className="space-y-3">
        {messages.length === 0 && !send.isPending && (
          <p className="text-sm text-muted-foreground">
            Ask about a method, a step you do not follow, or for a hint. The tutor gets its results from the math
            engine rather than calculating them itself.
          </p>
        )}
        {messages.map((message) => (
          <div key={message.id} className={cn("flex", message.role === "USER" ? "justify-end" : "justify-start")}>
            <div
              className={cn(
                "max-w-[85%] rounded-2xl px-4 py-2.5",
                message.role === "USER" ? "bg-primary text-primary-foreground" : "border bg-card",
              )}
            >
              <span className="sr-only">{message.role === "USER" ? "You: " : "Tutor: "}</span>
              <MathText text={message.content} />
            </div>
          </div>
        ))}
        {send.isPending && (
          <>
            <div className="flex justify-end">
              <div className="max-w-[85%] rounded-2xl bg-primary px-4 py-2.5 text-primary-foreground opacity-70">
                <MathText text={send.variables} />
              </div>
            </div>
            <p className="text-sm text-muted-foreground">The tutor is thinking…</p>
          </>
        )}
        <div ref={end} />
      </div>

      {notConfigured ? (
        <Notice>
          The tutor is not switched on for this server, so it cannot reply. Your message was not saved.
        </Notice>
      ) : (
        <ErrorNotice error={send.error} />
      )}

      <form onSubmit={onSubmit} className="flex items-end gap-2">
        <textarea
          aria-label="Message to the tutor"
          value={draft}
          onChange={(event) => setDraft(event.target.value)}
          onKeyDown={onKeyDown}
          rows={2}
          maxLength={MAX_LENGTH}
          placeholder="Ask a question…"
          className="min-h-11 flex-1 resize-y rounded-lg border border-input bg-card px-3 py-2.5 text-sm placeholder:text-muted-foreground"
        />
        <Button type="submit" size="icon" aria-label="Send" disabled={send.isPending || draft.trim() === ""}>
          <Send aria-hidden="true" />
        </Button>
      </form>
    </div>
  );
}
