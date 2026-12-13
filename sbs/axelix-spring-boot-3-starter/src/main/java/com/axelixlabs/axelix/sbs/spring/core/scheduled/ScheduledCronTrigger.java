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

import java.lang.reflect.Field;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Objects;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import org.springframework.scheduling.TriggerContext;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.util.ReflectionUtils;

/** A cron trigger that exposes the zone used to evaluate its expression. */
final class ScheduledCronTrigger extends CronTrigger {

    private final boolean explicit;
    private final @Nullable ZoneId fixedZone;
    private volatile @Nullable ZoneId schedulerZone;

    ScheduledCronTrigger(String expression, ZoneId zone, boolean explicit) {
        super(expression, zone);
        this.fixedZone = zone;
        this.explicit = explicit;
    }

    private ScheduledCronTrigger(String expression) {
        super(expression);
        this.explicit = false;
        // Spring 6.0 captures the JVM default in CronTrigger. Later versions can use the scheduler clock.
        Field field = Objects.requireNonNull(ReflectionUtils.findField(CronTrigger.class, "zoneId"));
        ReflectionUtils.makeAccessible(field);
        this.fixedZone = (ZoneId) ReflectionUtils.getField(field, this);
    }

    @Override
    public @Nullable Instant nextExecution(TriggerContext context) {
        if (fixedZone == null) {
            schedulerZone = context.getClock().getZone();
        }
        return super.nextExecution(context);
    }

    static ScheduledCronTrigger create(String expression, @Nullable ZoneId explicitZone) {
        return explicitZone == null
                ? new ScheduledCronTrigger(expression)
                : new ScheduledCronTrigger(expression, explicitZone, true);
    }

    ScheduledCronTrigger withExpression(String expression) {
        return fixedZone == null
                ? new ScheduledCronTrigger(expression)
                : new ScheduledCronTrigger(expression, fixedZone, explicit);
    }

    boolean isTimeZoneExplicit() {
        return explicit;
    }

    String timeZone(Supplier<ZoneId> schedulerClockZone) {
        ZoneId effective = fixedZone != null ? fixedZone : schedulerZone;
        return (effective != null ? effective : schedulerClockZone.get()).getId();
    }
}
