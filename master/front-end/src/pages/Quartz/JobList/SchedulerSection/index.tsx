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
import { Select } from "antd";
import { useTranslation } from "react-i18next";

import { StyledTag } from "@/components";
import { formatQuartzExecutionTime, getSimpleClassName } from "@/helpers";
import type { IQuartzScheduler } from "@/models";

import { BooleanTag } from "../../BooleanTag";
import shared from "../../shared.module.css";

import { SchedulerStatusTag } from "./SchedulerStatusTag";
import styles from "./styles.module.css";

interface IProps {
    schedulers: IQuartzScheduler[];
    selectedScheduler: IQuartzScheduler;
    onSchedulerChange: (schedulerName: string) => void;
}

export const SchedulerSection = ({ schedulers, selectedScheduler, onSchedulerChange }: IProps) => {
    const { t, i18n } = useTranslation();

    const details = [
        { label: t("Quartz.version"), value: selectedScheduler.version },
        { label: t("Quartz.schedulerClass"), value: getSimpleClassName(selectedScheduler.schedulerClassName) },
        { label: t("Quartz.instanceId"), value: selectedScheduler.schedulerInstanceId },
        { label: t("Quartz.jobStore"), value: getSimpleClassName(selectedScheduler.jobStoreClassName) },
        {
            label: t("Quartz.supportsPersistence"),
            value: <BooleanTag value={selectedScheduler.jobStoreSupportsPersistence} />,
        },
        { label: t("Quartz.clustered"), value: <BooleanTag value={selectedScheduler.jobStoreClustered} /> },
        { label: t("Quartz.remote"), value: <BooleanTag value={selectedScheduler.schedulerRemote} /> },
        { label: t("Quartz.inStandbyMode"), value: <BooleanTag value={selectedScheduler.inStandbyMode} /> },
        { label: t("Quartz.shutDown"), value: <BooleanTag value={selectedScheduler.shutdown} /> },
        {
            label: t("Quartz.startedAtLabel"),
            value: selectedScheduler.startedAt
                ? formatQuartzExecutionTime(selectedScheduler.startedAt, i18n.language)
                : "—",
        },
        {
            label: t("Quartz.jobsExecuted"),
            value: selectedScheduler.numberOfJobsExecuted.toLocaleString(i18n.language),
        },
        {
            label: t("Quartz.threadPool"),
            value: `${getSimpleClassName(selectedScheduler.threadPoolClassName)} · ${selectedScheduler.threadPoolSize}`,
        },
    ];

    return (
        <div className={styles.MainWrapper}>
            <div className={styles.SchedulerRow}>
                <Select
                    className={styles.Select}
                    variant="filled"
                    value={selectedScheduler.schedulerName}
                    onChange={onSchedulerChange}
                    aria-label={t("Quartz.scheduler")}
                    optionLabelProp="name"
                    popupMatchSelectWidth={false}
                    options={schedulers.map((scheduler) => ({
                        value: scheduler.schedulerName,
                        name: scheduler.schedulerName,
                        label: (
                            <span className={styles.Option}>
                                <span className={styles.OptionName}>{scheduler.schedulerName}</span>
                                <SchedulerStatusTag scheduler={scheduler} />
                            </span>
                        ),
                    }))}
                />
                <SchedulerStatusTag scheduler={selectedScheduler} />
            </div>

            <details className={styles.Details}>
                <summary className={styles.Summary}>
                    <span className={styles.SummaryTitle}>{t("Quartz.details")}</span>
                    <span className={styles.TagsPanel}>
                        <span className={styles.SummaryTags}>
                            <StyledTag className={shared.Chip}>
                                {getSimpleClassName(selectedScheduler.jobStoreClassName)}
                            </StyledTag>
                            {selectedScheduler.jobStoreClustered && (
                                <StyledTag className={shared.Chip}>{t("Quartz.clustered")}</StyledTag>
                            )}
                        </span>
                    </span>
                </summary>

                <div className={styles.DetailsContent}>
                    <dl className={styles.DetailsList}>
                        {details.map(({ label, value }) => (
                            <div key={label} className={styles.DetailsRow}>
                                <dt className={styles.DetailsLabel}>{label}</dt>
                                <dd className={styles.DetailsValue}>{value}</dd>
                            </div>
                        ))}
                    </dl>
                </div>
            </details>
        </div>
    );
};
