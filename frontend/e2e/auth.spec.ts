import { expect, test } from "@playwright/test";

import { field, newAccount, register, signedInAs } from "./helpers";

// These tests are about signing in, so they start without a session.
test.use({ storageState: { cookies: [], origins: [] } });

test("a visitor is asked to sign in and returned to the page they wanted", async ({ page }) => {
  await page.goto("/history");
  await expect(page.getByRole("heading", { name: "Sign in to continue" })).toBeVisible();

  await page.getByRole("main").getByRole("link", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/login\?next=%2Fhistory$/);
});

test("signing in with an unknown account is refused", async ({ page }) => {
  const account = newAccount();
  await page.goto("/login");
  await field(page, "E-mail").fill(account.email);
  await field(page, "Password").fill(account.password);
  await page.getByRole("button", { name: "Sign in" }).click();

  await expect(page.getByRole("alert")).toBeVisible();
  await expect(page).toHaveURL(/\/login$/);
});

test("register, sign out and sign in again", async ({ page }) => {
  const account = newAccount();
  await register(page, account);
  await expect(signedInAs(page, account.email)).toBeVisible();

  await page.getByRole("button", { name: "Sign out" }).click();
  await expect(page).toHaveURL(/\/$/);

  // Signed out for real: the history is behind the sign-in prompt again.
  await page.goto("/history");
  await expect(page.getByRole("heading", { name: "Sign in to continue" })).toBeVisible();

  await page.getByRole("main").getByRole("link", { name: "Sign in" }).click();
  await field(page, "E-mail").fill(account.email);
  await field(page, "Password").fill(account.password);
  await page.getByRole("button", { name: "Sign in" }).click();

  await expect(page).toHaveURL(/\/history$/);
  await expect(signedInAs(page, account.email)).toBeVisible();
});
