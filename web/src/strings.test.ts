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
    for (const { errors, ...texts } of Object.values(languages)) {
      for (const text of [...Object.values(texts), ...Object.values(errors)]) expect(text.trim()).not.toBe("");
    }
  });

  it("uses the same placeholders in every language", () => {
    const holes = (text: string) => (text.match(/\{\w+\}/g) ?? []).sort();
    for (const [key, text] of Object.entries(languages.en)) {
      if (typeof text === "string") expect(holes(languages.es[key as "title"]), key).toEqual(holes(text));
    }
  });
});
