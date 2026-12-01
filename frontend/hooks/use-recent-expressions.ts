"use client";

import { useSyncExternalStore } from "react";

import {
  getRecentExpressions,
  getServerRecentExpressions,
  subscribeToRecentExpressions,
  type RecentExpression,
} from "@/lib/recent-expressions";

/** Saved expressions, re-rendering when the list changes in this tab or another one. */
export function useRecentExpressions(): readonly RecentExpression[] {
  return useSyncExternalStore(
    subscribeToRecentExpressions,
    getRecentExpressions,
    getServerRecentExpressions,
  );
}
