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
import java.util.TimeZone;

import org.jspecify.annotations.Nullable;

/**
 * Tracks the zone of one annotation while Spring resolves its attributes and registers its task.
 */
final class ScheduledAnnotationZone {

    /**
     * The original value of the cron's timeZone attribute. It may contain SPEL or placeholders like '${}'. Cannot be null, since
     * annotation attribute cannot be null.
     */
    private final String attribute;

    /**
     * The already resolved value of the timeZone attribute, with SPEL and value placeholders already resolved. Might be null therefore, since might
     * get ersolved into 'null'.
     */
    private @Nullable String resolved;

    ScheduledAnnotationZone(String attribute) {
        this.attribute = attribute;
        this.resolved = attribute;
    }

    void onValueResolved(String value, @Nullable String resolved) {
        /*
         We need this 'if' check, since this callback can potentially be called for any resolved attribute of the @Scheduled annotation,
         e.g. the 'cron' attribute itself. So we have to guard that the provided resolved value is actually for the timeZone attribute.
         */
        if (attribute.equals(value)) {
            this.resolved = resolved;
        }
    }

    @Nullable
    ZoneId explicitZone() {
        return resolved == null || resolved.isBlank()
                ? null
                : TimeZone.getTimeZone(resolved).toZoneId();
    }
}
