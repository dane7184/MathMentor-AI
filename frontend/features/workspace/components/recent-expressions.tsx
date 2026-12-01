"use client";

import { Trash2 } from "lucide-react";
import Link from "next/link";

import { Tex } from "@/components/tex";
import { Button } from "@/components/ui/button";
import { useRecentExpressions } from "@/hooks/use-recent-expressions";
import { removeRecentExpression } from "@/lib/recent-expressions";

interface RecentExpressionsProps {
  /** Show at most this many entries. */
  limit?: number;
  /**
   * Called when an entry is chosen. Without it each entry links to the workspace with
   * the expression loaded.
   */
  onSelect?: (latex: string) => void;
  emptyMessage: string;
}

const itemClass =
  "block min-w-0 flex-1 rounded-lg px-3 py-2 text-left hover:bg-muted overflow-x-auto overflow-y-hidden";

/** Expressions saved in this browser, newest first. */
export function RecentExpressions({ limit, onSelect, emptyMessage }: RecentExpressionsProps) {
  const all = useRecentExpressions();
  const entries = limit ? all.slice(0, limit) : all;

  if (entries.length === 0) {
    return <p className="text-sm text-muted-foreground">{emptyMessage}</p>;
  }

  return (
    <ul className="-mx-3 space-y-1">
      {entries.map((entry) => (
        <li key={entry.id} className="flex items-center gap-1">
          {onSelect ? (
            <button
              type="button"
              className={itemClass}
              aria-label={`Load expression ${entry.latex}`}
              onClick={() => onSelect(entry.latex)}
            >
              <Tex latex={entry.latex} />
            </button>
          ) : (
            <Link
              href={`/workspace?expr=${encodeURIComponent(entry.latex)}`}
              className={itemClass}
              aria-label={`Open expression ${entry.latex} in the workspace`}
            >
              <Tex latex={entry.latex} />
            </Link>
          )}
          <Button
            variant="ghost"
            size="icon"
            className="text-muted-foreground"
            aria-label={`Remove expression ${entry.latex}`}
            onClick={() => removeRecentExpression(entry.id)}
          >
            <Trash2 aria-hidden="true" />
          </Button>
        </li>
      ))}
    </ul>
  );
}
