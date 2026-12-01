import { randomBytes } from "node:crypto";

import { expect, type Locator, type Page } from "@playwright/test";

export interface Account {
  displayName: string;
  email: string;
  password: string;
}

/** A fresh account for one test run. Accounts cannot be deleted, so each is left behind. */
export function newAccount(): Account {
  const id = randomBytes(6).toString("hex");
  return {
    displayName: "E2E Test",
    email: `e2e-test-${id}@example.com`,
    password: randomBytes(12).toString("base64url"),
  };
}

/**
 * The form field with this label that is on screen. A page the browser has just left can
 * stay in the document, hidden, with fields of the same name.
 */
export function field(page: Page, label: string): Locator {
  return page.getByLabel(label, { exact: true }).filter({ visible: true });
}

/** The signed-in user's address, as shown in the account menu. */
export function signedInAs(page: Page, email: string): Locator {
  return page.getByRole("banner").getByText(email, { exact: true });
}

/** Creates the account through the registration form and waits for the dashboard. */
export async function register(page: Page, account: Account): Promise<void> {
  await page.goto("/register");
  await field(page, "Name").fill(account.displayName);
  await field(page, "E-mail").fill(account.email);
  await field(page, "Password").fill(account.password);
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page).toHaveURL(/\/dashboard$/);
}

/** The MathLive editor with the given accessible name. */
export function mathField(page: Page, label: string): Locator {
  return page.locator(`math-field[aria-label="${label}"]`);
}

/**
 * Types into a MathLive editor as a student would, key by key. The editor is focused from
 * the keyboard: MathLive drops keys pressed in the instant after a mouse click on it,
 * faster than a person types but not faster than a test does.
 */
export async function typeMath(field: Locator, keys: string): Promise<void> {
  await field.pressSequentially(keys);
}

/**
 * Puts LaTeX into a MathLive editor directly, for values whose keystrokes are not known in
 * advance (a fraction, say). The editor reports it to the page the way typing would.
 */
export async function setMath(field: Locator, latex: string): Promise<void> {
  await field.evaluate((element, value) => {
    (element as HTMLElement & { setValue(value: string): void }).setValue(value);
    element.dispatchEvent(new Event("input", { bubbles: true }));
  }, latex);
}

/**
 * Calls the application's own API from inside the page, with the signed-in session, and
 * returns the `data` of the answer.
 */
export async function apiFromPage<T>(page: Page, path: string, body?: unknown): Promise<T> {
  return page.evaluate(
    async ({ path, body }) => {
      const response = await fetch(`/api/backend${path}`, {
        method: body === undefined ? "GET" : "POST",
        headers: body === undefined ? undefined : { "Content-Type": "application/json" },
        body: body === undefined ? undefined : JSON.stringify(body),
      });
      if (!response.ok) throw new Error(`${path} answered HTTP ${response.status}`);
      return (await response.json()).data;
    },
    { path, body },
  );
}
