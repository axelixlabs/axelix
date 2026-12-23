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
package com.axelixlabs.axelix.master.domain.findings;

/**
 * How serious a finding is, independent of the application in which it occurs.
 * The catalog and API use the explicit score, which ranges from 1 to 5.
 */
public enum Severity {
    INFORMATIONAL(1, "Worth knowing. No action is required."),
    LOW(2, "Address when convenient."),
    MODERATE(3, "Plan remediation."),
    HIGH(4, "Prioritize remediation."),
    CRITICAL(5, "Requires immediate attention.");

    private final int score;
    private final String description;

    Severity(int score, String description) {
        this.score = score;
        this.description = description;
    }

    public int getScore() {
        return score;
    }

    public String getDescription() {
        return description;
    }

    /**
     * @throws IllegalArgumentException if the score is outside the range 1 to 5
     */
    public static Severity fromScore(int score) {
        for (Severity severity : values()) {
            if (severity.score == score) {
                return severity;
            }
        }
        throw new IllegalArgumentException("Invalid finding severity score: " + score);
    }
}
