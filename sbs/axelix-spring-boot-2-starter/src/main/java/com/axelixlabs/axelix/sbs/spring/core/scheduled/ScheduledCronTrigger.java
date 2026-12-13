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
package com.axelixlabs.axelix.sbs.spring.core.scheduled;

import java.time.ZoneId;

import org.jspecify.annotations.Nullable;

import org.springframework.scheduling.support.CronTrigger;

/** A cron trigger that exposes the zone used to evaluate its expression. */
final class ScheduledCronTrigger extends CronTrigger {

    private final boolean explicit;
    private final ZoneId fixedZone;

    ScheduledCronTrigger(String expression, ZoneId zone, boolean explicit) {
        super(expression, zone);
        this.fixedZone = zone;
        this.explicit = explicit;
    }

    static ScheduledCronTrigger create(String expression, @Nullable ZoneId explicitZone) {
        return explicitZone == null
                ? new ScheduledCronTrigger(expression, ZoneId.systemDefault(), false)
                : new ScheduledCronTrigger(expression, explicitZone, true);
    }

    ScheduledCronTrigger withExpression(String expression) {
        return new ScheduledCronTrigger(expression, fixedZone, explicit);
    }

    boolean isTimeZoneExplicit() {
        return explicit;
    }

    String timeZone() {
        return fixedZone.getId();
    }
}
