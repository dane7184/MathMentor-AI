import { defineConfig, devices } from "@playwright/test";

/**
 * Browser tests of the whole application. They do not start anything themselves: run the
 * stack first (`docker compose up` in the repository root), then `npm run test:e2e`.
 * Point them at another deployment with E2E_BASE_URL.
 */
const baseURL = process.env.E2E_BASE_URL ?? "http://localhost:3000";
const isCI = Boolean(process.env.CI);

/** Where the setup project keeps the signed-in session that the other tests start from. */
export const SESSION_FILE = "e2e/.auth/user.json";

export default defineConfig({
  testDir: "e2e",
  // Every test shares one stack and its rate limits, so run them one after another.
  workers: 1,
  forbidOnly: isCI,
  retries: isCI ? 1 : 0,
  reporter: isCI ? [["list"], ["html", { open: "never" }]] : "list",
  use: {
    baseURL,
    trace: "retain-on-failure",
    screenshot: "only-on-failure",
  },
  projects: [
    { name: "setup", testMatch: /.*\.setup\.ts/ },
    {
      name: "chromium",
      use: { ...devices["Desktop Chrome"], storageState: SESSION_FILE },
      dependencies: ["setup"],
    },
  ],
});
