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
describe("Quartz execution history", () => {
    beforeEach(() => {
        // given. The only failures are older than the default API page.
        cy.viewport(1600, 1000);
        const executions = Array.from({ length: 38 }, (_, index) => ({
            startedAt: new Date(Date.UTC(2026, 0, 1, 0, 0, 38 - Math.floor(index / 2))).toISOString(),
            instanceId: "worker",
            instanceName: "worker",
            triggerName: "timer",
            triggerGroup: "DEFAULT",
            type: "SCHEDULED",
            durationMillis: 10,
            success: index < 30,
            errorType: index < 30 ? null : "JobException",
            errorMessage: index < 30 ? null : `Failure ${index}`,
        }));

        cy.intercept("GET", "**/settings", {});
        cy.intercept("GET", "**/users/me", { username: "tester" });
        cy.intercept("GET", "**/instances/worker/profile", { statusCode: 404 });
        cy.intercept("GET", "**/quartz/worker", {
            schedulers: [
                {
                    schedulerName: "scheduler",
                    schedulerClassName: "Scheduler",
                    jobStoreClassName: "JobStore",
                    threadPoolClassName: "ThreadPool",
                    numberOfJobsExecuted: executions.length,
                },
            ],
        });
        cy.intercept("POST", "**/quartz/worker/jobs", {
            jobs: [{ name: "export", group: "DEFAULT", className: "ExportJob", triggers: [] }],
            executions: [],
        });
        cy.intercept("GET", "**/quartz/worker/history?*", (req) => {
            const size = Number(req.query.size ?? 30);
            const page = Number(req.query.page ?? 0);
            req.reply({
                executions: executions.slice(page * size, (page + 1) * size),
                totalExecutions: executions.length,
                size,
                page,
                summary: {
                    lastRunAt: executions[0].startedAt,
                    totalRuns: 38,
                    failedRuns: 8,
                    successRate: 79,
                    averageDurationMillis: 10,
                    medianDurationMillis: 10,
                    p95DurationMillis: 10,
                    maxDurationMillis: 10,
                },
                failuresByErrorType: [],
            });
        });
        cy.visit("/instance/worker/quartz", {
            onBeforeLoad(win) {
                win.document.cookie = `authorities=${btoa("[]")}; path=/`;
                win.localStorage.setItem("i18nextLng", "en");
            },
        });
    });

    it("shows only the remaining failure on the last filtered page", () => {
        // when.
        cy.contains("button", "Failed 8").click();
        cy.get(".ant-pagination-next").click();

        // then.
        cy.contains("8–8 of 8 executions").should("be.visible");
        cy.contains("Failure 37").should("be.visible");
        cy.get("span:contains(✕ JobException):not(:has(span))").should("have.length", 1);
        cy.contains("✓ Succeeded").should("not.exist");
    });

    it("returns to the first seven executions when switching back to All", () => {
        // when.
        cy.contains("button", "Failed 8").click();
        cy.get(".ant-pagination-next").click();
        cy.contains("button", "All 38").click();

        // then.
        cy.contains("1–7 of 38 executions").should("be.visible");
        cy.get("span:contains(✓ Succeeded)").should("have.length", 7);
        cy.contains("Failure 37").should("not.exist");
    });
});
