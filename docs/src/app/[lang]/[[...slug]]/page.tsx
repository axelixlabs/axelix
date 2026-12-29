import {
    DocsBody,
    DocsDescription,
    DocsPage,
    DocsTitle,
    MarkdownCopyButton,
    ViewOptionsPopover,
} from "fumadocs-ui/layouts/notebook/page";
import { createRelativeLink } from "fumadocs-ui/mdx";
import type { Metadata } from "next";
import { notFound } from "next/navigation";

import { EnterpriseChip } from "@/components/EnterpriseChip";
import { PageActionsBasePathFix } from "@/components/PageActionsBasePathFix";
import { TocPageActions } from "@/components/TocPageActions";
import { getMDXComponents } from "@/components/mdx";
import { DEFAULT_LOCALE, prefixedLocales } from "@/lib/constants.mjs";
import {
    DOCS_ROOT_DUPLICATE,
    GITHUB_REPO_URL,
    getCanonicalUrl,
    getPageImageUrl,
    getPageMarkdownUrl,
    gitConfig,
} from "@/lib/shared";
import { source } from "@/lib/source";

const siteUrl = new URL(process.env.SITE_URL ?? "https://axelix.io/docs");

/**
 * A locale with no file of its own falls back to the default locale, and both
 * pages then share the same source file — advertising `hreflang` for it would
 * promise a translation that does not exist.
 *
 * TODO: custom — hreflang fallback logic, no Fumadocs equivalent.
 */
function getLanguageAlternates(slug: string[] | undefined) {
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

    return languages;
}

export default async function Page(props: PageProps<"/[lang]/[[...slug]]">) {
    const params = await props.params;
    const page = source.getPage(params.slug, params.lang);
    if (!page) notFound();

    const MDX = page.data.body;
    const markdownUrl = getPageMarkdownUrl(page).url;
    const githubFilePath = `${gitConfig.branch}/${gitConfig.contentDir}/${page.path}`;
    const githubFileUrl = `${GITHUB_REPO_URL}/blob/${githubFilePath}`;
    const githubEditUrl = `${GITHUB_REPO_URL}/edit/${githubFilePath}`;
    const reportIssueUrl = new URL(`${GITHUB_REPO_URL}/issues/new`);
    reportIssueUrl.searchParams.set("template", "docs.md");
    reportIssueUrl.searchParams.set("title", `[Docs] ${page.url}`);

    return (
        <DocsPage
            toc={page.data.toc}
            full={page.data.full}
            breadcrumb={{ enabled: false }}
            tableOfContent={{
                container: { className: "pt-8" },
                footer: <TocPageActions editUrl={githubEditUrl} reportUrl={reportIssueUrl.toString()} />,
            }}
            className="xl:pt-8"
        >
            <div className="flex flex-col gap-4 sm:flex-row sm:items-baseline sm:justify-between sm:gap-6">
                <div className="flex flex-wrap items-center gap-3">
                    <DocsTitle>{page.data.title}</DocsTitle>
                    {page.data.enterprise && <EnterpriseChip />}
                </div>

                <PageActionsBasePathFix>
                    <div className="flex shrink-0 items-center gap-2">
                        <MarkdownCopyButton markdownUrl={markdownUrl} />
                        <ViewOptionsPopover markdownUrl={markdownUrl} githubUrl={githubFileUrl} />
                    </div>
                </PageActionsBasePathFix>
            </div>
            <DocsDescription className="mb-6">{page.data.description}</DocsDescription>
            <DocsBody>
                <MDX
                    components={getMDXComponents({
                        // this allows you to link to other pages with relative file paths
                        a: createRelativeLink(source, page),
                    })}
                />
            </DocsBody>
        </DocsPage>
    );
}

export async function generateStaticParams() {
    return source.generateParams();
}

export async function generateMetadata(props: PageProps<"/[lang]/[[...slug]]">): Promise<Metadata> {
    const params = await props.params;
    const page = source.getPage(params.slug, params.lang);
    if (!page) notFound();

    const canonicalSlug = page.slugs.join("/") === DOCS_ROOT_DUPLICATE ? [] : params.slug;
    const canonicalPage = source.getPage(canonicalSlug, params.lang) ?? page;

    return {
        metadataBase: siteUrl,
        // the docs root is what a search for "axelix docs" should surface
        title: page.slugs.length === 0 ? `Axelix Docs — ${page.data.title}` : `${page.data.title} | Axelix Docs`,
        description: page.data.description,
        alternates: {
            canonical: getCanonicalUrl(canonicalPage.url),
            languages: getLanguageAlternates(canonicalSlug),
        },
        openGraph: {
            // already carries `BASE_PATH`, so it is resolved against the origin only
            images: new URL(getPageImageUrl(page).url, siteUrl.origin).toString(),
        },
    };
}
