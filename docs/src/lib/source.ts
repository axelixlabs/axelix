import { llms, loader } from "fumadocs-core/source";
import { lucideIconsPlugin } from "fumadocs-core/source/lucide-icons";
import { metaSchema, pageSchema } from "fumadocs-core/source/schema";
import { defineDocs } from "fumadocs-mdx/macro";
import { z } from "zod";

import { BASE_PATH, DEFAULT_LOCALE } from "./constants.mjs";
import { i18n } from "./i18n";
import { PLACEHOLDER, getLatestVersion } from "./remark-axelix-version";

const docs = defineDocs({
    dir: "content/docs",
    docs: {
        // `enterprise: true` marks a page about an Axelix Enterprise feature with a chip by its title.
        schema: pageSchema.extend({ enterprise: z.boolean().optional() }),
        // Resolves each page's git commit date into `page.data.lastModified` (typed via the
        // macro), consumed by the sitemap's <lastmod>. Needs full git history at build (CI:
        // fetch-depth 0); a shallow clone makes every date equal to checkout time.
        lastModified: true,
        postprocess: {
            includeProcessedMarkdown: true,
        },
    },
    meta: {
        schema: metaSchema,
    },
});

const contentSource = docs.toFumadocsSource();
/** Origin of the deployed site, without `basePath`. */
export const siteOrigin = new URL(process.env.SITE_URL ?? "https://axelix.io").origin;

// See https://fumadocs.dev/docs/headless/source-api for more info
export const source = loader({
    i18n,
    // the `/docs` prefix comes from `basePath`, so pages are mounted at the root here
    baseUrl: "/",
    source: contentSource,
    plugins: [lucideIconsPlugin()],
});

/**
 * LLM exports need deployment URLs, while the regular source must keep paths relative to
 * Next's basePath because Next adds that prefix to normal links automatically.
 *
 * TODO: wrapper — overrides Fumadocs' default LLM-export URL generation.
 */
const llmsSource = loader({
    i18n,
    baseUrl: "/",
    source: contentSource,
    url: (slugs, locale) => {
        const localePrefix = locale && locale !== DEFAULT_LOCALE ? `/${locale}` : "";
        return `${siteOrigin}${BASE_PATH}${localePrefix}/${slugs.join("/")}`;
    },
    plugins: [lucideIconsPlugin()],
});

// TODO: wrapper — overrides Fumadocs' default per-page Markdown rendering shape.
export const docsLlms = llms(llmsSource, {
    renderPage: async (page) => `# ${page.data.title} (${page.url})

${page.data.description ?? ""}

${(await page.data.getText("processed")).replaceAll(PLACEHOLDER, getLatestVersion())}`,
});
