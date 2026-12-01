import type { Formula, FormulaTopic } from "./data";

/**
 * Formulas in a topic (or all topics) that match a search. Every word of the search must
 * begin a word of the formula's name, note or keywords, so "sin" finds sine but not
 * cosine. Case and extra spaces do not matter.
 */
export function filterFormulas(
  formulas: readonly Formula[],
  topic: FormulaTopic | "all",
  query: string,
): Formula[] {
  const searched = words(query);

  return formulas.filter((formula) => {
    if (topic !== "all" && formula.topic !== topic) return false;
    if (searched.length === 0) return true;
    const available = words([formula.name, formula.note ?? "", ...formula.keywords].join(" "));
    return searched.every((word) => available.some((candidate) => candidate.startsWith(word)));
  });
}

function words(text: string): string[] {
  return text.toLowerCase().split(/[^\p{L}\p{N}]+/u).filter(Boolean);
}
