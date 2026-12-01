export type MathTextSegment =
  | { type: "text"; value: string }
  | { type: "math"; value: string; display: boolean };

// \( inline \)  and  \[ display \]. Non-greedy, and the body may span lines.
const DELIMITED = /\\\(([\s\S]+?)\\\)|\\\[([\s\S]+?)\\\]/g;

/**
 * Splits prose that contains LaTeX between \( \) or \[ \] into text and math segments,
 * in order. This is how the tutor writes mathematics. Unclosed delimiters are left as
 * text, so a half-finished formula is shown rather than swallowed.
 */
export function parseMathText(text: string): MathTextSegment[] {
  const segments: MathTextSegment[] = [];
  let position = 0;

  for (const match of text.matchAll(DELIMITED)) {
    if (match.index > position) {
      segments.push({ type: "text", value: text.slice(position, match.index) });
    }
    const inline = match[1];
    segments.push({ type: "math", value: (inline ?? match[2]).trim(), display: inline === undefined });
    position = match.index + match[0].length;
  }
  if (position < text.length) {
    segments.push({ type: "text", value: text.slice(position) });
  }
  return segments;
}
