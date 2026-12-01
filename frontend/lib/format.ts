const dateTime = new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" });

/**
 * A timestamp from the API in the reader's own locale and time zone. Use only in
 * components that render after data has loaded in the browser: on the server it would be
 * formatted for the server's locale.
 */
export function formatDateTime(iso: string): string {
  const date = new Date(iso);
  return Number.isNaN(date.getTime()) ? "" : dateTime.format(date);
}
