import { describe, expect, it } from "vitest";
import { languages, pickLanguage } from "./strings";

describe("pickLanguage", () => {
  it("uses the first supported language, ignoring the region", () => {
    expect(pickLanguage(["fr-FR", "es-AR", "en-US"])).toBe("es");
  });

  it("falls back to English", () => {
    expect(pickLanguage(["fr-FR"])).toBe("en");
    expect(pickLanguage([])).toBe("en");
  });
});

describe("strings", () => {
  it("has no empty text in any language", () => {
    for (const strings of Object.values(languages)) {
      for (const text of Object.values(strings)) expect(text.trim()).not.toBe("");
    }
  });
});
