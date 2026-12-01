// @vitest-environment node
import { beforeEach, describe, expect, it, vi } from "vitest";

// The module is marked server-only, which refuses to load outside a server build.
vi.mock("server-only", () => ({}));

const cookieJar = new Map<string, string>();
const requestHeaders = new Map<string, string>();
const setCookieCalls: { name: string; value: string; options: Record<string, unknown> }[] = [];

vi.mock("next/headers", () => ({
  cookies: async () => ({
    get: (name: string) => (cookieJar.has(name) ? { name, value: cookieJar.get(name)! } : undefined),
    set: (name: string, value: string, options: Record<string, unknown>) => {
      cookieJar.set(name, value);
      setCookieCalls.push({ name, value, options });
    },
    delete: (name: string) => {
      cookieJar.delete(name);
    },
  }),
  headers: async () => ({ get: (name: string) => requestHeaders.get(name.toLowerCase()) ?? null }),
}));

import { callBackend, refreshTokens, resetRefreshes, storeTokens } from "./session";

interface Call {
  url: string;
  authorization: string | null;
  forwardedFor: string | null;
  body: string | null;
}

let calls: Call[] = [];
/** What the fake backend answers, per path. */
let respond: (call: Call) => Response;

function json(status: number, data: unknown): Response {
  return new Response(JSON.stringify(data), { status, headers: { "Content-Type": "application/json" } });
}

const newTokens = (suffix: string) => ({
  data: { accessToken: `access-${suffix}`, refreshToken: `refresh-${suffix}`, expiresIn: 900 },
});

beforeEach(() => {
  cookieJar.clear();
  requestHeaders.clear();
  setCookieCalls.length = 0;
  calls = [];
  resetRefreshes();
  vi.stubGlobal(
    "fetch",
    vi.fn(async (url: string, init: RequestInit) => {
      const headers = new Headers(init.headers);
      const call: Call = {
        url: String(url),
        authorization: headers.get("authorization"),
        forwardedFor: headers.get("x-forwarded-for"),
        body: typeof init.body === "string" ? init.body : null,
      };
      calls.push(call);
      return respond(call);
    }),
  );
});

const refreshCalls = () => calls.filter((call) => call.url.endsWith("/auth/refresh"));

describe("storeTokens", () => {
  it("keeps both tokens in httpOnly cookies that JavaScript cannot read", async () => {
    await storeTokens({ accessToken: "a", refreshToken: "r", expiresIn: 900 });

    expect(setCookieCalls.map((call) => call.name)).toEqual(["mm_access", "mm_refresh"]);
    for (const call of setCookieCalls) {
      expect(call.options).toMatchObject({ httpOnly: true, sameSite: "lax", path: "/", secure: false });
    }
    // The access cookie goes a little before the token does, so it is never sent expired.
    expect(setCookieCalls[0].options.maxAge).toBe(870);
    expect(setCookieCalls[1].options.maxAge).toBe(30 * 24 * 60 * 60);
  });

  it("marks the cookies secure when the site is served over HTTPS", async () => {
    requestHeaders.set("x-forwarded-proto", "https");

    await storeTokens({ accessToken: "a", refreshToken: "r", expiresIn: 900 });

    expect(setCookieCalls.every((call) => call.options.secure === true)).toBe(true);
  });
});

describe("callBackend", () => {
  it("attaches the access token and the client's address", async () => {
    cookieJar.set("mm_access", "access-1");
    cookieJar.set("mm_refresh", "refresh-1");
    requestHeaders.set("x-forwarded-for", "203.0.113.7");
    respond = () => json(200, { success: true });

    const response = await callBackend({ method: "GET", path: "/problems?page=0" });

    expect(response.status).toBe(200);
    expect(calls).toHaveLength(1);
    expect(calls[0].url).toBe("http://localhost:8080/api/v1/problems?page=0");
    expect(calls[0].authorization).toBe("Bearer access-1");
    expect(calls[0].forwardedFor).toBe("203.0.113.7");
  });

  it("sends no credentials when nobody is signed in", async () => {
    respond = () => json(401, { success: false });

    const response = await callBackend({ method: "GET", path: "/users/me" });

    expect(response.status).toBe(401);
    expect(calls).toHaveLength(1);
    expect(calls[0].authorization).toBeNull();
  });

  it("gets a new access token first when the old one has expired", async () => {
    cookieJar.set("mm_refresh", "refresh-1");
    respond = (call) => (call.url.endsWith("/auth/refresh") ? json(200, newTokens("2")) : json(200, { success: true }));

    const response = await callBackend({ method: "GET", path: "/problems" });

    expect(response.status).toBe(200);
    expect(refreshCalls()).toHaveLength(1);
    expect(refreshCalls()[0].body).toBe(JSON.stringify({ refreshToken: "refresh-1" }));
    expect(calls.at(-1)!.authorization).toBe("Bearer access-2");
    expect(cookieJar.get("mm_access")).toBe("access-2");
    expect(cookieJar.get("mm_refresh")).toBe("refresh-2");
  });

  it("refreshes and retries once when the backend rejects the access token", async () => {
    cookieJar.set("mm_access", "access-stale");
    cookieJar.set("mm_refresh", "refresh-1");
    respond = (call) => {
      if (call.url.endsWith("/auth/refresh")) return json(200, newTokens("2"));
      return call.authorization === "Bearer access-2" ? json(201, { success: true }) : json(401, { success: false });
    };

    const response = await callBackend({
      method: "POST",
      path: "/problems",
      body: '{"inputLatex":"x=1"}',
      contentType: "application/json",
    });

    expect(response.status).toBe(201);
    expect(calls.map((call) => call.authorization)).toEqual(["Bearer access-stale", null, "Bearer access-2"]);
    // The retried request carries the same body.
    expect(calls.at(-1)!.body).toBe('{"inputLatex":"x=1"}');
  });

  it("signs the browser out when the session cannot be continued", async () => {
    cookieJar.set("mm_refresh", "refresh-revoked");
    respond = () => json(401, { success: false });

    const response = await callBackend({ method: "GET", path: "/problems" });

    expect(response.status).toBe(401);
    expect(cookieJar.size).toBe(0);
  });
});

describe("refreshTokens", () => {
  it("exchanges a refresh token once however many requests ask at the same moment", async () => {
    respond = () => json(200, newTokens("2"));

    const results = await Promise.all([
      refreshTokens("refresh-1"),
      refreshTokens("refresh-1"),
      refreshTokens("refresh-1"),
    ]);

    // A second exchange of the same token would make the backend end every session.
    expect(refreshCalls()).toHaveLength(1);
    expect(results.every((tokens) => tokens?.accessToken === "access-2")).toBe(true);
  });

  it("gives a request that arrives just afterwards the same new tokens", async () => {
    respond = () => json(200, newTokens("2"));

    await refreshTokens("refresh-1");
    const late = await refreshTokens("refresh-1");

    expect(refreshCalls()).toHaveLength(1);
    expect(late?.refreshToken).toBe("refresh-2");
  });

  it("exchanges different refresh tokens separately", async () => {
    respond = (call) => json(200, newTokens(call.body!.includes("refresh-a") ? "a2" : "b2"));

    const [a, b] = await Promise.all([refreshTokens("refresh-a"), refreshTokens("refresh-b")]);

    expect(refreshCalls()).toHaveLength(2);
    expect([a?.accessToken, b?.accessToken]).toEqual(["access-a2", "access-b2"]);
  });

  it("reports an ended session as null and remembers that", async () => {
    respond = () => json(401, { success: false });

    expect(await refreshTokens("refresh-1")).toBeNull();
    expect(await refreshTokens("refresh-1")).toBeNull();
    expect(refreshCalls()).toHaveLength(1);
  });

  it("does not remember a failure to reach the backend, so the next request tries again", async () => {
    respond = () => json(503, {});
    await expect(refreshTokens("refresh-1")).rejects.toThrow();

    respond = () => json(200, newTokens("2"));
    expect((await refreshTokens("refresh-1"))?.accessToken).toBe("access-2");
    expect(refreshCalls()).toHaveLength(2);
  });
});
