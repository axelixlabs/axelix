/** Picks the current locale's variant, falling back to English. */
export const translate = (variants: Record<string, string>, locale: string | undefined) =>
    variants[locale ?? "en"] ?? variants.en;
