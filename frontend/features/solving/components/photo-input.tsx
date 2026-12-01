"use client";

import { useMutation } from "@tanstack/react-query";
import { Camera } from "lucide-react";
import { useRef } from "react";

import { ErrorNotice, Notice } from "@/components/notice";
import { Button } from "@/components/ui/button";
import { useSession } from "@/hooks/use-session";
import { api } from "@/lib/api";
import type { ImageUpload } from "@/types/domain";

/** Matches the backend's limit, so an oversized file is refused before it is uploaded. */
const MAX_BYTES = 5 * 1024 * 1024;

interface PhotoInputProps {
  /** Called with what was read from the photo, for the student to check in the editor. */
  onRecognized: (latex: string, imageId: string) => void;
}

/**
 * Reads a problem from a photo. The transcription goes into the editor as a suggestion:
 * the student checks and corrects it there before doing anything with it.
 */
export function PhotoInput({ onRecognized }: PhotoInputProps) {
  const session = useSession();
  const input = useRef<HTMLInputElement>(null);

  const upload = useMutation({
    mutationFn: async (file: File) => {
      if (file.size > MAX_BYTES) throw new Error("too-large");
      const form = new FormData();
      form.append("file", file);
      return api<ImageUpload>("/images", { method: "POST", form });
    },
    onSuccess: (image) => {
      if (image.recognition.latex) onRecognized(image.recognition.latex, image.id);
    },
  });

  if (session.status !== "signed-in") return null;

  const image = upload.data;
  const tooLarge = upload.error instanceof Error && upload.error.message === "too-large";

  return (
    <div className="space-y-3">
      <input
        ref={input}
        type="file"
        accept="image/png,image/jpeg,image/webp,image/gif"
        className="sr-only"
        aria-label="Photo of a problem"
        tabIndex={-1}
        onChange={(event) => {
          const file = event.target.files?.[0];
          if (file) upload.mutate(file);
          // Allow choosing the same file again.
          event.target.value = "";
        }}
      />
      <Button variant="outline" size="sm" disabled={upload.isPending} onClick={() => input.current?.click()}>
        <Camera aria-hidden="true" />
        {upload.isPending ? "Reading the photo…" : "Use a photo"}
      </Button>

      {tooLarge ? (
        <Notice tone="error">The photo is larger than 5 MB. Choose a smaller one.</Notice>
      ) : (
        <ErrorNotice error={upload.error} />
      )}

      {image && !upload.isPending && !upload.error && (
        <Notice>
          {image.recognition.latex ? (
            <>
              <p className="font-medium">Check the problem above against your photo before solving it.</p>
              {image.recognition.note && <p>{image.recognition.note}</p>}
              {image.engineCheck?.status === "UNREADABLE" && (
                <p>The math engine cannot read it as written: {image.engineCheck.errorMessage}</p>
              )}
            </>
          ) : (
            <p>
              No mathematics was found in the photo.
              {image.recognition.note ? ` ${image.recognition.note}` : ""}
            </p>
          )}
        </Notice>
      )}
    </div>
  );
}
