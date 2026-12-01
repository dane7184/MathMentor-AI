import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { Button } from "./button";

describe("Button", () => {
  it("renders a button that does not submit forms by default", () => {
    render(<Button>Save</Button>);

    expect(screen.getByRole("button", { name: "Save" })).toHaveAttribute("type", "button");
  });

  it("calls onClick, and not when disabled", async () => {
    const onClick = vi.fn();
    const { rerender } = render(<Button onClick={onClick}>Save</Button>);

    await userEvent.click(screen.getByRole("button"));
    expect(onClick).toHaveBeenCalledTimes(1);

    rerender(
      <Button onClick={onClick} disabled>
        Save
      </Button>,
    );
    await userEvent.click(screen.getByRole("button"));
    expect(onClick).toHaveBeenCalledTimes(1);
  });

  it("styles its child element when asChild is set", () => {
    render(
      <Button asChild variant="outline">
        <a href="/workspace">Open</a>
      </Button>,
    );

    const link = screen.getByRole("link", { name: "Open" });
    expect(link).toHaveAttribute("href", "/workspace");
    expect(link).toHaveClass("border");
    expect(link).not.toHaveAttribute("type");
  });

  it("lets a caller's class override a variant class", () => {
    render(<Button className="h-20">Tall</Button>);

    const button = screen.getByRole("button");
    expect(button).toHaveClass("h-20");
    expect(button).not.toHaveClass("h-10");
  });
});
