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
describe("Scheduled task execution history", () => {
    it("shows how each successful or failed execution was launched", () => {
        // given.
        const task = { taskId: "1", className: "billing.InvoiceScheduler", methodName: "poll", enabled: true };
        const lastRunAt = "2026-01-01T10:01:00Z";
        cy.viewport(1440, 900);
        cy.intercept("GET", "**/settings", {});
        cy.intercept("GET", "**/users/me", { username: "tester" });
        cy.intercept("GET", "**/instances/worker/profile", {
            instance: { instanceId: "worker", name: "Worker", deployedAt: "2026-01-01T09:00:00Z" },
            siblingsCount: 0,
            features: ["scheduled-tasks"],
        });
        cy.intercept("GET", "**/scheduled-tasks/worker", {
            cron: [],
            fixedDelay: [{ ...task, interval: 60000, initialDelay: 0, successRate: 50 }],
            fixedRate: [],
        });
        cy.intercept("GET", "**/scheduled-tasks/worker/history?*", {
            summary: {
                lastRunAt,
                totalRuns: 2,
                failedRuns: 1,
                successRate: 50,
                averageDurationMillis: 15,
                p95DurationMillis: 20,
                maxDurationMillis: 20,
            },
            executions: [
                {
                    startedAt: lastRunAt,
                    instanceId: "1",
                    instanceName: "worker-1",
                    launchType: "MANUAL",
                    durationMillis: 10,
                    success: false,
                    errorType: "TimeoutException",
                },
                {
                    startedAt: "2026-01-01T10:00:00Z",
                    instanceId: "2",
                    instanceName: "worker-2",
                    launchType: "SCHEDULED",
                    durationMillis: 20,
                    success: true,
                },
            ],
            failuresByErrorType: [],
            totalExecutions: 2,
            size: 30,
            page: 0,
        });

        // when.
        cy.visit("/instance/worker/scheduled-tasks", {
            onBeforeLoad(win) {
                win.document.cookie = `authorities=${btoa("[]")}; path=/`;
                win.localStorage.setItem("i18nextLng", "en");
            },
        });

        // then.
        cy.contains("span:visible", "worker-1").parent().contains("Manual").should("be.visible");
        cy.contains("span:visible", "worker-2").parent().contains("Scheduled").should("be.visible");
    });
});
