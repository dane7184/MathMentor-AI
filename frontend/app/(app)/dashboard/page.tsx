import { ArrowRight } from "lucide-react";
import type { Metadata } from "next";
import Link from "next/link";
import { Suspense } from "react";

import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import {
  SystemStatusPanel,
  SystemStatusSkeleton,
} from "@/features/system-status/components/system-status-panel";
import { Skeleton } from "@/components/ui/skeleton";
import { DashboardOverview } from "@/features/dashboard/components/dashboard-overview";

export const metadata: Metadata = {
  title: "Dashboard",
  description: "Your recent work and the state of the MathMentor services.",
};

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
                Open the workspace to enter an equation, expression or integral and solve it step
                by step.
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

      {/* Who is signed in is only known at request time. */}
      <Suspense fallback={<Skeleton aria-label="Loading" className="h-48" />}>
        <DashboardOverview />
      </Suspense>
    </div>
  );
}
