/** Every text the player can read. English is the default. */
const en = {
  title: "Word Definition",
  comingSoon: "The game is not ready yet.",
};

export type Strings = typeof en;

const es: Strings = {
  title: "Word Definition",
  comingSoon: "El juego todavía no está listo.",
};

export const languages = { en, es };

export type Language = keyof typeof languages;

/** The first of the browser's preferred languages that we support, or English. */
export function pickLanguage(preferred: readonly string[]): Language {
  for (const tag of preferred) {
    const base = tag.toLowerCase().split("-")[0];
    if (base === "en" || base === "es") return base;
  }
  return "en";
}
