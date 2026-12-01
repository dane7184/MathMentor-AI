import { expect, test, type APIRequestContext } from "@playwright/test";

import { field, newAccount, register, signedInAs } from "./helpers";

/**
 * The development mail catcher from docker-compose.yml, which holds what the backend
 * sent. Against a stack without it (no mail, or a real mail server) these tests are skipped.
 */
const MAILPIT_URL = process.env.E2E_MAILPIT_URL ?? "http://localhost:8025";

// These tests are about getting into an account, so they start without a session.
test.use({ storageState: { cookies: [], origins: [] } });

test.beforeEach(async ({ request }) => {
  const reachable = await request
    .get(`${MAILPIT_URL}/api/v1/info`, { timeout: 3000 })
    .then((response) => response.ok())
    .catch(() => false);
  test.skip(!reachable, `No mail catcher at ${MAILPIT_URL}`);
});

/** Waits for the message to this address with this word in its subject; returns the link in it. */
async function linkFromMail(request: APIRequestContext, to: string, subjectWord: string): Promise<string> {
  let text = "";
  await expect
    .poll(
      async () => {
        const query = encodeURIComponent(`to:${to} subject:${subjectWord}`);
        const found = await (await request.get(`${MAILPIT_URL}/api/v1/search?query=${query}`)).json();
        if (!found.messages?.length) return false;
        const message = await (await request.get(`${MAILPIT_URL}/api/v1/message/${found.messages[0].ID}`)).json();
        text = message.Text;
        return true;
      },
      { message: `a "${subjectWord}" message to ${to}`, timeout: 15_000 },
    )
    .toBe(true);

  const link = text.match(/https?:\/\/\S+/)?.[0];
  expect(link, `a link in the message:\n${text}`).toBeTruthy();
  // Follow the link on the site under test, wherever the message says the site is.
  const url = new URL(link!);
  return url.pathname + url.search;
}

test("confirm the address of a new account from the e-mailed link", async ({ page, request }) => {
  const account = newAccount();
  await register(page, account);
  await expect(page.getByText("Confirm your e-mail address:")).toBeVisible();

  await page.goto(await linkFromMail(request, account.email, "Confirm"));
  await page.getByRole("button", { name: "Confirm my address" }).click();
  await expect(page.getByText("Your e-mail address is confirmed.")).toBeVisible();

  await page.getByRole("link", { name: "Continue" }).click();
  await expect(page).toHaveURL(/\/dashboard$/);
  await expect(signedInAs(page, account.email)).toBeVisible();
  await expect(page.getByText("Confirm your e-mail address:")).toHaveCount(0);
});

test("reset a forgotten password from the e-mailed link", async ({ page, request }) => {
  const account = newAccount();
  const newPassword = `${account.password}-new`;
  await register(page, account);
  await page.getByRole("button", { name: "Sign out" }).click();
  await expect(page).toHaveURL(/\/$/);

  await page.goto("/login");
  await page.getByRole("link", { name: "Forgot your password?" }).click();
  // Wait for the new page: the sign-in form it replaces has an e-mail field too.
  await expect(page.getByRole("heading", { name: "Forgot your password?" })).toBeVisible();
  await field(page, "E-mail").fill(account.email);
  await page.getByRole("button", { name: "Send reset link" }).click();
  await expect(page.getByText(/a link to choose a new password is on its way/)).toBeVisible();

  await page.goto(await linkFromMail(request, account.email, "Reset"));
  await field(page, "New password").fill(newPassword);
  await page.getByRole("button", { name: "Set new password" }).click();
  await expect(page.getByText("Your password has been changed.")).toBeVisible();

  await page.getByRole("link", { name: "Sign in" }).click();
  await expect(page.getByRole("heading", { name: "Sign in" })).toBeVisible();
  await field(page, "E-mail").fill(account.email);
  await field(page, "Password").fill(account.password);
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page.getByRole("alert")).toBeVisible();

  await field(page, "Password").fill(newPassword);
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard$/);
  // Following the reset link proved the address too.
  await expect(signedInAs(page, account.email)).toBeVisible();
  await expect(page.getByText("Confirm your e-mail address:")).toHaveCount(0);
});
