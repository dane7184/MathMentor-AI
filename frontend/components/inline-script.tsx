/**
 * A script that runs while the browser parses the HTML, before first paint. On the client
 * it is rendered as inert text/plain so React does not warn about script tags; the type
 * difference is expected, hence suppressHydrationWarning.
 */
export function InlineScript({ html }: { html: string }) {
  return (
    <script
      type={typeof window === "undefined" ? "text/javascript" : "text/plain"}
      suppressHydrationWarning
      dangerouslySetInnerHTML={{ __html: html }}
    />
  );
}
