"use client";

import "mathlive/fonts.css";

import type { MathfieldElement } from "mathlive";
import { useEffect, useImperativeHandle, useRef, useState, type Ref } from "react";

import { Skeleton } from "@/components/ui/skeleton";
import { useTheme } from "@/hooks/use-theme";

export interface MathFieldHandle {
  /** Inserts LaTeX at the cursor and moves focus to the editor. */
  insert: (latex: string) => void;
  focus: () => void;
}

interface MathFieldProps {
  /** LaTeX content of the editor. */
  value: string;
  onChange: (latex: string) => void;
  /** Accessible name of the editor. */
  label: string;
  ref?: Ref<MathFieldHandle>;
}

type LoadState = "loading" | "ready" | "failed";

/**
 * Visual math editor backed by MathLive. MathLive is a browser-only custom element, so it
 * is imported after mount and created imperatively. If it cannot load, a plain LaTeX text
 * box takes its place so the workspace still works.
 */
export function MathField({ value, onChange, label, ref }: MathFieldProps) {
  const hostRef = useRef<HTMLDivElement>(null);
  const fieldRef = useRef<MathfieldElement | null>(null);
  const fallbackRef = useRef<HTMLTextAreaElement>(null);
  const [loadState, setLoadState] = useState<LoadState>("loading");
  const theme = useTheme();

  // The mount effect runs once; these refs let it see the latest props.
  const latest = useRef({ value, onChange, label });
  useEffect(() => {
    latest.current = { value, onChange, label };
  });

  useEffect(() => {
    let cancelled = false;
    let field: MathfieldElement | null = null;
    const handleInput = () => {
      if (field) latest.current.onChange(field.getValue());
    };

    import("mathlive")
      .then(({ MathfieldElement }) => {
        if (cancelled || !hostRef.current) return;

        // Fonts are bundled through mathlive/fonts.css; keypress sounds are not wanted.
        MathfieldElement.fontsDirectory = null;
        MathfieldElement.soundsDirectory = null;

        field = new MathfieldElement();
        field.setAttribute("aria-label", latest.current.label);
        field.setValue(latest.current.value, { silenceNotifications: true });
        field.addEventListener("input", handleInput);
        hostRef.current.append(field);
        fieldRef.current = field;
        setLoadState("ready");
      })
      .catch(() => {
        if (!cancelled) setLoadState("failed");
      });

    return () => {
      cancelled = true;
      field?.removeEventListener("input", handleInput);
      field?.remove();
      fieldRef.current = null;
    };
  }, []);

  // Push external changes (an example was picked, the editor was cleared) into MathLive.
  useEffect(() => {
    const field = fieldRef.current;
    if (loadState === "ready" && field && field.getValue() !== value) {
      field.setValue(value, { silenceNotifications: true });
    }
  }, [value, loadState]);

  useEffect(() => {
    if (loadState === "ready") {
      fieldRef.current?.setAttribute("aria-label", label);
      fieldRef.current?.setAttribute("theme", theme);
    }
  }, [label, theme, loadState]);

  useImperativeHandle(
    ref,
    () => ({
      insert(latex) {
        const field = fieldRef.current;
        if (field) {
          field.insert(latex, { focus: true, selectionMode: "placeholder" });
          return;
        }
        // Fallback text box: append the LaTeX without MathLive's #-placeholders.
        const plain = latex.replace(/#[@?0-9]/g, "");
        latest.current.onChange(latest.current.value + plain);
        fallbackRef.current?.focus();
      },
      focus() {
        (fieldRef.current ?? fallbackRef.current)?.focus();
      },
    }),
    [],
  );

  return (
    <div>
      <div ref={hostRef} />
      {loadState === "loading" && <Skeleton aria-label="Loading math editor" className="h-18" />}
      {loadState === "failed" && (
        <div className="space-y-2">
          <textarea
            ref={fallbackRef}
            aria-label={label}
            value={value}
            onChange={(event) => onChange(event.target.value)}
            rows={2}
            spellCheck={false}
            className="w-full rounded-lg border border-input bg-card px-4 py-3 font-mono text-base"
          />
          <p className="text-sm text-muted-foreground">
            The visual editor could not be loaded, so you can type LaTeX here instead.
          </p>
        </div>
      )}
    </div>
  );
}
