"use client";

import Link from "next/link";

import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { SignInPrompt } from "@/features/auth/components/sign-in-gate";
import { VerifyEmailNotice } from "@/features/auth/components/verify-email-notice";
import { ProblemList } from "@/features/history/components/problem-list";
import { ProgressTable } from "@/features/practice/components/practice-home";
import { RecentExpressions } from "@/features/workspace/components/recent-expressions";
import { useSession } from "@/hooks/use-session";

/**
 * The part of the dashboard that depends on who is looking: a signed-in user's recent
 * problems and practice progress, or an invitation to sign in.
 */
export function DashboardOverview() {
  const session = useSession();

  if (session.status === "loading") return <Skeleton aria-label="Loading" className="h-48" />;

  if (session.status !== "signed-in") {
    return (
      <div className="space-y-6">
        <SignInPrompt reason="With an account you can solve problems step by step, practise, talk to the tutor, and keep your history." />
        <Card>
          <CardHeader>
            <CardTitle as="h2">Saved expressions</CardTitle>
            <CardDescription>Saved from the workspace, in this browser only.</CardDescription>
          </CardHeader>
          <CardContent>
            <RecentExpressions
              limit={5}
              emptyMessage="Nothing saved yet. Expressions you save in the workspace appear here."
            />
          </CardContent>
        </Card>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <VerifyEmailNotice />
      <div className="grid gap-6 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <div className="flex items-baseline justify-between gap-3">
              <CardTitle as="h2">Recent problems</CardTitle>
              <Link href="/history" className="text-sm font-medium text-primary underline-offset-4 hover:underline">
                All history
              </Link>
            </div>
          </CardHeader>
          <CardContent>
            <ProblemList preview={5} />
          </CardContent>
        </Card>
        <ProgressTable />
      </div>
    </div>
  );
}
