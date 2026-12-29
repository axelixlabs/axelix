/*
 * Copyright (C) 2025-2026 Axelix Labs
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
import { SectionLabel } from "@/components";
import { FAQList } from "@/components/FAQ/FAQList";
import { HeroBackground } from "@/components/Hero/HeroBackground";
import { HeroVideo } from "@/components/Hero/HeroVideo";
import { Installer } from "@/components/Install/Installer";
import { BLOG_URL, GITHUB_URL, QUARTZ_DASHBOARD_HREF, SITE_URL } from "@/utils";

import type { Metadata } from "next";

import { ExamplePreview } from "../ExamplePreview";
import styles from "../styles.module.css";

const title = "Open-source Quartz Dashboard for Spring Boot";
const description =
    "Monitor Quartz Scheduler jobs across Spring Boot instances. View execution history, rerun failed jobs and edit cron schedules in Axelix’s open-source UI.";
const pageUrl = new URL(QUARTZ_DASHBOARD_HREF, SITE_URL).href;
const dashboard = "/solutions/quartz-dashboard.png";
const guide = `${SITE_URL}/docs/features/spring-framework/quartz`;
const youtubeId = "Dfm8vtqUAlk";
const videoPoster = "/solutions/quartz-video-poster.jpg";
const videoTitle = "Axelix: Manage Quartz Jobs in Spring Boot";

export const metadata: Metadata = {
    title,
    description,
    alternates: { canonical: pageUrl },
    openGraph: {
        title,
        description,
        type: "website",
        siteName: "Axelix",
        url: pageUrl,
        images: [
            { url: "/solutions/quartz-management-og.png", width: 1200, height: 630, alt: "Axelix Quartz Management" },
        ],
    },
};

const structuredData = {
    "@context": "https://schema.org",
    "@type": "WebPage",
    url: pageUrl,
    name: title,
    description,
    breadcrumb: {
        "@type": "BreadcrumbList",
        itemListElement: [
            { "@type": "ListItem", position: 1, name: "Axelix", item: SITE_URL },
            { "@type": "ListItem", position: 2, name: "Quartz Dashboard", item: pageUrl },
        ],
    },
    mainEntity: {
        "@type": "SoftwareApplication",
        name: "Axelix OSS",
        url: SITE_URL,
        applicationCategory: "DeveloperApplication",
        featureList: ["Quartz job execution history", "Manual job execution", "Quartz trigger management"],
        screenshot: `${SITE_URL}${dashboard}`,
        license: "https://www.gnu.org/licenses/lgpl-3.0.html",
        offers: { "@type": "Offer", price: 0, priceCurrency: "USD" },
    },
    video: {
        "@type": "VideoObject",
        name: videoTitle,
        description: "See how to pause a Quartz trigger, run a job on demand and edit its cron schedule in Axelix.",
        thumbnailUrl: `${SITE_URL}${videoPoster}`,
        embedUrl: `https://www.youtube-nocookie.com/embed/${youtubeId}`,
        uploadDate: "2026-12-29T06:43:51-08:00",
        duration: "PT35S",
    },
};

const questions = [
    {
        question: "Do I need to change my Quartz jobs or job store?",
        answer: (
            <p>
                Keep your existing jobs, triggers and job store. Axelix reads the Quartz Scheduler bean in your Spring
                Boot application and stores execution history in its own database. This works with both RAMJobStore and
                JDBCJobStore.
            </p>
        ),
    },
    {
        question: "What happens when I run a job on a Quartz cluster?",
        answer: (
            <p>
                Axelix sends one request. Quartz picks the node that runs the job. The execution history shows which
                instance handled it. If the job disallows concurrent runs, the new run waits for the current one to
                finish.
            </p>
        ),
    },
    {
        question: "Can I give someone read-only access?",
        answer: (
            <p>
                Yes. The Viewer role can inspect jobs, triggers and execution history. Running a job, changing a trigger
                or deleting history requires the <code>quartz:write</code> permission.
            </p>
        ),
    },
    {
        question: "How much execution history does Axelix keep?",
        answer: (
            <p>
                By default, Axelix Master keeps up to 50 runs per job for up to 30 days. You can change both limits in
                the{" "}
                <a className={styles.Link} href={`${guide}#execution-history-retention`}>
                    retention settings
                </a>
                .
            </p>
        ),
    },
    {
        question: "Is the Quartz dashboard free?",
        answer: (
            <p>
                Yes. The dashboard and Quartz MCP tools are part of{" "}
                <a className={styles.Link} href={GITHUB_URL}>
                    Axelix OSS
                </a>
                , available under the LGPL-3.0 license. You host it on your own infrastructure.
            </p>
        ),
    },
];

export default function Page() {
    return (
        <>
            <script type="application/ld+json">{JSON.stringify(structuredData).replace(/</g, "\\u003c")}</script>
            <section className={styles.Hero}>
                <HeroBackground />
                <div className="MainContainer">
                    <h1>
                        Quartz Dashboard <span>for Spring Boot</span>
                    </h1>
                    <p className={styles.Lead}>
                        Monitor Quartz Scheduler jobs across your Spring Boot instances. See why a job failed, run it
                        again or change its schedule without redeploying.
                    </p>
                    <div className={styles.Actions}>
                        <a href="#install">Get started free</a>
                        <a href="#example">See an example</a>
                    </div>
                    <HeroVideo youtubeId={youtubeId} posterSrc={videoPoster} title={videoTitle} />
                </div>
            </section>

            <section className={`${styles.Section} ${styles.Paper}`} id="example">
                <div className={`MainContainer ${styles.Example}`}>
                    <div>
                        <SectionLabel index="01" label="Execution history" />
                        <h2>The order import failed. Can it run again today?</h2>
                        <p>
                            The nightly job expects <code>orders.csv</code> at 2:15 AM. The file arrives late. The next
                            scheduled run is tomorrow.
                        </p>
                        <ol className={styles.Steps}>
                            <li>
                                <h3>Find the failed run</h3>Filter by <b>Failed</b> to see which instance ran the import
                                and why it failed. Here, the exception names the missing file.
                            </li>
                            <li>
                                <h3>Run the import once</h3>Once the file arrives and you know the job is safe to
                                repeat, select <b>Run now</b>. The nightly trigger keeps its schedule.
                            </li>
                            <li>
                                <h3>Check the result</h3>Refresh the history after Axelix collects the run. The new{" "}
                                <b>Manual</b> entry shows whether the import succeeded.
                            </li>
                        </ol>
                        <a className={styles.Link} href={`${BLOG_URL}/quartz-scheduler-from-scratch-part-2`}>
                            Follow the Spring Boot tutorial
                        </a>
                    </div>
                    <ExamplePreview
                        label="Quartz execution history"
                        src="/solutions/quartz-orders.png"
                        width={2380}
                        height={2130}
                        alt="Quartz execution history showing a missing orders.csv file and a successful manual rerun"
                    />
                </div>
            </section>

            <section className={`MainContainer ${styles.Section}`}>
                <SectionLabel index="02" label="Job controls" />
                <h2>Manage Quartz jobs and triggers.</h2>
                <div className={styles.Columns}>
                    <div>
                        <h3>Pause a trigger</h3>
                        <p>
                            Stop new runs during maintenance. Check the misfire policy before resuming so you know how
                            Quartz will handle missed runs.
                        </p>
                    </div>
                    <div>
                        <h3>Change a schedule</h3>
                        <p>
                            Edit a cron expression and preview the next fire time, or change the interval of a simple
                            trigger that repeats indefinitely.
                        </p>
                    </div>
                    <div>
                        <h3>Ask your AI agent</h3>
                        <p>
                            Ask which jobs failed and on which instances. The{" "}
                            <a
                                className={styles.Link}
                                href={`${SITE_URL}/docs/setting-up-master-ui/mcp/mcp-tools#quartz`}
                            >
                                Quartz MCP tools
                            </a>{" "}
                            use the same permissions as the dashboard.
                        </p>
                    </div>
                </div>
                <a className={styles.Link} href={guide}>
                    Explore the Quartz controls
                </a>
                <div className={styles.Comparison}>
                    <h3>What does Axelix add to Spring Boot Actuator?</h3>
                    <div>
                        <p>
                            The{" "}
                            <a
                                className={styles.Link}
                                href="https://docs.spring.io/spring-boot/api/rest/actuator/quartz.html"
                            >
                                Actuator Quartz endpoint
                            </a>{" "}
                            lists jobs and triggers, shows when a trigger last fired and lets you request a run.
                        </p>
                        <p>
                            A trigger can fire on time and the job can still fail. Axelix shows the execution history
                            across all instances. See which instance ran the job, how long it took and which exception
                            it threw. Filter by launch type to compare scheduled runs with manual reruns.
                        </p>
                    </div>
                </div>
            </section>

            <section className={`${styles.Section} ${styles.Paper}`} id="install">
                <div className="MainContainer">
                    <SectionLabel index="03" label="Install" />
                    <h2>Connect your Quartz application.</h2>
                    <p>
                        Run Axelix Master and add the matching starter and build plugin to your service. Use Axelix 1.4
                        or later. Once your service connects, open its instance and select <b>Quartz</b>.
                    </p>
                    <Installer />
                </div>
            </section>

            <section className={`MainContainer ${styles.Section}`} id="faq">
                <SectionLabel index="04" label="FAQ" />
                <h2>Quartz dashboard questions</h2>
                <FAQList items={questions} />
                <a className={styles.Link} href={`${BLOG_URL}/quartz-scheduler-from-scratch-part-1`}>
                    New to Quartz? Learn how jobs and triggers work
                </a>
            </section>
        </>
    );
}
