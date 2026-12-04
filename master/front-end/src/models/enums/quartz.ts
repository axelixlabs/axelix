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

/**
 * The kind of a Quartz trigger.
 */
export enum EQuartzTriggerType {
    CRON = "CRON",
    SIMPLE = "SIMPLE",
    CALENDAR_INTERVAL = "CALENDAR_INTERVAL",
    DAILY_TIME_INTERVAL = "DAILY_TIME_INTERVAL",
    CUSTOM = "CUSTOM",
}

/**
 * The state of a Quartz trigger, named after the Quartz TriggerState constants.
 */
export enum EQuartzTriggerState {
    NONE = "NONE",
    NORMAL = "NORMAL",
    PAUSED = "PAUSED",
    COMPLETE = "COMPLETE",
    ERROR = "ERROR",
    BLOCKED = "BLOCKED",
}

/**
 * A standard Quartz misfire policy, or UNKNOWN for an unsupported policy.
 */
export enum EQuartzMisfirePolicy {
    IGNORE_MISFIRES = "IGNORE_MISFIRES",
    SMART_POLICY = "SMART_POLICY",
    FIRE_NOW = "FIRE_NOW",
    FIRE_ONCE_NOW = "FIRE_ONCE_NOW",
    DO_NOTHING = "DO_NOTHING",
    RESCHEDULE_NOW_WITH_EXISTING_REPEAT_COUNT = "RESCHEDULE_NOW_WITH_EXISTING_REPEAT_COUNT",
    RESCHEDULE_NOW_WITH_REMAINING_REPEAT_COUNT = "RESCHEDULE_NOW_WITH_REMAINING_REPEAT_COUNT",
    RESCHEDULE_NEXT_WITH_EXISTING_COUNT = "RESCHEDULE_NEXT_WITH_EXISTING_COUNT",
    RESCHEDULE_NEXT_WITH_REMAINING_COUNT = "RESCHEDULE_NEXT_WITH_REMAINING_COUNT",
    UNKNOWN = "UNKNOWN",
}

/**
 * How a Quartz job execution was launched.
 */
export enum EQuartzLaunchType {
    SCHEDULED = "SCHEDULED",
    MANUAL = "MANUAL",
    RECOVERY = "RECOVERY",
    RETRY = "RETRY",
    UNKNOWN = "UNKNOWN",
}
