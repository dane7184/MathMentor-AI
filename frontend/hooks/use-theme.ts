"use client";

import { useSyncExternalStore } from "react";

import { getTheme, subscribeToTheme, type Theme } from "@/lib/theme";

/** Current theme. Reports "light" during server rendering and hydration. */
export function useTheme(): Theme {
  return useSyncExternalStore(subscribeToTheme, getTheme, () => "light");
}
