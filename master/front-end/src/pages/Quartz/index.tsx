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
import { useEffect, useState } from "react";
import { useParams } from "react-router";

import { EmptyHandler, Loader } from "@/components";
import { fetchData } from "@/helpers";
import { type IQuartzSchedulersResponseBody, StatefulRequest } from "@/models";
import { getQuartzSchedulers } from "@/services";

import { SchedulerJobs } from "./SchedulerJobs";

const Quartz = () => {
    const { instanceId } = useParams();

    const [schedulers, setSchedulers] = useState(StatefulRequest.loading<IQuartzSchedulersResponseBody>());
    const [selectedSchedulerName, setSelectedSchedulerName] = useState<string>();

    useEffect(() => {
        fetchData(setSchedulers, () => getQuartzSchedulers(instanceId!));
    }, []);

    if (schedulers.loading) {
        return <Loader />;
    }

    if (schedulers.error) {
        return <EmptyHandler isEmpty />;
    }

    const schedulersList = schedulers.response!.schedulers;
    const selectedScheduler =
        schedulersList.find(({ schedulerName }) => schedulerName === selectedSchedulerName) ?? schedulersList[0];

    return (
        <EmptyHandler isEmpty={!selectedScheduler}>
            {selectedScheduler && (
                <SchedulerJobs
                    key={selectedScheduler.schedulerName}
                    schedulers={schedulersList}
                    selectedScheduler={selectedScheduler}
                    onSchedulerChange={setSelectedSchedulerName}
                />
            )}
        </EmptyHandler>
    );
};

export default Quartz;
