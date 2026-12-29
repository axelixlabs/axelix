import type { MetadataRoute } from "next";

import { DEFAULT_LOCALE, prefixedLocales } from "@/lib/constants.mjs";
import { DOCS_ROOT_DUPLICATE, getCanonicalUrl } from "@/lib/shared";
import { source } from "@/lib/source";

/**
 * hreflang alternates for a page, keyed by locale plus `x-default`. A prefixed
 * locale that falls back to the default source file is omitted — advertising it
 * would promise a translation that does not exist (same guard as `generateMetadata`).
 */
function languageAlternates(slug: string[] | undefined) {
    const defaultPage = source.getPage(slug, DEFAULT_LOCALE);
    if (!defaultPage) return undefined;

    const defaultUrl = getCanonicalUrl(defaultPage.url);
    const languages: Record<string, string> = {
        [DEFAULT_LOCALE]: defaultUrl,
        "x-default": defaultUrl,
    };

    for (const locale of prefixedLocales) {
        const page = source.getPage(slug, locale);
        if (page && page.path !== defaultPage.path) languages[locale] = getCanonicalUrl(page.url);
    }

    // only a real translation (beyond the default + x-default) is worth emitting
    return Object.keys(languages).length > 2 ? { languages } : undefined;
}

export default function sitemap(): MetadataRoute.Sitemap {
    // `getPages()` yields a page per locale, so every localized URL is a
    // first-class entry; `languageAlternates` makes their hreflang sets reciprocal.
    return source
        .getPages()
        .filter((page) => page.slugs.join("/") !== DOCS_ROOT_DUPLICATE)
        .map((page) => ({
            url: getCanonicalUrl(page.url),
            lastModified: page.data.lastModified,
            alternates: languageAlternates(page.slugs),
        }));
}
