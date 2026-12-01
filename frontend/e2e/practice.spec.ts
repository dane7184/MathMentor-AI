import { expect, test } from "@playwright/test";

import { apiFromPage, mathField, setMath, typeMath } from "./helpers";

interface PracticeSet {
  questions: { questionLatex: string }[];
}

test("start a practice set, get a question wrong, then right", async ({ page }) => {
  await page.goto("/practice");
  await page.getByLabel("Questions").selectOption("3");
  await page.getByRole("button", { name: "Start" }).click();

  await expect(page).toHaveURL(/\/practice\/[\w-]+$/);
  await expect(page.getByRole("heading", { name: "Linear equations" })).toBeVisible();
  // The page just left can stay in the document, hidden; look only at what is shown.
  const shown = (text: string) => page.getByText(text, { exact: true }).filter({ visible: true });
  await expect(shown("0 of 3 solved")).toBeVisible();

  const question = page.getByRole("article").first();
  const answer = mathField(page, "Answer to question 1");

  await typeMath(answer, "x=123456");
  await question.getByRole("button", { name: "Check answer" }).click();
  await expect(question.getByText(/Not quite\. 9 attempts left\./)).toBeVisible();

  // Work out the right answer with the math engine, as the smoke test does.
  const setId = page.url().split("/").pop();
  const set = await apiFromPage<PracticeSet>(page, `/practice/sets/${setId}`);
  const problem = await apiFromPage<{ id: string }>(page, "/problems", {
    inputLatex: set.questions[0].questionLatex,
  });
  const solved = await apiFromPage<{ resultLatex: string }>(page, `/problems/${problem.id}/solutions`, {
    operation: "SOLVE",
  });

  await setMath(answer, solved.resultLatex);
  await question.getByRole("button", { name: "Check answer" }).click();

  await expect(question.getByText("Solved", { exact: true })).toBeVisible();
  await expect(shown("1 of 3 solved")).toBeVisible();

  await page.getByRole("link", { name: "Practice" }).first().click();
  await expect(page.getByRole("row", { name: /^Linear equations/ })).toBeVisible();
});
