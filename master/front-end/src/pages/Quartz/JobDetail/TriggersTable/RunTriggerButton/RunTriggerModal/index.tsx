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
import { App, Input, Modal } from "antd";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import { useParams } from "react-router";

import { RunIcon } from "@/assets";
import { isQuartzParameterValueValid } from "@/helpers";
import type { IQuartzJob, IQuartzTrigger } from "@/models";
import { executeQuartzTrigger } from "@/services";

import styles from "./styles.module.css";

interface IProps {
    schedulerName: string;
    trigger: IQuartzTrigger;
    job: IQuartzJob;
    clustered: boolean;
    onChange: () => Promise<void>;
    onClose: () => void;
}

export const RunTriggerModal = ({ schedulerName, trigger, job, clustered, onChange, onClose }: IProps) => {
    const { t } = useTranslation();
    const { instanceId } = useParams();
    const { message } = App.useApp();
    const parameters = trigger.parameters ?? [];
    const hasParameters = parameters.length > 0;
    const [edits, setEdits] = useState(new Map<string, string>());
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");

    const overrides = parameters.filter(
        ({ name, value, editable }) => editable && edits.has(name) && edits.get(name) !== value,
    );
    const invalidNames = new Set(
        overrides
            .filter(({ name, className }) => !isQuartzParameterValueValid(className, edits.get(name)!))
            .map(({ name }) => name),
    );

    const run = async () => {
        if (invalidNames.size > 0) {
            return;
        }
        const body = {
            schedulerName,
            triggerName: trigger.name,
            triggerGroup: trigger.group,
            parameters: Object.fromEntries(overrides.map(({ name }) => [name, edits.get(name)!])),
        };

        setLoading(true);
        setError("");
        try {
            await executeQuartzTrigger(instanceId!, body);
        } catch {
            setError(t("unknownError"));
            return;
        } finally {
            setLoading(false);
        }
        message.success(t("Quartz.jobRunRequested"));
        onClose();
        await onChange();
    };

    const clusterNote = clustered && (
        <div className={styles.ClusterNote}>
            <b>{t("Quartz.clusteredScheduler")}</b>{" "}
            {t(
                job.concurrentExecutionDisallowed
                    ? "Quartz.clusteredRunConcurrencyOff"
                    : "Quartz.clusteredRunConcurrencyOn",
            )}
        </div>
    );

    return (
        <Modal
            open
            centered
            width={hasParameters ? 828 : 480}
            title={
                <>
                    {t("Quartz.runNow")} · <code>{trigger.name}</code>
                </>
            }
            classNames={
                hasParameters
                    ? { container: styles.Container, header: styles.Header, footer: styles.Footer }
                    : undefined
            }
            okText={t("Quartz.runNow")}
            okButtonProps={{ icon: <RunIcon />, disabled: invalidNames.size > 0 }}
            confirmLoading={loading}
            cancelText={t("cancel")}
            cancelButtonProps={{ disabled: loading }}
            closable={!loading}
            keyboard={!loading}
            mask={{ closable: false, blur: true }}
            onCancel={onClose}
            onOk={run}
        >
            {hasParameters ? (
                <>
                    <p className={styles.Subtitle}>{t("Quartz.runParametersHint")}</p>
                    <div className={styles.Columns}>
                        <div className={styles.Editor}>
                            <div className={styles.Fields}>
                                <span className="TextCaps">{t("Quartz.key")}</span>
                                <span className="TextCaps">{t("Quartz.value")}</span>
                                {parameters.map(({ name, value, editable, className }) => (
                                    <label key={name} className={styles.Row}>
                                        <span>{name}</span>
                                        <Input
                                            value={editable ? (edits.get(name) ?? value ?? "") : (className ?? "null")}
                                            status={invalidNames.has(name) ? "error" : undefined}
                                            aria-invalid={invalidNames.has(name)}
                                            readOnly={!editable}
                                            disabled={loading}
                                            onChange={({ target }) => {
                                                setEdits(new Map(edits).set(name, target.value));
                                                setError("");
                                            }}
                                        />
                                        {invalidNames.has(name) && (
                                            <small className={styles.FieldError}>
                                                {t("Quartz.type")} · {className}
                                            </small>
                                        )}
                                    </label>
                                ))}
                            </div>
                        </div>
                        <div className={styles.Summary}>
                            <span className="TextCaps">{t("Quartz.runParametersPreview")}</span>
                            <div className={styles.Preview}>
                                {parameters.map(({ name, value, className, editable }) => (
                                    <div key={name}>
                                        {name} = {editable ? (edits.get(name) ?? value) : (className ?? "null")}
                                        {editable && edits.has(name) && edits.get(name) !== value && (
                                            <del className={styles.StoredValue}>{value}</del>
                                        )}
                                    </div>
                                ))}
                            </div>
                            {clusterNote}
                            <p className={styles.Hint}>{t("Quartz.runParametersReadHint")}</p>
                        </div>
                    </div>
                </>
            ) : (
                <>
                    <p>{t("Quartz.runThisJobDescription", { job: job.name })}</p>
                    {clusterNote}
                </>
            )}
            {error && (
                <p className={hasParameters ? styles.EditorError : styles.Error} role="alert">
                    {error}
                </p>
            )}
        </Modal>
    );
};
