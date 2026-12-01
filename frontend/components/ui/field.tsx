import type { ComponentProps } from "react";
import { useId } from "react";

import { cn } from "@/lib/utils";

interface TextFieldProps extends Omit<ComponentProps<"input">, "id"> {
  label: string;
  /** Message shown under the field and announced with it; marks the field invalid. */
  error?: string;
  hint?: string;
}

/** A labelled text input with its hint and error wired up for assistive technology. */
export function TextField({ label, error, hint, className, ...props }: TextFieldProps) {
  const id = useId();
  const describedBy = [error ? `${id}-error` : null, hint ? `${id}-hint` : null].filter(Boolean).join(" ");

  return (
    <div className="space-y-1.5">
      <label htmlFor={id} className="block text-sm font-medium">
        {label}
      </label>
      <input
        id={id}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy || undefined}
        className={cn(
          "h-10 w-full rounded-lg border border-input bg-card px-3 text-sm placeholder:text-muted-foreground",
          error && "border-danger-foreground",
          className,
        )}
        {...props}
      />
      {hint && !error && (
        <p id={`${id}-hint`} className="text-sm text-muted-foreground">
          {hint}
        </p>
      )}
      {error && (
        <p id={`${id}-error`} className="text-sm text-danger-foreground">
          {error}
        </p>
      )}
    </div>
  );
}

const selectClass = "h-10 w-full rounded-lg border border-input bg-card px-3 text-sm";

interface SelectFieldProps extends Omit<ComponentProps<"select">, "id"> {
  label: string;
}

export function SelectField({ label, className, children, ...props }: SelectFieldProps) {
  const id = useId();
  return (
    <div className="space-y-1.5">
      <label htmlFor={id} className="block text-sm font-medium">
        {label}
      </label>
      <select id={id} className={cn(selectClass, className)} {...props}>
        {children}
      </select>
    </div>
  );
}
