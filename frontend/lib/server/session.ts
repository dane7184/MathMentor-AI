import "server-only";

import { cookies, headers } from "next/headers";

import { getBackendUrl } from "@/lib/env";

/**
 * The signed-in session, as the Next.js server sees it.
 *
 * The backend issues an access token and a refresh token. Both are kept in httpOnly
 * cookies set by this server, so browser JavaScript can never read them; the browser
 * talks only to this server, which attaches the access token when it calls the backend.
 */

const ACCESS_COOKIE = "mm_access";
const REFRESH_COOKIE = "mm_refresh";
const REFRESH_MAX_AGE_SECONDS = 30 * 24 * 60 * 60;
/** The access cookie is dropped this long before its token expires, so it is never sent stale. */
const ACCESS_EXPIRY_MARGIN_SECONDS = 30;

export interface Tokens {
  accessToken: string;
  refreshToken: string;
  /** Lifetime of the access token, in seconds. */
  expiresIn: number;
}

async function cookieOptions(maxAge: number) {
  // Behind the production proxy the request arrives over HTTP with this header set.
  const secure = (await headers()).get("x-forwarded-proto") === "https";
  return { httpOnly: true, sameSite: "lax" as const, secure, path: "/", maxAge };
}

export async function storeTokens(tokens: Tokens): Promise<void> {
  const store = await cookies();
  store.set(
    ACCESS_COOKIE,
    tokens.accessToken,
    await cookieOptions(Math.max(tokens.expiresIn - ACCESS_EXPIRY_MARGIN_SECONDS, 1)),
  );
  store.set(REFRESH_COOKIE, tokens.refreshToken, await cookieOptions(REFRESH_MAX_AGE_SECONDS));
}

export async function clearTokens(): Promise<void> {
  const store = await cookies();
  store.delete(ACCESS_COOKIE);
  store.delete(REFRESH_COOKIE);
}

export async function readRefreshToken(): Promise<string | undefined> {
  return (await cookies()).get(REFRESH_COOKIE)?.value;
}

async function readAccessToken(): Promise<string | undefined> {
  return (await cookies()).get(ACCESS_COOKIE)?.value;
}

/** The headers that tell the backend who the real client is, for its rate limiting. */
export async function forwardedHeaders(): Promise<Record<string, string>> {
  const incoming = await headers();
  const forwardedFor = incoming.get("x-forwarded-for");
  return forwardedFor ? { "X-Forwarded-For": forwardedFor } : {};
}

// ---------------------------------------------------------------- refreshing

interface RefreshEntry {
  result: Promise<Tokens | null>;
  startedAt: number;
}

/**
 * A refresh token works once, and the backend treats a second use as theft and ends every
 * session of that user. A page can fire several requests at the moment the access token
 * expires, all carrying the same refresh cookie, so refreshes are shared: requests that
 * arrive with the same refresh token within this window get the result of one exchange.
 *
 * This lives in the memory of one Next.js process. Several frontend instances would need
 * a shared store, or sticky sessions.
 */
const REFRESH_REUSE_WINDOW_MS = 30_000;
const refreshes = new Map<string, RefreshEntry>();

async function exchange(refreshToken: string): Promise<Tokens | null> {
  const response = await fetch(`${getBackendUrl()}/api/v1/auth/refresh`, {
    method: "POST",
    headers: { "Content-Type": "application/json", ...(await forwardedHeaders()) },
    body: JSON.stringify({ refreshToken }),
    cache: "no-store",
  });
  if (response.status === 401) return null;
  if (!response.ok) throw new Error(`Token refresh failed with HTTP ${response.status}`);
  const body = (await response.json()) as { data: Tokens };
  return body.data;
}

/** New tokens for a refresh token, or null if the session is over. Throws if the backend is down. */
export function refreshTokens(refreshToken: string): Promise<Tokens | null> {
  const now = Date.now();
  for (const [key, entry] of refreshes) {
    if (now - entry.startedAt > REFRESH_REUSE_WINDOW_MS) refreshes.delete(key);
  }
  let entry = refreshes.get(refreshToken);
  if (!entry) {
    entry = { result: exchange(refreshToken), startedAt: now };
    refreshes.set(refreshToken, entry);
    // A failed exchange (backend unreachable) must not be remembered.
    entry.result.catch(() => refreshes.delete(refreshToken));
  }
  return entry.result;
}

// ---------------------------------------------------------------- calling the backend

export interface BackendRequest {
  method: string;
  /** Path under /api/v1, starting with a slash, including any query string. */
  path: string;
  body?: BodyInit;
  contentType?: string;
}

/**
 * Calls the backend as the signed-in user. Refreshes the access token when it has expired
 * and updates the cookies; if the session cannot be continued the cookies are cleared and
 * the backend's 401 is returned.
 */
export async function callBackend(request: BackendRequest): Promise<Response> {
  const refreshToken = await readRefreshToken();
  let accessToken = await readAccessToken();

  if (!accessToken && refreshToken) {
    accessToken = await renew(refreshToken);
  }

  let response = await send(request, accessToken);
  if (response.status === 401 && accessToken && refreshToken) {
    // The token was rejected before its cookie ran out (clock skew, or the key changed).
    const renewed = await renew(refreshToken);
    if (renewed) response = await send(request, renewed);
  }
  return response;
}

async function renew(refreshToken: string): Promise<string | undefined> {
  const tokens = await refreshTokens(refreshToken);
  if (!tokens) {
    await clearTokens();
    return undefined;
  }
  await storeTokens(tokens);
  return tokens.accessToken;
}

async function send(request: BackendRequest, accessToken: string | undefined): Promise<Response> {
  return fetch(`${getBackendUrl()}/api/v1${request.path}`, {
    method: request.method,
    headers: {
      ...(request.contentType ? { "Content-Type": request.contentType } : {}),
      ...(accessToken ? { Authorization: `Bearer ${accessToken}` } : {}),
      ...(await forwardedHeaders()),
    },
    body: request.body,
    cache: "no-store",
  });
}

/** For tests: forgets remembered refreshes. */
export function resetRefreshes(): void {
  refreshes.clear();
}
