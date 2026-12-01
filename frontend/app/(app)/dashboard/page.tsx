import { ArrowRight, ChartLine, Dumbbell, History, type LucideIcon } from "lucide-react";
import type { Metadata } from "next";
import Link from "next/link";
import { Suspense } from "react";

import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import {
  SystemStatusPanel,
  SystemStatusSkeleton,
} from "@/features/system-status/components/system-status-panel";
import { RecentExpressions } from "@/features/workspace/components/recent-expressions";

export const metadata: Metadata = {
  title: "Dashboard",
  description: "Your recent work and the state of the MathMentor services.",
};

const UPCOMING: { icon: LucideIcon; title: string; body: string }[] = [
  {
    icon: History,
    title: "Solution history",
    body: "Every problem you solve, with its steps, kept in your account.",
  },
  {
    icon: Dumbbell,
    title: "Practice",
    body: "Problem sets matched to the topics you are working on.",
  },
  {
    icon: ChartLine,
    title: "Progress",
    body: "Which topics you have mastered and which need more work.",
  },
];

export default function DashboardPage() {
  return (
    <div className="space-y-8">
      <header className="space-y-2">
        <h1 className="font-display text-3xl font-semibold tracking-tight">Dashboard</h1>
        <p className="text-muted-foreground">Pick up where you left off.</p>
      </header>

      <div className="grid gap-6 lg:grid-cols-3">
        <Card className="bg-grid lg:col-span-2">
          <CardContent className="flex h-full flex-col items-start justify-between gap-6 p-6 sm:p-8">
            <div className="space-y-2">
              <h2 className="font-display text-2xl font-semibold">Write a problem</h2>
              <p className="max-w-md text-muted-foreground">
                Open the workspace to enter an equation, expression or integral with the math
                editor.
              </p>
            </div>
            <Button asChild size="lg">
              <Link href="/workspace">
                Open the workspace
                <ArrowRight aria-hidden="true" />
              </Link>
            </Button>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle as="h2">Service status</CardTitle>
            <CardDescription>Checked live, every 30 seconds.</CardDescription>
          </CardHeader>
          <CardContent>
            <Suspense fallback={<SystemStatusSkeleton />}>
              <SystemStatusPanel />
            </Suspense>
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader>
          <CardTitle as="h2">Recent expressions</CardTitle>
          <CardDescription>Saved from the workspace, in this browser only.</CardDescription>
        </CardHeader>
        <CardContent>
          <RecentExpressions
            limit={5}
            emptyMessage="Nothing saved yet. Expressions you save in the workspace appear here."
          />
        </CardContent>
      </Card>

      <section aria-labelledby="upcoming-heading" className="space-y-4">
        <h2 id="upcoming-heading" className="text-lg font-semibold">
          On the way
        </h2>
        <ul className="grid gap-4 md:grid-cols-3">
          {UPCOMING.map(({ icon: Icon, title, body }) => (
            <li key={title}>
              <Card className="h-full border-dashed shadow-none">
                <CardContent className="space-y-3">
                  <div className="flex items-center justify-between gap-3">
                    <Icon className="size-5 text-muted-foreground" aria-hidden="true" />
                    <Badge variant="outline">Not available yet</Badge>
                  </div>
                  <h3 className="font-semibold">{title}</h3>
                  <p className="text-sm text-muted-foreground">{body}</p>
                </CardContent>
              </Card>
            </li>
          ))}
        </ul>
      </section>
    </div>
  );
}
