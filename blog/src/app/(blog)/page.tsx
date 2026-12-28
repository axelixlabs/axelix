import type { Metadata } from "next";
import { Suspense } from "react";
import { BlogFeed, BlogHomeClient } from "@/components";
import { getSortedCardItems } from "@/lib/source";
import { withBlogBasePath } from "@/lib/url";
import styles from "./page.module.css";

export const metadata: Metadata = {
  // `absolute` skips the "— Axelix Blog" suffix the root layout adds to page titles.
  title: { absolute: "Axelix Blog | Java & Spring Boot Articles and Updates" },
  alternates: { canonical: withBlogBasePath("/") },
};

// Fully static: we never read `searchParams` here (that would force dynamic
// rendering with `Cache-Control: private`). Filtering/pagination happen on the
// client from the URL; the whole dataset ships in the RSC payload.
export const revalidate = false;

export default async function HomePage() {
  const items = await getSortedCardItems();

  return (
    <>
      <header className={styles.BlogHero}>
        <div className="wrap">
          <h1>
            Axelix <span className={styles.Accent}>Blog</span>
          </h1>
        </div>
      </header>
      {/* `useSearchParams` keeps `BlogHomeClient` out of the static HTML, so the fallback
          is what crawlers get: the first page of posts with their links. */}
      <Suspense fallback={<BlogFeed items={items} />}>
        <BlogHomeClient items={items} />
      </Suspense>
    </>
  );
}
