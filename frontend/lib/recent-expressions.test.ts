import { beforeEach, describe, expect, it, vi } from "vitest";

import {
  clearRecentExpressions,
  getRecentExpressions,
  MAX_RECENT_EXPRESSIONS,
  RECENT_EXPRESSIONS_KEY,
  removeRecentExpression,
  resetRecentExpressionsCache,
  saveRecentExpression,
  subscribeToRecentExpressions,
} from "./recent-expressions";

beforeEach(() => {
  window.localStorage.clear();
  resetRecentExpressionsCache();
});

describe("recent expressions", () => {
  it("starts empty", () => {
    expect(getRecentExpressions()).toEqual([]);
  });

  it("saves newest first and persists to localStorage", () => {
    saveRecentExpression("x+1");
    saveRecentExpression("x+2");

    expect(getRecentExpressions().map((entry) => entry.latex)).toEqual(["x+2", "x+1"]);

    resetRecentExpressionsCache();
    expect(getRecentExpressions().map((entry) => entry.latex)).toEqual(["x+2", "x+1"]);
  });

  it("ignores blank input and trims whitespace", () => {
    saveRecentExpression("   ");
    saveRecentExpression("  x=1 ");

    expect(getRecentExpressions().map((entry) => entry.latex)).toEqual(["x=1"]);
  });

  it("moves an expression that is saved again to the top without duplicating it", () => {
    saveRecentExpression("a");
    saveRecentExpression("b");
    saveRecentExpression("a");

    expect(getRecentExpressions().map((entry) => entry.latex)).toEqual(["a", "b"]);
  });

  it("keeps only the most recent entries", () => {
    for (let i = 0; i < MAX_RECENT_EXPRESSIONS + 5; i++) saveRecentExpression(`x=${i}`);

    const entries = getRecentExpressions();
    expect(entries).toHaveLength(MAX_RECENT_EXPRESSIONS);
    expect(entries[0].latex).toBe(`x=${MAX_RECENT_EXPRESSIONS + 4}`);
  });

  it("removes one entry and clears all", () => {
    saveRecentExpression("a");
    saveRecentExpression("b");
    const [b] = getRecentExpressions();

    removeRecentExpression(b.id);
    expect(getRecentExpressions().map((entry) => entry.latex)).toEqual(["a"]);

    clearRecentExpressions();
    expect(getRecentExpressions()).toEqual([]);
  });

  it("returns a stable reference until the list changes", () => {
    saveRecentExpression("a");
    const first = getRecentExpressions();

    expect(getRecentExpressions()).toBe(first);
    saveRecentExpression("b");
    expect(getRecentExpressions()).not.toBe(first);
  });

  it("notifies subscribers on change and stops after unsubscribing", () => {
    const listener = vi.fn();
    const unsubscribe = subscribeToRecentExpressions(listener);

    saveRecentExpression("a");
    expect(listener).toHaveBeenCalledTimes(1);

    unsubscribe();
    saveRecentExpression("b");
    expect(listener).toHaveBeenCalledTimes(1);
  });

  it("treats corrupt or malformed stored data as empty", () => {
    window.localStorage.setItem(RECENT_EXPRESSIONS_KEY, "{not json");
    expect(getRecentExpressions()).toEqual([]);

    resetRecentExpressionsCache();
    window.localStorage.setItem(
      RECENT_EXPRESSIONS_KEY,
      JSON.stringify([{ id: "1", latex: "ok", savedAt: "2026-01-01T00:00:00Z" }, { latex: 5 }, null]),
    );
    expect(getRecentExpressions().map((entry) => entry.latex)).toEqual(["ok"]);
  });
});
