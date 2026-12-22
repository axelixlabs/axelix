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
describe("Scheduled task time zone", () => {
    it("distinguishes scheduler defaults, explicit zones and older starters", () => {
        const task = { className: "billing.InvoiceScheduler", enabled: true, successRate: null };
        const cron = { ...task, expression: "0 0 2 * * *" };

        cy.viewport(1440, 900);
        cy.intercept("GET", "**/settings", {});
        cy.intercept("GET", "**/users/me", { username: "tester" });
        cy.intercept("GET", "**/instances/worker/profile", { statusCode: 404 });
        cy.intercept("GET", "**/scheduled-tasks/worker", {
            cron: [
                { ...cron, taskId: "1", methodName: "implicit", timeZone: "UTC", timeZoneExplicit: false },
                { ...cron, taskId: "2", methodName: "explicit", timeZone: "UTC", timeZoneExplicit: true },
                { ...cron, taskId: "3", methodName: "legacy" },
                { ...cron, taskId: "4", methodName: "legacyNull", timeZone: null, timeZoneExplicit: null },
            ],
            fixedDelay: [{ ...task, taskId: "5", methodName: "poll", interval: 1000, initialDelay: 0 }],
            fixedRate: [],
        });
        cy.intercept("GET", "**/scheduled-tasks/worker/shedlock?*", { statusCode: 204 });
        cy.intercept("GET", "**/scheduled-tasks/worker/history?*", {
            summary: null,
            executions: [],
            failuresByErrorType: [],
            totalExecutions: 0,
            size: 30,
            page: 0,
        });
        cy.visit("/instance/worker/scheduled-tasks", {
            onBeforeLoad(win) {
                win.document.cookie = `authorities=${btoa("[]")}; path=/`;
                win.localStorage.setItem("i18nextLng", "en");
            },
        });

        const zoneField = () => cy.contains("dt", "Time zone").next("dd");
        zoneField().should("contain.text", "Scheduler default (UTC)").and("contain.text", "No zone set in @Scheduled");

        zoneField().contains("Scheduler default (UTC)").trigger("mouseover");
        cy.get('[role="tooltip"]')
            .should("be.visible")
            .within(() => {
                cy.contains("strong", "No zone set in @Scheduled").should("be.visible");
                cy.contains("span", "Set the zone attribute on @Scheduled").should("be.visible");
            });

        cy.contains("button", "explicit").click();
        zoneField().should("have.text", "UTC");

        for (const method of ["legacy", "legacyNull"]) {
            cy.contains("button", method).click();
            zoneField().should("have.text", "—");
        }

        cy.contains("button", "poll").click();
        cy.contains("dt", "Schedule").should("be.visible");
        cy.contains("dt", "Time zone").should("not.exist");
    });
});
