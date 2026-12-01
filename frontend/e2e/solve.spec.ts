import { expect, test } from "@playwright/test";

import { mathField, typeMath } from "./helpers";

test("type a problem, solve it step by step, and find it in the history", async ({ page }) => {
  await page.goto("/workspace");
  await typeMath(mathField(page, "Math problem"), "2x+5=15");
  // The LaTeX the editor produced, as shown under the preview.
  await expect(page.locator("pre code")).toHaveText("2x+5=15");

  await page.getByRole("button", { name: "Solve", exact: true }).click();

  const solution = page.getByRole("article");
  await expect(solution.getByRole("heading", { name: "Solve" })).toBeVisible();
  await expect(solution.getByText("Verified", { exact: true })).toBeVisible();
  await expect(solution.getByRole("listitem")).not.toHaveCount(0);
  await expect(solution).toContainText("x = 5");

  await page.getByRole("link", { name: "History" }).click();
  await page.getByRole("link", { name: "Open problem 2x+5=15" }).first().click();

  await expect(page.getByRole("heading", { name: "What the engine found" })).toBeVisible();
  const stored = page.getByRole("article");
  await expect(stored.getByText("Verified", { exact: true })).toBeVisible();
  await expect(stored).toContainText("x = 5");
});

test("an unfinished problem is refused with a reason", async ({ page }) => {
  await page.goto(`/workspace?expr=${encodeURIComponent("x+")}`);
  await page.getByRole("button", { name: "Solve", exact: true }).click();

  await expect(page.getByRole("alert")).toBeVisible();
  await expect(page.getByRole("article")).toHaveCount(0);
});

test("graph a function", async ({ page }) => {
  await page.goto(`/workspace?expr=${encodeURIComponent("x^2")}`);
  await page.getByRole("button", { name: "Graph" }).click();

  await expect(page.getByRole("img", { name: /^Graph of the function for x/ })).toBeVisible();
});

test("start a tutor conversation about a problem", async ({ page }) => {
  await page.goto(`/workspace?expr=${encodeURIComponent("x^2-5x+6=0")}`);
  await page.getByRole("button", { name: "Ask the tutor" }).click();

  // No message is sent: with a language model configured each one is a paid request.
  await expect(page).toHaveURL(/\/tutor\/[\w-]+$/);
  await expect(page.getByRole("link", { name: "one of your problems" })).toBeVisible();
  await expect(page.getByLabel("Message to the tutor")).toBeEditable();
});
