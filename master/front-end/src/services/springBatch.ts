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
import type { AxiosAdapter } from "axios";

import { apiFetch } from "@/api";
import type {
    ISpringBatchJobHistoryResponseBody,
    ISpringBatchJobsResponseBody,
    ISpringBatchLaunchRequestBody,
    ISpringBatchStopRequestBody,
} from "@/models";

import {
    deleteMockJobHistory,
    getMockJobHistory,
    getMockJobs,
    launchMockJob,
    stopMockExecution,
} from "./springBatchMock";

const mockAdapter =
    (getData: () => unknown): AxiosAdapter =>
    (config) =>
        Promise.resolve({ data: getData(), status: 200, statusText: "OK", headers: {}, config: config });

export const getSpringBatchJobs = (instanceId: string) => {
    return apiFetch.get<ISpringBatchJobsResponseBody>(`spring-batch/${instanceId}`, {
        adapter: mockAdapter(getMockJobs),
    });
};

export const getSpringBatchJobHistory = (instanceId: string, beanName: string) => {
    return apiFetch.get<ISpringBatchJobHistoryResponseBody>(`spring-batch/${instanceId}/history`, {
        params: { beanName: beanName },
        adapter: mockAdapter(() => getMockJobHistory(beanName)),
    });
};

export const deleteSpringBatchJobHistory = (instanceId: string, beanName: string) => {
    return apiFetch.delete(`spring-batch/${instanceId}/history`, {
        params: { beanName: beanName },
        adapter: mockAdapter(() => deleteMockJobHistory(beanName)),
    });
};

export const launchSpringBatchJob = (instanceId: string, body: ISpringBatchLaunchRequestBody) => {
    return apiFetch.post(`spring-batch/${instanceId}/launch`, body, {
        adapter: mockAdapter(() => launchMockJob(body)),
    });
};

export const stopSpringBatchExecution = (instanceId: string, body: ISpringBatchStopRequestBody) => {
    return apiFetch.post(`spring-batch/${instanceId}/stop`, body, {
        adapter: mockAdapter(() => stopMockExecution(body.executionId)),
    });
};
