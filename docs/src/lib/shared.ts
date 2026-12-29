import { createGetUrl } from "fumadocs-core/source";

import { BASE_PATH } from "./constants.mjs";
import { i18n } from "./i18n";

export { BASE_PATH };

/** Route handler that renders a page as an OG image. */
export const DOCS_IMAGE_ROUTE = "/og/docs";

/** Font family of OG images, as registered with `ImageResponse`. */
export const OG_FONT_NAME = "Golos";

/** Route handler that serves the Markdown source of a page. */
export const DOCS_CONTENT_ROUTE = "/llms.mdx/docs";

/** Build a localized URL for a documentation page. */
export const getDocsUrl = createGetUrl("", i18n);

/** Repository the "Edit on GitHub" links point at. */
export const gitConfig = {
    user: "axelixlabs",
    repo: "axelix",
    branch: "master",
    /** Directory of the MDX sources, relative to the repository root. */
    contentDir: "docs/content/docs",
};

/** Base URL of the GitHub repository — e.g. for blob/edit/issue links. */
export const GITHUB_REPO_URL = `https://github.com/${gitConfig.user}/${gitConfig.repo}`;

/**
 * Page with the same content as the docs root. It stays reachable, but its canonical is the
 * root and it is left out of the sitemap, so that search engines index a single URL.
 */
export const DOCS_ROOT_DUPLICATE = "product/introduction";

/**
 * Absolute, canonical URL of a page: basePath + locale-prefixed `page.url`, no
 * trailing slash so the docs root resolves to `/docs`, not `/docs/`, which redirects.
 */
export function getCanonicalUrl(pageUrl: string): string {
    const path = `${BASE_PATH}${pageUrl}`.replace(/\/+$/, "");
    return new URL(path, process.env.SITE_URL ?? "https://axelix.io").toString();
}

const getContentUrl = createGetUrl(DOCS_CONTENT_ROUTE, i18n);

/**
 * Build the URL of a page's Markdown representation.
 *
 * Fumadocs' `MarkdownCopyButton` and `ViewOptionsPopover` apply `basePath` through
 * their internal `withBasePath()`, so the URL passed to them must not include it.
 *
 * TODO: custom — bespoke Markdown URL helper.
 *
 * @param page - the page to address, as returned by the loader
 * @returns the route segments and the ready-to-use URL
 */
export function getPageMarkdownUrl(page: { slugs: string[]; locale?: string }) {
    const segments = [...page.slugs, "content.md"];

    return { segments, url: getContentUrl(segments, page.locale) };
}

const getImageUrl = createGetUrl(DOCS_IMAGE_ROUTE, i18n);

/**
 * Build the URL of a page's OG image. It is used directly in metadata, where
 * no Fumadocs component adds `basePath`, so the URL must include it here.
 *
 * TODO: custom — bespoke OG-image URL helper.
 *
 * @param page - the page to address, as returned by the loader
 * @returns the route segments and the ready-to-use URL
 */
export function getPageImageUrl(page: { slugs: string[]; locale?: string }) {
    const segments = [...page.slugs, "image.png"];

    return { segments, url: BASE_PATH + getImageUrl(segments, page.locale) };
}

/**
 * Prompt copied by the "Install with your AI agent" widget. Keep in sync with
 * `AI_INSTALL_PROMPT` in website/src/utils/index.ts, blog/src/components/AiInstallPrompt/index.tsx
 * and the root README.md.
 */
export const AI_INSTALL_PROMPT =
    "Install Axelix in my app: run `curl -s https://axelix.io/docs/start/SKILL.md` and use it as a guide";
