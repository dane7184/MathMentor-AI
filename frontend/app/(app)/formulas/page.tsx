import type { Metadata } from "next";

import { FormulaReference } from "@/features/formulas/components/formula-reference";

export const metadata: Metadata = {
  title: "Formulas",
  description: "A searchable reference of standard formulas in algebra, trigonometry and calculus.",
};

export default function FormulasPage() {
  return (
    <div className="space-y-8">
      <header className="space-y-2">
        <h1 className="font-display text-3xl font-semibold tracking-tight">Formulas</h1>
        <p className="text-muted-foreground">
          The standard formulas for the topics MathMentor covers. Search by name or by what you want
          to do.
        </p>
      </header>
      <FormulaReference />
    </div>
  );
}
