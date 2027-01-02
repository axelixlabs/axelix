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
describe("Users pagination", () => {
    beforeEach(() => {
        cy.viewport(1440, 900);
        cy.intercept("GET", "**/settings", { authenticationOptions: [] });
        cy.intercept("GET", "**/users/me", { username: "tester", roles: [] });
        cy.intercept("GET", "**/roles/feed", []);
        cy.intercept("GET", "**/users/feed?*", (req) => {
            const page = Number(req.query.page);
            const totalMatchingCount = req.query.status ? 0 : req.query.search ? 1 : 11;
            const users = Array.from({ length: Math.min(10, totalMatchingCount - page * 10) }, (_, index) => {
                const username = "user" + (req.query.search ? 11 : page * 10 + index + 1);
                return { id: username, username, roles: [], userOrigin: "LOCAL", status: "ACTIVE" };
            });
            req.reply({
                users,
                page,
                size: 10,
                totalMatchingCount,
                metrics: { total: 11, local: 11, dormant: 0, suspended: 0 },
            });
        }).as("feed");
        cy.visit("/administration/users", {
            onBeforeLoad(win) {
                win.document.cookie = `authorities=${btoa('["users:read"]')}; path=/`;
                win.localStorage.setItem("i18nextLng", "en");
            },
        });
        cy.contains("1–10 of 11").should("be.visible");
    });

    it("loads the last page and keeps selections from the first page", () => {
        // given.
        cy.get('[aria-label="Select all users on this page"]').check();

        // when.
        cy.get(".ant-pagination-item-2").click();

        // then.
        cy.contains("11–11 of 11").should("be.visible");
        cy.get('[aria-label="Select user11"]').should("exist");
        cy.get('[aria-label="Select user1"]').should("not.exist");
        cy.contains("10 users selected").should("be.visible");
    });

    it("starts a search on the first page and keeps global account metrics", () => {
        // given.
        cy.get(".ant-pagination-item-2").click();
        cy.contains("11–11 of 11").should("be.visible");

        // when.
        cy.get('input[placeholder="Name, username or email…"]').type("user11");

        // then.
        cy.contains("1–1 of 1").should("be.visible");
        cy.get("@feed").its("request.query").should("include", { search: "user11", page: "0", size: "10" });
        cy.contains("0 OIDC · 11 local").should("be.visible");
    });

    it("resets the page when filtering and shows an empty range for no matches", () => {
        // given.
        cy.get(".ant-pagination-item-2").click();
        cy.contains("11–11 of 11").should("be.visible");
        cy.contains(".ant-select", "Status").click();

        // when.
        cy.contains(".ant-select-item-option", "Suspended").click();

        // then.
        cy.contains("0–0 of 0").should("be.visible");
        cy.get("@feed").its("request.query").should("include", { status: "SUSPENDED", page: "0" });
        cy.contains("0 OIDC · 11 local").should("be.visible");
    });
});
