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
describe("Scheduled task ShedLock", () => {
    const lock = {
        name: "billing.reconcile",
        held: true,
        releaseSupported: true,
        lockedBy: "billing-api-02",
        lockedAt: "2026-01-01T10:00:00Z",
        lockUntil: "2026-01-01T10:30:00Z",
    };

    const visit = (authorities: string) => {
        cy.visit("/instance/worker/scheduled-tasks", {
            onBeforeLoad(win) {
                win.document.cookie = `authorities=${btoa(authorities)}; path=/`;
                win.localStorage.setItem("i18nextLng", "en");
            },
        });
    };

    beforeEach(() => {
        const task = {
            className: "billing.InvoiceScheduler",
            enabled: true,
            successRate: null,
            interval: 60000,
            initialDelay: 0,
        };
        cy.viewport(1440, 900);
        cy.intercept("GET", "**/settings", {});
        cy.intercept("GET", "**/users/me", { username: "tester" });
        cy.intercept("GET", "**/instances/worker/profile", {
            instance: { instanceId: "worker", name: "Worker", deployedAt: "2026-01-01T09:00:00Z" },
            siblingsCount: 0,
            features: ["scheduled-tasks"],
        });
        let held = true;
        cy.intercept("POST", "**/scheduled-tasks/worker/shedlock/release", (request) => {
            held = false;
            request.reply({ statusCode: 204 });
        }).as("release");
        cy.intercept("GET", "**/scheduled-tasks/worker", (request) => {
            request.reply({
                cron: [],
                fixedDelay: [],
                fixedRate: [
                    { ...task, taskId: "1", methodName: "reconcileInvoices", shedLock: { ...lock, held } },
                    {
                        ...task,
                        taskId: "2",
                        methodName: "logStats",
                        shedLock: { name: "stats", releaseSupported: false },
                    },
                    { ...task, taskId: "3", methodName: "collectMetrics" },
                ],
            });
        }).as("tasks");
        cy.intercept("GET", "**/scheduled-tasks/worker/history?*", {
            summary: null,
            executions: [],
            failuresByErrorType: [],
            totalExecutions: 0,
            size: 30,
            page: 0,
        });
    });

    it("confirms release by name and refreshes the lease", () => {
        visit("[scheduled-tasks:write]");
        cy.contains("button", lock.name).should("have.attr", "aria-expanded", "false");
        cy.contains("button", "Held").click();
        cy.contains("dd", lock.lockedBy).should("be.visible");
        cy.contains("button", lock.name).click();
        cy.contains("dd", lock.lockedBy).should("not.be.visible");
        cy.contains("button", lock.name).click();
        cy.contains("dd", lock.lockedBy).should("be.visible");
        cy.contains("time", "10:00:00 UTC").should("be.visible");
        cy.contains("button", "Release lock").click();
        cy.get('[role="dialog"]').should("contain.text", lock.name).and("contain.text", lock.lockedBy);
        cy.contains("button", "Cancel").click();
        cy.get("@release.all").should("have.length", 0);

        cy.contains("button", "Release lock").click();
        cy.get('[role="dialog"]').contains("button", "Release lock").click();
        cy.wait("@release").its("request.body").should("deep.equal", { name: lock.name });
        cy.contains("button", "Available").should("have.attr", "aria-expanded", "true");
        cy.contains("dt", "Last locked by").next().should("have.text", lock.lockedBy);
        cy.contains("button", "Release lock").should("not.exist");
    });

    it("distinguishes an unsupported provider from a task without a lock", () => {
        visit("[scheduled-tasks:write]");
        cy.contains("button", "Held").should("be.visible");
        cy.contains("button", "logStats").click();
        cy.contains("button", "Unknown").click();
        cy.contains("button", "stats").should("be.visible");
        cy.contains("button", "Release lock").should("be.disabled").parent().focus();
        cy.get('[role="tooltip"]').should("contain.text", "JDBC");

        cy.contains("button", "collectMetrics").click();
        cy.contains("header", "collectMetrics").should("be.visible");
        cy.contains("button", "ShedLock").should("not.exist");
        cy.get("@tasks.all").should("have.length", 1);
    });

    it("disables release without scheduled task write access", () => {
        visit("[]");
        cy.contains("button", "Held").click();
        cy.contains("button", "Release lock").should("be.disabled");
    });
});
