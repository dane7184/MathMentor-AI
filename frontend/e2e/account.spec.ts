import { expect, test } from "@playwright/test";

import { field, newAccount, register } from "./helpers";

// Deleting needs an account of its own, not the one the other tests share.
test.use({ storageState: { cookies: [], origins: [] } });

test("delete an account, after which it cannot be signed in to", async ({ page }) => {
  const account = newAccount();
  await register(page, account);

  await page.getByRole("link", { name: /^Account:/ }).click();
  await expect(page.getByRole("heading", { name: "Delete account" })).toBeVisible();
  // The page asks "are you sure?" in a browser dialog.
  page.on("dialog", (dialog) => dialog.accept());

  await field(page, "Your password").fill("not the password");
  await page.getByRole("button", { name: "Delete my account" }).click();
  await expect(page.getByText("That is not your password.")).toBeVisible();

  await field(page, "Your password").fill(account.password);
  await page.getByRole("button", { name: "Delete my account" }).click();
  await expect(page).toHaveURL(/\/$/);

  await page.goto("/login");
  await field(page, "E-mail").fill(account.email);
  await field(page, "Password").fill(account.password);
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page.getByRole("alert")).toBeVisible();
  await expect(page).toHaveURL(/\/login$/);
});
