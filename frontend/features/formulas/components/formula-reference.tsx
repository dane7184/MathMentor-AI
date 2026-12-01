"use client";

import { Search } from "lucide-react";
import { useState } from "react";

import { Tex } from "@/components/tex";
import { Card, CardContent } from "@/components/ui/card";
import { cn } from "@/lib/utils";

import { FORMULAS, FORMULA_TOPICS, type FormulaTopic } from "../data";
import { filterFormulas } from "../filter";

const TOPIC_OPTIONS: readonly { id: FormulaTopic | "all"; label: string }[] = [
  { id: "all", label: "All" },
  ...FORMULA_TOPICS,
];

const TOPIC_LABELS = new Map(FORMULA_TOPICS.map((topic) => [topic.id, topic.label]));

/** Searchable list of standard formulas, grouped by topic. */
export function FormulaReference() {
  const [topic, setTopic] = useState<FormulaTopic | "all">("all");
  const [query, setQuery] = useState("");

  const formulas = filterFormulas(FORMULAS, topic, query);

  return (
    <div className="space-y-6">
      <div className="space-y-4">
        <div className="relative max-w-md">
          <Search
            className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground"
            aria-hidden="true"
          />
          <input
            type="search"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Search, for example “chain rule” or “factor”"
            aria-label="Search formulas"
            className="h-10 w-full rounded-lg border border-input bg-card pr-3 pl-9 text-sm placeholder:text-muted-foreground"
          />
        </div>

        <div role="group" aria-label="Topic" className="flex flex-wrap gap-2">
          {TOPIC_OPTIONS.map((option) => (
            <button
              key={option.id}
              type="button"
              aria-pressed={topic === option.id}
              onClick={() => setTopic(option.id)}
              className={cn(
                "rounded-full border px-3 py-1.5 text-sm font-medium transition-colors",
                topic === option.id
                  ? "border-primary bg-primary text-primary-foreground"
                  : "bg-card text-muted-foreground hover:bg-muted hover:text-foreground",
              )}
            >
              {option.label}
            </button>
          ))}
        </div>
      </div>

      <p role="status" className="text-sm text-muted-foreground">
        {formulas.length === 1 ? "1 formula" : `${formulas.length} formulas`}
      </p>

      {formulas.length === 0 ? (
        <p className="text-muted-foreground">
          No formula matches. Try a different word, or choose “All” to search every topic.
        </p>
      ) : (
        <ul className="grid gap-4 md:grid-cols-2">
          {formulas.map((formula) => (
            <li key={formula.id}>
              <Card className="h-full">
                <CardContent className="space-y-3">
                  <div className="flex items-baseline justify-between gap-3">
                    <h2 className="font-semibold">{formula.name}</h2>
                    <span className="shrink-0 text-xs text-muted-foreground">
                      {TOPIC_LABELS.get(formula.topic)}
                    </span>
                  </div>
                  <div className="rounded-lg bg-muted px-3 py-4 text-lg">
                    <Tex latex={formula.latex} display />
                  </div>
                  {formula.note && <p className="text-sm text-muted-foreground">{formula.note}</p>}
                </CardContent>
              </Card>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
