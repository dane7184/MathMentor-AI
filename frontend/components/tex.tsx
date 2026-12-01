import "katex/dist/katex.min.css";

import { renderTex } from "@/lib/tex";
import { cn } from "@/lib/utils";

interface TexProps {
  latex: string;
  /** Centered block formula instead of inline. */
  display?: boolean;
  className?: string;
}

/**
 * Typeset mathematics. Works in Server and Client Components. If the LaTeX is invalid
 * the source is shown as code rather than throwing.
 */
export function Tex({ latex, display = false, className }: TexProps) {
  const result = renderTex(latex, { display });

  if (!result.ok) {
    return <code className={cn("font-mono text-sm", className)}>{latex}</code>;
  }

  const Component = display ? "div" : "span";
  return (
    <Component
      className={cn(display && "tex-display", className)}
      dangerouslySetInnerHTML={{ __html: result.html }}
    />
  );
}
