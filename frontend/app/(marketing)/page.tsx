import {
  ArrowRight,
  BookOpen,
  Calculator,
  Camera,
  CircleCheck,
  Dumbbell,
  ListOrdered,
  MessagesSquare,
  PenLine,
  ShieldCheck,
  type LucideIcon,
} from "lucide-react";
import Link from "next/link";

import { Tex } from "@/components/tex";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";

/** The worked example in the hero. It is fixed content showing the format of a solution. */
const SAMPLE_STEPS = [
  { explanation: "Subtract 5 from both sides to isolate the term with x.", latex: "2x = 10" },
  { explanation: "Divide both sides by 2.", latex: "x = 5" },
];

const PRINCIPLES: { icon: LucideIcon; title: string; body: string }[] = [
  {
    icon: Calculator,
    title: "The engine computes",
    body: "Every result comes from a symbolic math engine built on SymPy. Answers are calculated, never guessed.",
  },
  {
    icon: MessagesSquare,
    title: "The tutor explains",
    body: "An AI tutor turns each computed step into plain language and gives a hint before it gives the answer.",
  },
  {
    icon: ShieldCheck,
    title: "Each step is checked",
    body: "An explanation is never treated as proof. A step is shown only after the engine has verified it.",
  },
];

const FEATURES: { icon: LucideIcon; title: string; body: string; available: boolean; note?: string }[] = [
  {
    icon: PenLine,
    title: "Math workspace",
    body: "Write problems the way you would on paper, with fractions, roots, integrals and a live preview.",
    available: true,
  },
  {
    icon: BookOpen,
    title: "Formula reference",
    body: "Look up the standard formulas of algebra, trigonometry and calculus by name or by task.",
    available: true,
  },
  {
    icon: ListOrdered,
    title: "Step-by-step solutions",
    body: "See every step from the problem to the answer, each one checked by the math engine.",
    available: true,
  },
  {
    icon: MessagesSquare,
    title: "Tutor chat",
    body: "Ask why a step works, or ask for a hint when you want to try the next step yourself.",
    available: false,
    note: "Needs a language model",
  },
  {
    icon: Camera,
    title: "Photo input",
    body: "Take a picture of a handwritten or printed problem instead of typing it.",
    available: false,
    note: "Needs a language model",
  },
  {
    icon: Dumbbell,
    title: "Practice",
    body: "Work through generated questions on six topics and see where you improve.",
    available: true,
  },
];

export default function LandingPage() {
  return (
    <>
      <section className="bg-grid border-b">
        <div className="mx-auto grid w-full max-w-6xl items-center gap-12 px-6 py-16 lg:grid-cols-2 lg:py-24">
          <div className="space-y-6">
            <Badge variant="warning">In development</Badge>
            <h1 className="font-display text-4xl leading-tight font-semibold tracking-tight text-balance sm:text-5xl">
              Learn the method, not just the answer.
            </h1>
            <p className="max-w-xl text-lg text-muted-foreground">
              MathMentor AI is a mathematics tutor that works through problems step by step. A
              symbolic math engine computes and checks every result, and the tutor explains why
              each step follows.
            </p>
            <div className="flex flex-wrap gap-3">
              <Button asChild size="lg">
                <Link href="/workspace">
                  Open the workspace
                  <ArrowRight aria-hidden="true" />
                </Link>
              </Button>
              <Button asChild size="lg" variant="outline">
                <Link href="/#how-it-works">How it works</Link>
              </Button>
            </div>
            <p className="text-sm text-muted-foreground">
              Solving, practice and graphs work today. The tutor and photo input need a language
              model to be switched on.
            </p>
          </div>

          <Card className="shadow-lg">
            <CardContent className="space-y-5 p-6 sm:p-8">
              <div className="flex items-center justify-between gap-3">
                <p className="text-sm font-medium text-muted-foreground">Solve for x</p>
                <Badge variant="outline">Example of the format</Badge>
              </div>
              <Tex latex="2x + 5 = 15" display className="text-2xl" />
              <ol className="space-y-4">
                {SAMPLE_STEPS.map((step, index) => (
                  <li key={step.latex} className="flex gap-4">
                    <span
                      aria-hidden="true"
                      className="flex size-7 shrink-0 items-center justify-center rounded-full bg-secondary text-sm font-semibold"
                    >
                      {index + 1}
                    </span>
                    <div className="min-w-0 flex-1 space-y-1">
                      <p className="text-sm text-muted-foreground">{step.explanation}</p>
                      <Tex latex={step.latex} display className="text-lg" />
                    </div>
                  </li>
                ))}
              </ol>
              <div className="flex items-start gap-3 rounded-lg bg-success p-4 text-success-foreground">
                <CircleCheck className="mt-0.5 size-5 shrink-0" aria-hidden="true" />
                <p className="text-sm">
                  <span className="font-medium">Checked:</span> substituting gives{" "}
                  <Tex latex="2(5) + 5 = 15" />.
                </p>
              </div>
            </CardContent>
          </Card>
        </div>
      </section>

      <section id="how-it-works" className="scroll-mt-16 border-b">
        <div className="mx-auto w-full max-w-6xl space-y-10 px-6 py-16">
          <div className="max-w-2xl space-y-3">
            <h2 className="font-display text-3xl font-semibold tracking-tight">
              Calculation and explanation are kept apart
            </h2>
            <p className="text-muted-foreground">
              Language models explain well but can get arithmetic wrong. MathMentor never lets
              one invent a result.
            </p>
          </div>
          <ol className="grid gap-6 md:grid-cols-3">
            {PRINCIPLES.map(({ icon: Icon, title, body }, index) => (
              <li key={title} className="space-y-3">
                <div className="flex items-center gap-3">
                  <span className="flex size-10 items-center justify-center rounded-lg bg-primary text-primary-foreground">
                    <Icon className="size-5" aria-hidden="true" />
                  </span>
                  <span className="font-mono text-sm text-muted-foreground">0{index + 1}</span>
                </div>
                <h3 className="text-lg font-semibold">{title}</h3>
                <p className="text-muted-foreground">{body}</p>
              </li>
            ))}
          </ol>
        </div>
      </section>

      <section id="features" className="scroll-mt-16">
        <div className="mx-auto w-full max-w-6xl space-y-10 px-6 py-16">
          <div className="max-w-2xl space-y-3">
            <h2 className="font-display text-3xl font-semibold tracking-tight">
              What you can do, and what is coming
            </h2>
            <p className="text-muted-foreground">
              Each feature is marked with where it stands.
            </p>
          </div>
          <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {FEATURES.map(({ icon: Icon, title, body, available, note }) => (
              <li key={title}>
                <Card className="h-full">
                  <CardContent className="space-y-3">
                    <div className="flex items-center justify-between gap-3">
                      <Icon className="size-5 text-primary" aria-hidden="true" />
                      <Badge variant={available ? "success" : "outline"}>
                        {available ? "Available now" : (note ?? "Planned")}
                      </Badge>
                    </div>
                    <h3 className="font-semibold">{title}</h3>
                    <p className="text-sm text-muted-foreground">{body}</p>
                  </CardContent>
                </Card>
              </li>
            ))}
          </ul>
          <div className="flex flex-col items-start gap-4 rounded-xl bg-primary p-8 text-primary-foreground sm:flex-row sm:items-center sm:justify-between">
            <div className="space-y-1">
              <h2 className="font-display text-2xl font-semibold">Start with the workspace</h2>
              <p className="opacity-90">Write a problem and solve it step by step.</p>
            </div>
            <Button asChild size="lg" variant="secondary">
              <Link href="/workspace">
                Open the workspace
                <ArrowRight aria-hidden="true" />
              </Link>
            </Button>
          </div>
        </div>
      </section>
    </>
  );
}
