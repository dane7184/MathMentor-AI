/**
 * Expressions the student saved from the workspace. They live in this browser's
 * localStorage only: there are no accounts yet, so nothing is sent to the backend.
 */
export interface RecentExpression {
  id: string;
  latex: string;
  /** ISO 8601 timestamp. */
  savedAt: string;
}

export const RECENT_EXPRESSIONS_KEY = "mathmentor.recent-expressions";
export const MAX_RECENT_EXPRESSIONS = 20;

const EMPTY: readonly RecentExpression[] = Object.freeze([]);

let cache: readonly RecentExpression[] | null = null;
const listeners = new Set<() => void>();

function isRecentExpression(value: unknown): value is RecentExpression {
  if (typeof value !== "object" || value === null) return false;
  const entry = value as Record<string, unknown>;
  return (
    typeof entry.id === "string" &&
    typeof entry.latex === "string" &&
    typeof entry.savedAt === "string"
  );
}

function read(): readonly RecentExpression[] {
  try {
    const raw = window.localStorage.getItem(RECENT_EXPRESSIONS_KEY);
    if (!raw) return EMPTY;
    const parsed: unknown = JSON.parse(raw);
    if (!Array.isArray(parsed)) return EMPTY;
    return parsed.filter(isRecentExpression).slice(0, MAX_RECENT_EXPRESSIONS);
  } catch {
    // Storage disabled or the stored value is corrupt: behave as if nothing is saved.
    return EMPTY;
  }
}

function write(next: readonly RecentExpression[]): void {
  cache = next;
  try {
    window.localStorage.setItem(RECENT_EXPRESSIONS_KEY, JSON.stringify(next));
  } catch {
    // Quota exceeded or storage disabled: keep the in-memory list for this session.
  }
  listeners.forEach((listener) => listener());
}

/** Returns the same array reference until the list changes (required by useSyncExternalStore). */
export function getRecentExpressions(): readonly RecentExpression[] {
  cache ??= read();
  return cache;
}

export function getServerRecentExpressions(): readonly RecentExpression[] {
  return EMPTY;
}

/** Saves an expression at the top of the list. Saving one that exists moves it to the top. */
export function saveRecentExpression(latex: string): void {
  const trimmed = latex.trim();
  if (!trimmed) return;

  const others = getRecentExpressions().filter((entry) => entry.latex !== trimmed);
  const entry: RecentExpression = {
    id: crypto.randomUUID(),
    latex: trimmed,
    savedAt: new Date().toISOString(),
  };
  write([entry, ...others].slice(0, MAX_RECENT_EXPRESSIONS));
}

export function removeRecentExpression(id: string): void {
  write(getRecentExpressions().filter((entry) => entry.id !== id));
}

export function clearRecentExpressions(): void {
  write(EMPTY);
}

export function subscribeToRecentExpressions(listener: () => void): () => void {
  listeners.add(listener);

  // Keeps several open tabs in sync.
  const onStorage = (event: StorageEvent) => {
    if (event.key !== null && event.key !== RECENT_EXPRESSIONS_KEY) return;
    cache = null;
    listener();
  };
  window.addEventListener("storage", onStorage);

  return () => {
    listeners.delete(listener);
    window.removeEventListener("storage", onStorage);
  };
}

/** Drops the in-memory copy so the next read comes from localStorage. For tests. */
export function resetRecentExpressionsCache(): void {
  cache = null;
}
