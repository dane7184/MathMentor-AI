"use client";

import { Bookmark, Check, Copy, X } from "lucide-react";
import { useSearchParams } from "next/navigation";
import { useRef, useState } from "react";

import { Tex } from "@/components/tex";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { PhotoInput } from "@/features/solving/components/photo-input";
import { SolvePanel } from "@/features/solving/components/solve-panel";
import { EXAMPLE_PROBLEMS, SYMBOL_SHORTCUTS } from "@/features/workspace/data";
import { saveRecentExpression } from "@/lib/recent-expressions";
import { renderTex } from "@/lib/tex";

import { MathField, type MathFieldHandle } from "./math-field";
import { RecentExpressions } from "./recent-expressions";

type Notice = "saved" | "copied" | "copy-failed" | null;

const NOTICE_TEXT: Record<Exclude<Notice, null>, string> = {
  saved: "Saved to your recent expressions.",
  copied: "LaTeX copied to the clipboard.",
  "copy-failed": "Copying is blocked in this browser. Select the LaTeX and copy it manually.",
};

/**
 * Where a student writes a problem, checks how it reads, and has the math engine work on
 * it. Writing and previewing need no account; solving does.
 */
export function MathWorkspace() {
  const searchParams = useSearchParams();
  const [latex, setLatex] = useState(() => searchParams.get("expr") ?? "");
  const [notice, setNotice] = useState<Notice>(null);
  // Set while the problem in the editor came from an uploaded photo.
  const [imageId, setImageId] = useState<string | null>(null);
  const fieldRef = useRef<MathFieldHandle>(null);

  const isEmpty = latex.trim() === "";
  const preview = isEmpty ? null : renderTex(latex, { display: true });

  function update(next: string) {
    setLatex(next);
    setNotice(null);
  }

  function save() {
    saveRecentExpression(latex);
    setNotice("saved");
  }

  async function copy() {
    try {
      await navigator.clipboard.writeText(latex);
      setNotice("copied");
    } catch {
      setNotice("copy-failed");
    }
  }

  return (
    <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_20rem]">
      <div className="space-y-6">
        <Card>
          <CardHeader>
            <CardTitle as="h2">Your problem</CardTitle>
            <CardDescription>
              Type as you would on paper: <kbd className="font-mono">/</kbd> makes a fraction,{" "}
              <kbd className="font-mono">^</kbd> an exponent.
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            <MathField ref={fieldRef} value={latex} onChange={update} label="Math problem" />

            <div role="group" aria-label="Insert a symbol" className="flex flex-wrap gap-1.5">
              {SYMBOL_SHORTCUTS.map((symbol) => (
                <Button
                  key={symbol.name}
                  variant="outline"
                  size="sm"
                  className="min-w-10"
                  aria-label={`Insert ${symbol.name.toLowerCase()}`}
                  onClick={() => fieldRef.current?.insert(symbol.insert)}
                >
                  <Tex latex={symbol.display} />
                </Button>
              ))}
            </div>

            <PhotoInput
              onRecognized={(recognized, id) => {
                update(recognized);
                setImageId(id);
              }}
            />

            <div className="flex flex-wrap items-center gap-2 border-t pt-4">
              <Button variant="outline" disabled={isEmpty} onClick={save}>
                <Bookmark aria-hidden="true" />
                Save
              </Button>
              <Button variant="outline" disabled={isEmpty} onClick={() => void copy()}>
                <Copy aria-hidden="true" />
                Copy LaTeX
              </Button>
              <Button
                variant="ghost"
                disabled={isEmpty}
                onClick={() => {
                  update("");
                  setImageId(null);
                  // After this render the button is disabled and would drop focus on the
                  // floor; move it to the editor once that has happened.
                  requestAnimationFrame(() => fieldRef.current?.focus());
                }}
              >
                <X aria-hidden="true" />
                Clear
              </Button>
            </div>
            <p role="status" className="min-h-5 text-sm text-muted-foreground">
              {notice && (
                <span className="inline-flex items-center gap-1.5">
                  {notice !== "copy-failed" && <Check className="size-4" aria-hidden="true" />}
                  {NOTICE_TEXT[notice]}
                </span>
              )}
            </p>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle as="h2">Preview</CardTitle>
            <CardDescription>How your problem will be read.</CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="bg-grid flex min-h-28 items-center justify-center rounded-lg border bg-background px-4 py-6 text-2xl">
              {preview === null ? (
                <p className="text-base text-muted-foreground">Start typing to see your problem here.</p>
              ) : preview.ok ? (
                <div
                  className="tex-display max-w-full"
                  dangerouslySetInnerHTML={{ __html: preview.html }}
                />
              ) : (
                <p className="text-base text-danger-foreground">
                  This can&apos;t be displayed yet: {preview.message}
                </p>
              )}
            </div>
            {!isEmpty && (
              <div>
                <p className="mb-1 text-xs font-medium tracking-wide text-muted-foreground uppercase">
                  LaTeX
                </p>
                <pre className="overflow-x-auto rounded-lg bg-muted px-3 py-2 font-mono text-sm">
                  <code>{latex}</code>
                </pre>
              </div>
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle as="h2">Work it out</CardTitle>
            <CardDescription>
              Each result is computed by the math engine and then checked by a different method.
            </CardDescription>
          </CardHeader>
          <CardContent>
            <SolvePanel latex={latex} imageId={imageId} />
          </CardContent>
        </Card>
      </div>

      <aside className="space-y-6">
        <Card>
          <CardHeader>
            <CardTitle as="h2">Try an example</CardTitle>
          </CardHeader>
          <CardContent>
            <ul className="-mx-3 space-y-1">
              {EXAMPLE_PROBLEMS.map((example) => (
                <li key={example.latex}>
                  <button
                    type="button"
                    className="block w-full rounded-lg px-3 py-2 text-left hover:bg-muted"
                    onClick={() => {
                      update(example.latex);
                      setImageId(null);
                    }}
                  >
                    <span className="block text-xs text-muted-foreground">{example.topic}</span>
                    <Tex latex={example.latex} />
                  </button>
                </li>
              ))}
            </ul>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle as="h2">Recent</CardTitle>
            <CardDescription>Saved in this browser only.</CardDescription>
          </CardHeader>
          <CardContent>
            <RecentExpressions
              onSelect={update}
              emptyMessage="Expressions you save will be listed here."
            />
          </CardContent>
        </Card>
      </aside>
    </div>
  );
}

export function MathWorkspaceSkeleton() {
  return (
    <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_20rem]">
      <Skeleton aria-label="Loading workspace" className="h-96" />
      <Skeleton className="hidden h-96 lg:block" />
    </div>
  );
}
