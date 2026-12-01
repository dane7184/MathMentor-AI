// @vitest-environment node
import { describe, expect, it, vi } from "vitest";

vi.mock("server-only", () => ({}));

import { crossSiteRejection, relay } from "./http";

function post(headers: Record<string, string>): Request {
  return new Request("http://internal/api/backend/problems", { method: "POST", headers });
}

describe("crossSiteRejection", () => {
  it("allows a request from this site", () => {
    expect(crossSiteRejection(post({ origin: "https://mathmentor.example.com", host: "mathmentor.example.com" }))).toBeNull();
    expect(crossSiteRejection(post({ origin: "http://localhost:3000", host: "localhost:3000" }))).toBeNull();
  });

  it("uses the public host name when behind a proxy", () => {
    const request = post({
      origin: "https://mathmentor.example.com",
      host: "frontend:3000",
      "x-forwarded-host": "mathmentor.example.com",
    });

    expect(crossSiteRejection(request)).toBeNull();
  });

  it("rejects a request sent by a page on another site", async () => {
    const rejection = crossSiteRejection(post({ origin: "https://evil.example", host: "mathmentor.example.com" }));

    expect(rejection?.status).toBe(403);
    expect((await rejection!.json()).error.code).toBe("FORBIDDEN");
  });

  it("rejects a look-alike host, a different port and a malformed origin", () => {
    const host = "mathmentor.example.com";
    for (const origin of ["https://mathmentor.example.com.evil.example", "https://mathmentor.example.com:8443", "null"]) {
      expect(crossSiteRejection(post({ origin, host }))?.status, origin).toBe(403);
    }
  });

  it("allows a request with no Origin unless the browser says it is cross-site", () => {
    expect(crossSiteRejection(post({ host: "localhost:3000" }))).toBeNull();
    expect(crossSiteRejection(post({ host: "localhost:3000", "sec-fetch-site": "cross-site" }))?.status).toBe(403);
  });
});

describe("relay", () => {
  it("passes the status, body and content type through", async () => {
    const relayed = await relay(
      new Response('{"success":true}', {
        status: 201,
        headers: { "Content-Type": "application/json", "Retry-After": "12", "Set-Cookie": "leak=1", "X-Internal": "y" },
      }),
    );

    expect(relayed.status).toBe(201);
    expect(await relayed.text()).toBe('{"success":true}');
    expect(relayed.headers.get("content-type")).toBe("application/json");
    expect(relayed.headers.get("retry-after")).toBe("12");
    // Nothing else from the backend's response reaches the browser.
    expect(relayed.headers.get("set-cookie")).toBeNull();
    expect(relayed.headers.get("x-internal")).toBeNull();
    expect(relayed.headers.get("cache-control")).toBe("no-store");
  });

  it("passes through an empty 204 and the caching of an image", async () => {
    expect((await relay(new Response(null, { status: 204 }))).status).toBe(204);

    const image = await relay(
      new Response(new Uint8Array([1, 2, 3]), {
        headers: { "Content-Type": "image/png", "Cache-Control": "max-age=3600, private", "X-Content-Type-Options": "nosniff" },
      }),
    );
    expect(image.headers.get("cache-control")).toBe("max-age=3600, private");
    expect(image.headers.get("x-content-type-options")).toBe("nosniff");
    expect(new Uint8Array(await image.arrayBuffer())).toEqual(new Uint8Array([1, 2, 3]));
  });
});
