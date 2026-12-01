"use client";

import {
  BookOpen,
  Dumbbell,
  History,
  LayoutDashboard,
  MessagesSquare,
  PenLine,
  type LucideIcon,
} from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";

import { cn } from "@/lib/utils";

const NAV_ITEMS: { href: string; label: string; icon: LucideIcon }[] = [
  { href: "/dashboard", label: "Dashboard", icon: LayoutDashboard },
  { href: "/workspace", label: "Workspace", icon: PenLine },
  { href: "/history", label: "History", icon: History },
  { href: "/practice", label: "Practice", icon: Dumbbell },
  { href: "/tutor", label: "Tutor", icon: MessagesSquare },
  { href: "/formulas", label: "Formulas", icon: BookOpen },
];

/** Section links of the app. A row on small screens, a column in the desktop sidebar. */
export function AppNav() {
  const pathname = usePathname();

  return (
    <nav aria-label="App" className="flex gap-1 overflow-x-auto lg:flex-col lg:overflow-visible">
      {NAV_ITEMS.map(({ href, label, icon: Icon }) => {
        const active = pathname === href || pathname.startsWith(`${href}/`);
        return (
          <Link
            key={href}
            href={href}
            aria-current={active ? "page" : undefined}
            className={cn(
              "flex shrink-0 items-center gap-2.5 rounded-lg px-3 py-2 text-sm font-medium transition-colors",
              active
                ? "bg-secondary text-secondary-foreground"
                : "text-muted-foreground hover:bg-muted hover:text-foreground",
            )}
          >
            <Icon className="size-4" aria-hidden="true" />
            {label}
          </Link>
        );
      })}
    </nav>
  );
}
