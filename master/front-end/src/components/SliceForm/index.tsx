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
import { ArrowRightOutlined, CloseOutlined, FilterOutlined } from "@ant-design/icons";

import { Button } from "antd";
import { type CSSProperties, Fragment, type ReactNode } from "react";
import { useTranslation } from "react-i18next";

import styles from "./styles.module.css";

interface ISliceFormSection {
    key: string;
    caption?: string;
    content: ReactNode;
}

interface IProps {
    title: string;
    description: string;
    sections: ISliceFormSection[];
    style?: CSSProperties;
    onApply: () => void;
    onClear: () => void;
    onClose: () => void;
}

export const SliceForm = ({ title, description, sections, style, onApply, onClear, onClose }: IProps) => {
    const { t } = useTranslation();

    return (
        <>
            <div className={styles.MainWrapper} style={style}>
                <div className={styles.Header}>
                    <span className={styles.HeaderIcon}>
                        <FilterOutlined />
                    </span>
                    <div className={styles.HeaderText}>
                        <span className={`TextSmall ${styles.Title}`}>{title}</span>
                        <span className={`TextUltraSmall ${styles.Description}`}>{description}</span>
                    </div>
                    <Button
                        type="text"
                        icon={<CloseOutlined />}
                        aria-label={t("SliceFilter.close")}
                        onClick={onClose}
                    />
                </div>

                <div className={styles.Body}>
                    {sections.map(({ key, caption, content }, index) => (
                        <Fragment key={key}>
                            {index > 0 && (
                                <div className={styles.Divider} aria-hidden="true">
                                    <span className={styles.DividerLabel}>{t("SliceFilter.and")}</span>
                                </div>
                            )}
                            {caption ? (
                                <div className={styles.Field}>
                                    <span className={`TextUltraSmall ${styles.Caption}`}>{caption}</span>
                                    {content}
                                </div>
                            ) : (
                                content
                            )}
                        </Fragment>
                    ))}
                </div>

                <div className={styles.Footer}>
                    <Button type="link" className={styles.Clear} onClick={onClear}>
                        {t("SliceFilter.clear")}
                    </Button>
                    <Button
                        type="primary"
                        icon={<ArrowRightOutlined />}
                        iconPlacement="end"
                        onClick={() => {
                            onApply();
                            onClose();
                        }}
                    >
                        {t("SliceFilter.show")}
                    </Button>
                </div>
            </div>
        </>
    );
};
