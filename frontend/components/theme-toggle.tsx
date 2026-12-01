"use client";

import { Moon, Sun } from "lucide-react";

import { Button } from "@/components/ui/button";
import { getTheme, setTheme } from "@/lib/theme";

/**
 * Switches between light and dark. Both icons are rendered and CSS shows the right one,
 * so the button is correct before hydration without reading the theme during render.
 */
export function ThemeToggle() {
  return (
    <Button
      variant="ghost"
      size="icon"
      aria-label="Switch between light and dark theme"
      onClick={() => setTheme(getTheme() === "dark" ? "light" : "dark")}
    >
      <Moon className="dark:hidden" aria-hidden="true" />
      <Sun className="hidden dark:block" aria-hidden="true" />
    </Button>
  );
}
