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
import { apiFetch } from "@/api";
import type {
    IQuartzJob,
    IQuartzJobActionRequestBody,
    IQuartzJobHistoryResponseBody,
    IQuartzJobsResponseBody,
    IQuartzSchedulersResponseBody,
    IQuartzTriggerActionRequestBody,
} from "@/models";

export const getQuartzSchedulers = (instanceId: string) => {
    return apiFetch.get<IQuartzSchedulersResponseBody>(`quartz/${instanceId}`);
};

export const getQuartzJobs = (instanceId: string, schedulerName: string) => {
    return apiFetch.post<IQuartzJobsResponseBody>(`quartz/${instanceId}/jobs`, {
        schedulerName: schedulerName,
    });
};

// The table combines multi-select filters locally over the retained history.
const FULL_HISTORY_PAGE_SIZE = 2 ** 31 - 1; // Maximum page size accepted by the Java API.

export const getQuartzJobHistory = (
    instanceId: string,
    schedulerName: string,
    { name, group }: Pick<IQuartzJob, "name" | "group">,
) => {
    return apiFetch.get<IQuartzJobHistoryResponseBody>(`quartz/${instanceId}/history`, {
        params: { schedulerName: schedulerName, jobName: name, jobGroup: group, size: FULL_HISTORY_PAGE_SIZE },
    });
};

export const executeQuartzJob = (instanceId: string, body: IQuartzJobActionRequestBody) => {
    return apiFetch.post(`quartz/${instanceId}/execute`, body);
};

export const pauseQuartzJob = (instanceId: string, body: IQuartzJobActionRequestBody) => {
    return apiFetch.post(`quartz/${instanceId}/pauseJob`, body);
};

export const resumeQuartzJob = (instanceId: string, body: IQuartzJobActionRequestBody) => {
    return apiFetch.post(`quartz/${instanceId}/resumeJob`, body);
};

export const pauseQuartzTrigger = (instanceId: string, body: IQuartzTriggerActionRequestBody) => {
    return apiFetch.post(`quartz/${instanceId}/pauseTrigger`, body);
};

export const resumeQuartzTrigger = (instanceId: string, body: IQuartzTriggerActionRequestBody) => {
    return apiFetch.post(`quartz/${instanceId}/resumeTrigger`, body);
};

export const validateQuartzCronExpression = (instanceId: string, cronExpression: string) => {
    return apiFetch.post<{ valid: boolean }>(`quartz/${instanceId}/validateCronExpression`, {
        cronExpression: cronExpression,
    });
};

export const deleteQuartzJobHistory = (
    instanceId: string,
    schedulerName: string,
    { name, group }: Pick<IQuartzJob, "name" | "group">,
) => {
    return apiFetch.delete(`quartz/${instanceId}/history`, {
        params: { schedulerName: schedulerName, jobName: name, jobGroup: group },
    });
};

export const modifyQuartzCronExpression = (
    instanceId: string,
    trigger: IQuartzTriggerActionRequestBody,
    cronExpression: string,
) => apiFetch.post(`quartz/${instanceId}/modify/cron-expression`, { ...trigger, cronExpression: cronExpression });

export const modifyQuartzInterval = (
    instanceId: string,
    trigger: IQuartzTriggerActionRequestBody,
    intervalMillis: number,
) => apiFetch.post(`quartz/${instanceId}/modify/interval`, { ...trigger, intervalMillis: intervalMillis });
