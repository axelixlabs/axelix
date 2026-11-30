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
import { ArrowUpOutlined, SafetyOutlined } from "@ant-design/icons";

import { useTranslation } from "react-i18next";

import heroDevsLogo from "@/assets/images/herodevs-logo.png";

import styles from "./styles.module.css";

interface IProps {
    count: number;
    onShowAffected: () => void;
}

export const VendorRecommendation = ({ count, onShowAffected }: IProps) => {
    const { t } = useTranslation("translation", { keyPrefix: "Dashboard.SpringPortfolio.recommendation" });

    return (
        <section className={styles.Card} aria-labelledby="vendor-recommendation">
            <div className={styles.Copy}>
                <span className={styles.Label}>
                    <SafetyOutlined /> {t("label")}
                </span>
                <h2 id="vendor-recommendation">{t("title", { count })}</h2>
                <p>
                    {t("description")}{" "}
                    <a href="#portfolio-applications" onClick={onShowAffected}>
                        {t("showAffected")}
                    </a>
                </p>
            </div>
            <a
                className={styles.Vendor}
                href="https://www.herodevs.com/support/spring-nes"
                target="_blank"
                rel="noreferrer"
            >
                <img src={heroDevsLogo} className={styles.Logo} width="116" height="30" alt="HeroDevs" />
                <ArrowUpOutlined rotate={45} />
            </a>
        </section>
    );
};
