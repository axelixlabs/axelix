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
import { useTranslation } from "react-i18next";
import { useParams } from "react-router";

import { Loader } from "@/components";
import { fetchData, formatQuartzFireTime, getMisfireInstructionName } from "@/helpers";
import { type IQuartzTrigger, type IQuartzTriggerPauseResponseBody, StatefulRequest } from "@/models";
import { getQuartzTriggerPause } from "@/services";

import styles from "./styles.module.css";

interface IProps {
    schedulerName: string;
    trigger: IQuartzTrigger;
}

export const ResumeTriggerContent = ({ schedulerName, trigger }: IProps) => {
    const { t, i18n } = useTranslation();
    const { instanceId } = useParams();

    const [pause, setPause] = useState(StatefulRequest.loading<IQuartzTriggerPauseResponseBody>());

    useEffect(() => {
        fetchData(setPause, () => getQuartzTriggerPause(instanceId!, schedulerName, trigger));
    }, []);

    if (pause.loading) {
        return <Loader />;
    }

    return (
        <div className={styles.Content}>
            <span className={styles.TriggerName}>{trigger.name}</span>
            {pause.response && (
                <div className={styles.Notice}>
                    <span>
                        {t("Quartz.pausedSince", {
                            time: formatQuartzFireTime(pause.response.pausedAt, i18n.language),
                            count: pause.response.missedFires,
                        })}
                    </span>
                    <span>
                        {t("Quartz.misfireOnResume", {
                            policy: getMisfireInstructionName(trigger.misfirePolicy),
                            time: formatQuartzFireTime(trigger.nextFireTime, i18n.language),
                        })}
                    </span>
                </div>
            )}
        </div>
    );
};
