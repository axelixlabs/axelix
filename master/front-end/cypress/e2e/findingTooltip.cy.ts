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
describe("Configuration findings", () => {
    const dangerousValue = {
        findingId: "AXLX-1018",
        title: "The H2 Console is enabled",
        rationale: "The console provides a SQL editor over HTTP.",
        category: "CONFIGURATION",
        concern: "SECURITY",
        severity: 4,
        alternativeExample: "false",
    };

    const visit = (page: string) => {
        cy.viewport(1440, 900);
        cy.intercept("GET", "**/settings", {});
        cy.intercept("GET", "**/users/me", { username: "tester" });
        cy.intercept("GET", "**/instances/worker/profile", {
            instance: { instanceId: "worker", name: "worker", commitShaShort: "a0b7abc", deployedAt: null },
            features: [],
            siblingsCount: 0,
        });
        cy.visit(`/instance/worker/${page}`, {
            onBeforeLoad(win) {
                win.document.cookie = `authorities=${btoa("[]")}; path=/`;
                win.localStorage.setItem("i18nextLng", "en");
            },
        });
    };

    const checkFinding = () => {
        cy.get('[role="tooltip"]')
            .should("be.visible")
            .within(() => {
                cy.contains(dangerousValue.findingId);
                cy.contains(dangerousValue.title);
                cy.contains(dangerousValue.rationale);
                cy.contains("dt", "Category").next().should("have.text", "Configuration");
                cy.contains("dt", "Concern").next().should("have.text", "Security");
                cy.contains("dt", "Severity").next().should("have.text", "4/5");
            });
    };

    it("shows a finding on hover in Configuration Properties", () => {
        // given.
        cy.intercept("GET", "**/configprops/feed/worker", {
            beans: [
                {
                    beanName: "H2ConsoleProperties",
                    prefix: "spring.h2.console",
                    properties: [
                        { key: "enabled", value: "true", dangerousValue },
                        { key: "path", value: "/h2-console" },
                    ],
                },
            ],
        });
        visit("config-props");

        // when.
        cy.contains("button", "Dangerous value").trigger("mouseover");

        // then.
        checkFinding();
        cy.contains(".TableRow", "/h2-console").should("not.contain.text", "Dangerous value");
    });

    for (const [level, findingId, title, severity] of [
        ["WARNING", "AXLX-1025", "A configuration property is deprecated", 2],
        ["ERROR", "AXLX-1026", "A configuration property is no longer supported", 4],
    ] as const) {
        it(`shows the ${level} finding on focus alongside a dangerous value in Environment`, () => {
            // given.
            const finding = {
                findingId,
                title,
                severity,
                concern: "RELIABILITY",
                category: "CONFIGURATION",
                rationale: "The application may use a default value after an upgrade.",
            };
            const property = {
                name: "spring.h2.console.enabled",
                value: "true",
                dangerousValue,
                deprecation: { level, message: "Legacy", finding },
            };
            cy.intercept("GET", "**/env/feed/worker", {
                activeProfiles: [],
                defaultProfiles: [],
                propertySources: [{ name: "application.properties", properties: [property] }],
            });
            visit("environment");

            // when.
            cy.contains("button", `Deprecated · ${level.toLowerCase()}`).focus();

            // then.
            cy.get('[role="tooltip"]')
                .should("be.visible")
                .within(() => {
                    cy.contains(findingId);
                    cy.contains(title);
                    cy.contains("dt", "Concern").next().should("have.text", "Reliability");
                    cy.contains("dt", "Severity").next().should("have.text", `${severity}/5`);
                });
            cy.contains("button", "Dangerous value").should("be.visible");
        });
    }
});
