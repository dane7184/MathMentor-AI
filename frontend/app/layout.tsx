import type { Metadata } from "next";
import { Fraunces, Geist, Geist_Mono } from "next/font/google";

import { InlineScript } from "@/components/inline-script";
import { themeInitScript } from "@/lib/theme";

import { Providers } from "./providers";
import "./globals.css";

const geistSans = Geist({
  variable: "--font-geist-sans",
  subsets: ["latin"],
});

const geistMono = Geist_Mono({
  variable: "--font-geist-mono",
  subsets: ["latin"],
});

const fraunces = Fraunces({
  variable: "--font-fraunces",
  subsets: ["latin"],
});

export const metadata: Metadata = {
  title: {
    default: "MathMentor AI",
    template: "%s · MathMentor AI",
  },
  description:
    "An AI mathematics tutor that teaches step by step, with every result computed and checked by a symbolic math engine.",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    // The theme script sets data-theme on <html> and theme on <body> before hydration.
    <html
      lang="en"
      className={`${geistSans.variable} ${geistMono.variable} ${fraunces.variable} h-full antialiased`}
      suppressHydrationWarning
    >
      <body className="flex min-h-full flex-col" suppressHydrationWarning>
        <InlineScript html={themeInitScript} />
        <Providers>{children}</Providers>
      </body>
    </html>
  );
}
