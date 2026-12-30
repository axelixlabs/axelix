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
 * The kind of a Spring Batch job, derived from its implementation class.
 */
export enum ESpringBatchJobType {
    SIMPLE = "SIMPLE",
    FLOW = "FLOW",
    OTHER = "OTHER",
}

/**
 * The kind of work a Spring Batch step does.
 */
export enum ESpringBatchStepType {
    CHUNK = "CHUNK",
    TASKLET = "TASKLET",
}

/**
 * The status of a job or step execution, named after the Spring Batch BatchStatus constants.
 */
export enum ESpringBatchStatus {
    COMPLETED = "COMPLETED",
    STARTING = "STARTING",
    STARTED = "STARTED",
    STOPPING = "STOPPING",
    STOPPED = "STOPPED",
    FAILED = "FAILED",
    ABANDONED = "ABANDONED",
    UNKNOWN = "UNKNOWN",
}

/**
 * How a Spring Batch job execution was launched.
 */
export enum ESpringBatchLaunchType {
    MANUAL = "MANUAL",
    EXECUTE = "EXECUTE",
}

/**
 * The simple name of the Java type of a job parameter.
 */
export enum ESpringBatchParameterType {
    STRING = "String",
    LONG = "Long",
    DOUBLE = "Double",
    BOOLEAN = "Boolean",
    LOCAL_DATE = "LocalDate",
    LOCAL_DATE_TIME = "LocalDateTime",
}
