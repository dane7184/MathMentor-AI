"use client";

import { queryOptions, useQuery } from "@tanstack/react-query";

import { auth } from "@/lib/api";
import type { User } from "@/types/domain";

export const sessionQuery = queryOptions({
  queryKey: ["session"] as const,
  queryFn: ({ signal }) => auth.currentUser(signal),
  staleTime: 60_000,
  retry: false,
});

export type SessionState =
  | { status: "loading"; user: null }
  | { status: "signed-out"; user: null }
  | { status: "signed-in"; user: User }
  /** The server could not be asked, so it is unknown whether anyone is signed in. */
  | { status: "unknown"; user: null };

/** Who is signed in, if anyone. */
export function useSession(): SessionState {
  const { data, isPending, isError } = useQuery(sessionQuery);
  if (isPending) return { status: "loading", user: null };
  if (isError) return { status: "unknown", user: null };
  return data ? { status: "signed-in", user: data } : { status: "signed-out", user: null };
}
