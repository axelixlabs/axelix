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
import { CloseOutlined, PlusOutlined } from "@ant-design/icons";

import { Button, Checkbox, Input, Select } from "antd";
import { useTranslation } from "react-i18next";

import { ESpringBatchParameterType, type ISpringBatchJobParameter } from "@/models";

import styles from "./styles.module.css";

interface IProps {
    parameters: ISpringBatchJobParameter[];
    onChange: (parameters: ISpringBatchJobParameter[]) => void;
}

const EMPTY_PARAMETER: ISpringBatchJobParameter = {
    name: "",
    type: ESpringBatchParameterType.STRING,
    value: "",
    identifying: false,
};

const TYPE_OPTIONS = Object.values(ESpringBatchParameterType).map((type) => ({ value: type, label: type }));

export const ParametersTable = ({ parameters, onChange }: IProps) => {
    const { t } = useTranslation();

    const names = parameters.map(({ name }) => name.trim());

    const updateParameter = (index: number, changes: Partial<ISpringBatchJobParameter>): void =>
        onChange(parameters.map((parameter, i) => (i === index ? { ...parameter, ...changes } : parameter)));

    return (
        <div>
            <div className={styles.Table}>
                <div className={`TextCaps ${styles.Row} ${styles.HeaderRow}`}>
                    <span>{t("SpringBatch.key")}</span>
                    <span>{t("SpringBatch.type")}</span>
                    <span>{t("SpringBatch.value")}</span>
                    <span>{t("SpringBatch.identifying")}</span>
                </div>
                {parameters.map(({ name, type, value, identifying }, index) => (
                    <div key={index} className={styles.Row}>
                        <Input
                            className={styles.Mono}
                            aria-label={t("SpringBatch.key")}
                            status={!name.trim() || names.indexOf(name.trim()) !== index ? "error" : undefined}
                            value={name}
                            onChange={(event) => updateParameter(index, { name: event.target.value })}
                        />
                        <Select
                            aria-label={t("SpringBatch.type")}
                            options={TYPE_OPTIONS}
                            value={type}
                            onChange={(newType) => updateParameter(index, { type: newType })}
                        />
                        <Input
                            className={styles.Mono}
                            aria-label={t("SpringBatch.value")}
                            value={value}
                            onChange={(event) => updateParameter(index, { value: event.target.value })}
                        />
                        <Checkbox
                            checked={identifying}
                            onChange={(event) => updateParameter(index, { identifying: event.target.checked })}
                        >
                            {t(identifying ? "SpringBatch.yes" : "SpringBatch.no")}
                        </Checkbox>
                        <Button
                            type="text"
                            icon={<CloseOutlined />}
                            aria-label={t("SpringBatch.removeParameter", { name: name })}
                            onClick={() => onChange(parameters.filter((_, i) => i !== index))}
                        />
                    </div>
                ))}
            </div>
            <Button
                type="link"
                className={styles.AddButton}
                icon={<PlusOutlined />}
                onClick={() => onChange([...parameters, EMPTY_PARAMETER])}
            >
                {t("SpringBatch.addParameter")}
            </Button>
        </div>
    );
};
