import { test as setup } from "@playwright/test";

import { SESSION_FILE } from "../playwright.config";
import { newAccount, register } from "./helpers";

// Registers one account and keeps its session, so the other tests start signed in
// without each spending a registration from the sign-in rate limit.
setup("create an account to test with", async ({ page }) => {
  await register(page, newAccount());
  await page.context().storageState({ path: SESSION_FILE });
});
