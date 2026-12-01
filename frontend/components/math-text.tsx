import { Tex } from "@/components/tex";
import { parseMathText } from "@/lib/math-text";
import { cn } from "@/lib/utils";

/**
 * Prose with LaTeX between \( \) or \[ \] typeset in place. Line breaks in the text are
 * kept. The text is rendered as text, never as HTML.
 */
export function MathText({ text, className }: { text: string; className?: string }) {
  return (
    <div className={cn("leading-relaxed whitespace-pre-wrap", className)}>
      {parseMathText(text).map((segment, index) =>
        segment.type === "text" ? (
          <span key={index}>{segment.value}</span>
        ) : (
          <Tex key={index} latex={segment.value} display={segment.display} />
        ),
      )}
    </div>
  );
}
