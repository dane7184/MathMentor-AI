import { expect, test } from "@playwright/test";

test("search the formula reference", async ({ page }) => {
  await page.goto("/formulas");
  await page.getByLabel("Search formulas").fill("chain rule");

  await expect(page.getByRole("heading", { name: "Chain rule" })).toBeVisible();

  await page.getByLabel("Search formulas").fill("no formula is called this");
  await expect(page.getByText("0 formulas")).toBeVisible();
});
