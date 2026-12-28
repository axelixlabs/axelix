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
package com.axelixlabs.axelix.master.api.external.response;

import com.axelixlabs.axelix.master.domain.findings.AxelixFinding;
import com.axelixlabs.axelix.master.domain.findings.Category;
import com.axelixlabs.axelix.master.domain.findings.Concern;
import com.axelixlabs.axelix.master.domain.findings.FindingId;
import com.axelixlabs.axelix.master.domain.findings.FindingRegistry;

/**
 * Catalog metadata for a finding in an API response.
 */
public record FindingResponse(
        String findingId, Category category, String title, Concern concern, int severity, String rationale) {

    public static FindingResponse from(FindingId id) {
        AxelixFinding finding = FindingRegistry.getFinding(id);
        return new FindingResponse(
                finding.id().value(),
                finding.category(),
                finding.title(),
                finding.concern(),
                finding.severity().getScore(),
                finding.rationale());
    }
}
