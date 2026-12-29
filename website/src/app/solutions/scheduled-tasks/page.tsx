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
import { BLOG_URL, GITHUB_URL, QUARTZ_DASHBOARD_HREF, SCHEDULED_TASKS_HREF, SITE_URL } from "@/utils";

import type { Metadata } from "next";
import Link from "next/link";

import { ExamplePreview } from "../ExamplePreview";
import styles from "../styles.module.css";

const title = "Spring Boot Scheduled Tasks Dashboard";
const description =
    "Run Spring @Scheduled tasks manually, view execution history across instances, pause tasks and change cron expressions without restarting your Spring Boot app.";
const pageUrl = new URL(SCHEDULED_TASKS_HREF, SITE_URL).href;
const dashboard = "/solutions/scheduled-tasks.png";
const guide = `${SITE_URL}/docs/features/spring-framework/scheduled-tasks`;
const youtubeId = "aRS7B0c78Jg";
const videoPoster = "/solutions/scheduled-tasks-video-poster.jpg";
const videoTitle = "Axelix: Manage Scheduled Tasks in Spring Boot";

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
        images: [{ url: "/solutions/scheduled-tasks-og.jpg", width: 1200, height: 630, alt: "Axelix Scheduled Tasks" }],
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
            { "@type": "ListItem", position: 2, name: "Scheduled Tasks", item: pageUrl },
        ],
    },
    mainEntity: {
        "@type": "SoftwareApplication",
        name: "Axelix OSS",
        url: SITE_URL,
        applicationCategory: "DeveloperApplication",
        featureList: ["Spring @Scheduled execution history", "Manual task execution", "Runtime schedule changes"],
        screenshot: `${SITE_URL}${dashboard}`,
        license: "https://www.gnu.org/licenses/lgpl-3.0.html",
        offers: { "@type": "Offer", price: 0, priceCurrency: "USD" },
    },
    video: {
        "@type": "VideoObject",
        name: videoTitle,
        description:
            "See why a Spring @Scheduled task failed, run it manually, pause it and edit its cron schedule in Axelix.",
        thumbnailUrl: `${SITE_URL}${videoPoster}`,
        embedUrl: `https://www.youtube-nocookie.com/embed/${youtubeId}`,
        uploadDate: "2026-12-29T07:23:29-08:00",
        duration: "PT26S",
    },
};

const questions = [
    {
        question: "How do I list all @Scheduled tasks and see when they run next?",
        answer: (
            <p>
                Open <b>Scheduled Tasks</b> on a Spring Boot instance. Axelix groups tasks by cron, fixed delay and
                fixed rate. Search by class or method name and select a task. <b>Next run</b> shows the next execution
                time on that instance when Spring has one scheduled.
            </p>
        ),
    },
    {
        question: "Why did my scheduled task run twice on different pods?",
        answer: (
            <p>
                Each replica of a Spring Boot application can schedule the same method independently. Compare start
                times and instance names in <b>Executions</b>. If two pods ran the same task at the same time, check how
                your application coordinates work across replicas. Pausing one instance leaves the others running.
            </p>
        ),
    },
    {
        question: "How much scheduled task history does Axelix keep?",
        answer: (
            <p>
                Axelix Master stores up to 50 runs per task for up to 30 days by default. You can{" "}
                <a className={styles.Link} href={`${guide}#execution-history-retention`}>
                    configure both limits
                </a>
                . The dashboard chart and table show the latest 30 runs. The summary covers all retained runs.
            </p>
        ),
    },
    {
        question: "Can I give my team read-only access to scheduled tasks?",
        answer: (
            <p>
                Yes. Viewers can inspect schedules and execution history. Running a task, changing its trigger or
                switching it on or off requires the <code>scheduled-tasks:write</code> permission.
            </p>
        ),
    },
    {
        question: "Can an AI agent check failed runs and retry a task?",
        answer: (
            <p>
                Yes. With the{" "}
                <a
                    className={styles.Link}
                    href={`${SITE_URL}/docs/setting-up-master-ui/mcp/mcp-tools#scheduled-task-execution`}
                >
                    Axelix MCP tools
                </a>
                , an agent can read execution history across instances and request a single run on a chosen instance if
                it has write access.
            </p>
        ),
    },
    {
        question: "Do I need Quartz to manage @Scheduled methods?",
        answer: (
            <p>
                No. Axelix works with your existing Spring <code>@Scheduled</code> methods. If your application uses
                Quartz jobs and triggers, open the{" "}
                <Link className={styles.Link} href={QUARTZ_DASHBOARD_HREF}>
                    Quartz Dashboard
                </Link>{" "}
                instead.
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
                        Manage Scheduled Tasks <br />
                        <span>in Spring Boot</span>
                    </h1>
                    <p className={styles.Lead}>
                        Check @Scheduled execution history across instances, retry failed tasks and change schedules
                        from the open-source Axelix dashboard.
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
                        <h2>Did the 9 AM inventory sync run?</h2>
                        <p>
                            Stock levels are stale. The sync runs every 15 minutes on a service with two replicas.
                            Here’s how to find the failed run and retry it.
                        </p>
                        <ol className={styles.Steps}>
                            <li>
                                <h3>Check the execution history</h3>
                                Search for <code>syncInventory</code> in <b>Scheduled Tasks</b>. The <b>Executions</b>{" "}
                                table shows the start time, instance, duration and result of each recent run.
                            </li>
                            <li>
                                <h3>Find out why it failed</h3>
                                Filter by <b>Failed</b>. The 08:45 and 09:00 runs timed out on different instances. Both
                                report the same error, <code>Read timed out</code>.
                            </li>
                            <li>
                                <h3>Retry once and verify the result</h3>
                                Once the inventory service recovers and it’s safe to retry, select <b>Run now</b> and
                                confirm. Refresh the history after Axelix collects the result. The 09:03 run succeeded
                                in 325 ms. The next run is still 09:15.
                            </li>
                        </ol>
                        <a className={styles.Link} href={`${BLOG_URL}/scheduled-task-execution-history`}>
                            How Axelix tracks runs across replicas
                        </a>
                    </div>
                    <ExamplePreview
                        label="Scheduled task execution history"
                        src="/solutions/scheduled-tasks-history.png"
                        width={1860}
                        height={1968}
                        alt="Two syncInventory timeouts on separate replicas followed by a successful run at 09:03"
                    />
                </div>
            </section>

            <section className={`MainContainer ${styles.Section}`} id="controls">
                <SectionLabel index="02" label="Task controls" />
                <h2>How do I run a Spring @Scheduled task manually?</h2>
                <div className={styles.Columns}>
                    <div>
                        <h3>Run a task on demand</h3>
                        <p>
                            Open the target instance in Axelix, select <b>Scheduled Tasks</b>, choose the method and
                            click <b>Run now</b>. Confirm to request one immediate run on that instance. The regular
                            schedule stays in place.
                        </p>
                    </div>
                    <div>
                        <h3>Pause and resume a task</h3>
                        <p>
                            Switch the task <b>OFF</b> to skip future runs on this instance. A run already in progress
                            can finish. Switch it back <b>ON</b> to resume the schedule.
                        </p>
                    </div>
                    <div>
                        <h3>Change cron without restarting</h3>
                        <p>
                            Select <b>Edit trigger</b>, enter a six-field Spring cron expression and check the preview
                            before applying it. For fixed-rate or fixed-delay tasks, enter the new interval in
                            milliseconds. Changes apply to this instance only.
                        </p>
                    </div>
                </div>
                <a className={styles.Link} href={guide}>
                    Explore the Scheduled Tasks controls
                </a>
                <div className={styles.Comparison} id="actuator">
                    <h3>Does Spring Boot Actuator show scheduled task execution history?</h3>
                    <div>
                        <p>
                            No. The{" "}
                            <a
                                className={styles.Link}
                                href="https://docs.spring.io/spring-boot/api/rest/actuator/scheduledtasks.html"
                            >
                                /actuator/scheduledtasks endpoint
                            </a>{" "}
                            lists tasks on one instance. Recent Spring Boot versions can also report the last execution
                            and the next scheduled time. After a successful retry, the previous failure drops out of
                            that response.
                        </p>
                        <p>
                            Axelix keeps a history across instances. You can still find the earlier exception, compare
                            run durations and see whether the same error affected more than one replica.
                        </p>
                    </div>
                </div>
            </section>

            <section className={`${styles.Section} ${styles.Paper}`} id="install">
                <div className="MainContainer">
                    <SectionLabel index="03" label="Install" />
                    <h2>Connect your Spring Boot application.</h2>
                    <p>
                        Run Axelix Master and add the matching starter and build plugin to your application. Once it
                        connects, open an instance and select <b>Scheduled Tasks</b>. You can keep your existing
                        @Scheduled methods.
                    </p>
                    <Installer />
                </div>
            </section>

            <section className={`MainContainer ${styles.Section}`} id="faq">
                <SectionLabel index="04" label="FAQ" />
                <h2>Spring Boot scheduled task questions</h2>
                <FAQList items={questions} />
                <a className={styles.Link} href={GITHUB_URL}>
                    Explore Axelix OSS on GitHub
                </a>
            </section>
        </>
    );
}
