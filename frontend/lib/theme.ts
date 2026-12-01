export type Theme = "light" | "dark";

export const THEME_STORAGE_KEY = "mathmentor.theme";
export const THEME_CHANGE_EVENT = "mathmentor:themechange";

/**
 * Runs before first paint (see app/layout.tsx) so the page never flashes the wrong
 * theme. Uses the saved choice, otherwise the OS preference. The `theme` attribute on
 * <body> is what MathLive reads for its own dark styles.
 */
export const themeInitScript = `(function(){try{var s=localStorage.getItem(${JSON.stringify(
  THEME_STORAGE_KEY,
)});var t=s==="light"||s==="dark"?s:(matchMedia("(prefers-color-scheme: dark)").matches?"dark":"light");document.documentElement.dataset.theme=t;document.body.setAttribute("theme",t)}catch(e){}})()`;

export function getTheme(): Theme {
  return document.documentElement.dataset.theme === "dark" ? "dark" : "light";
}

/** Applies a theme and remembers it for the next visit. */
export function setTheme(theme: Theme): void {
  document.documentElement.dataset.theme = theme;
  document.body.setAttribute("theme", theme);
  try {
    window.localStorage.setItem(THEME_STORAGE_KEY, theme);
  } catch {
    // Storage disabled: the choice still applies until the page is reloaded.
  }
  window.dispatchEvent(new Event(THEME_CHANGE_EVENT));
}

export function subscribeToTheme(listener: () => void): () => void {
  window.addEventListener(THEME_CHANGE_EVENT, listener);
  return () => window.removeEventListener(THEME_CHANGE_EVENT, listener);
}
