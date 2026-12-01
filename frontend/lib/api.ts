import type { ApiResponse } from "@/types/api";
import type { User } from "@/types/domain";

/** A failed API call, carrying what the backend said went wrong. */
export class ApiRequestError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
    /** Per-field messages, for validation errors. */
    readonly fields: Record<string, string> = {},
  ) {
    super(message);
    this.name = "ApiRequestError";
  }

  /** True when the request failed because nobody is signed in (or the session ended). */
  get unauthenticated(): boolean {
    return this.status === 401 && this.code === "UNAUTHORIZED";
  }
}

interface RequestOptions {
  method?: "GET" | "POST" | "PATCH" | "DELETE";
  /** Sent as JSON. */
  json?: unknown;
  /** Sent as multipart form data (file uploads). */
  form?: FormData;
  signal?: AbortSignal;
}

async function request<T>(url: string, options: RequestOptions = {}): Promise<T> {
  let response: Response;
  try {
    response = await fetch(url, {
      method: options.method ?? "GET",
      headers: options.json !== undefined ? { "Content-Type": "application/json" } : undefined,
      body: options.form ?? (options.json !== undefined ? JSON.stringify(options.json) : undefined),
      signal: options.signal,
    });
  } catch (error) {
    if (error instanceof DOMException && error.name === "AbortError") throw error;
    throw new ApiRequestError(0, "NETWORK_ERROR", "The server could not be reached. Check your connection.");
  }

  if (response.status === 204) return undefined as T;

  const body = (await response.json().catch(() => null)) as ApiResponse<T> | null;
  if (!response.ok || !body?.success) {
    throw new ApiRequestError(
      response.status,
      body?.error?.code ?? "UNEXPECTED_RESPONSE",
      body?.error?.message ?? "Something went wrong. Try again.",
      body?.error?.fields,
    );
  }
  return body.data as T;
}

/**
 * Calls the backend API through this site's own server, which adds the signed-in user's
 * credentials. `path` is the path under /api/v1, for example "/problems".
 */
export function api<T>(path: string, options?: RequestOptions): Promise<T> {
  return request<T>(`/api/backend${path}`, options);
}

export const auth = {
  login: (credentials: { email: string; password: string }) =>
    request<User>("/api/auth/login", { method: "POST", json: credentials }),
  register: (details: { email: string; password: string; displayName: string }) =>
    request<User>("/api/auth/register", { method: "POST", json: details }),
  logout: () => request<void>("/api/auth/logout", { method: "POST", json: {} }),
  /** Asks for a reset link. Succeeds whether or not the address has an account. */
  requestPasswordReset: (email: string) =>
    request<void>("/api/auth/password-reset/request", { method: "POST", json: { email } }),
  /** Sets a new password with the token from a reset link. Signs this browser out. */
  resetPassword: (details: { token: string; password: string }) =>
    request<void>("/api/auth/password-reset/confirm", { method: "POST", json: details }),
  /** Confirms an address with the token from a verification link. */
  confirmEmail: (token: string) =>
    request<void>("/api/auth/email-verification/confirm", { method: "POST", json: { token } }),
  /** The signed-in user, or null if nobody is signed in. */
  async currentUser(signal?: AbortSignal): Promise<User | null> {
    try {
      return await api<User>("/users/me", { signal });
    } catch (error) {
      if (error instanceof ApiRequestError && error.status === 401) return null;
      throw error;
    }
  },
};

/** URL of an uploaded image's bytes, usable as an <img> source for the signed-in user. */
export function imageContentUrl(imageId: string): string {
  return `/api/backend/images/${imageId}/content`;
}
