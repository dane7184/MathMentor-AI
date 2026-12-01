import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";

import type { SystemStatusResult } from "@/types/system";

import { SystemStatusPanel } from "./system-status-panel";

function renderPanel() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <SystemStatusPanel />
    </QueryClientProvider>,
  );
}

function mockStatusResponse(body: SystemStatusResult | null, status = 200) {
  vi.stubGlobal(
    "fetch",
    vi.fn(async () => new Response(JSON.stringify(body), { status })),
  );
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe("SystemStatusPanel", () => {
  it("shows a loading state, then each service with its status", async () => {
    mockStatusResponse({
      reachable: true,
      status: {
        application: "mathmentor-backend",
        version: "0.1.0",
        status: "DEGRADED",
        components: {
          database: { status: "UP", detail: "PostgreSQL 17.1" },
          mathEngine: { status: "DOWN", detail: "Connection refused" },
        },
      },
    });

    renderPanel();
    expect(screen.getByRole("status", { name: "Checking services" })).toBeInTheDocument();

    expect(await screen.findByText("mathmentor-backend v0.1.0")).toBeInTheDocument();
    expect(screen.getByText("PostgreSQL")).toBeInTheDocument();
    expect(screen.getByText("Math engine")).toBeInTheDocument();
    expect(screen.getByText("Connection refused")).toBeInTheDocument();
    expect(screen.getAllByText("Up")).toHaveLength(2);
    expect(screen.getAllByText("Down")).toHaveLength(1);
    expect(fetch).toHaveBeenCalledWith("/api/system-status", expect.anything());
  });

  it("reports the backend as down with the reason when it is unreachable", async () => {
    mockStatusResponse({ reachable: false, message: "Backend is unreachable." });

    renderPanel();

    expect(await screen.findByText("Backend is unreachable.")).toBeInTheDocument();
    expect(screen.getByText("Down")).toBeInTheDocument();
    expect(screen.queryByText("PostgreSQL")).not.toBeInTheDocument();
  });

  it("reports the backend as down when the status request itself fails", async () => {
    mockStatusResponse(null, 500);

    renderPanel();

    expect(await screen.findByText("The status check could not be completed.")).toBeInTheDocument();
    expect(screen.getByText("Down")).toBeInTheDocument();
  });
});
