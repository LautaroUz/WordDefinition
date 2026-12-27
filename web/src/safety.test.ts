import { describe, expect, it } from "vitest";

const sources = import.meta.glob(["./**/*.{ts,tsx}", "!./**/*.test.ts"], {
  query: "?raw",
  import: "default",
  eager: true,
}) as Record<string, string>;

describe("the client", () => {
  it("never renders text as HTML", () => {
    expect(Object.keys(sources).length).toBeGreaterThan(5);
    for (const [file, source] of Object.entries(sources)) {
      expect(source, file).not.toMatch(/dangerouslySetInnerHTML|innerHTML|insertAdjacentHTML/);
    }
  });

  it("avoids what only works on localhost", () => {
    for (const [file, source] of Object.entries(sources)) {
      expect(source, file).not.toMatch(/randomUUID|navigator\.(clipboard|wakeLock|serviceWorker)/);
    }
  });
});
