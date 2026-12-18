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
import { Menu } from "antd";
import { useContext } from "react";
import { useTranslation } from "react-i18next";
import { Link, useLocation } from "react-router";

import { ShieldIcon, UpgradeIcon, UsersIcon } from "@/assets";
import { ConsoleExtensionsContext } from "@/extensions";
import { useAppSelector, useAuthority } from "@/hooks";
import { EAuthorities, type TMenuItem } from "@/models";

const UPGRADES_PATH = "/administration/upgrades";
const USERS_PATH = "/administration/users";
const ROLES_PATH = "/administration/roles";

export const AdministrationSiderMenu = () => {
    const { t } = useTranslation();
    const { pathname } = useLocation();
    const hasUsersViewAccess = useAuthority(EAuthorities.USERS_VIEW);
    const authorities = useAppSelector((state) => state.authorities);
    const { administrationPages = [] } = useContext(ConsoleExtensionsContext);

    const items: TMenuItem[] = [
        {
            key: UPGRADES_PATH,
            icon: <UpgradeIcon width={16} height={16} aria-hidden="true" />,
            label: <Link to={UPGRADES_PATH}>{t("Administration.Sider.upgrades")}</Link>,
        },
    ];

    if (hasUsersViewAccess) {
        items.push(
            {
                key: USERS_PATH,
                icon: <UsersIcon width={16} height={16} />,
                label: <Link to={USERS_PATH}>{t("Header.users")}</Link>,
            },
            {
                key: ROLES_PATH,
                icon: <ShieldIcon width={16} height={16} />,
                label: <Link to={ROLES_PATH}>{t("Header.roles")}</Link>,
            },
        );
    }

    for (const { path, labelKey, icon, authority } of administrationPages) {
        if (authority && !authorities.includes(authority)) {
            continue;
        }

        const pagePath = `/administration/${path}`;
        items.push({
            key: pagePath,
            icon,
            label: <Link to={pagePath}>{t(labelKey)}</Link>,
        });
    }

    // The user profile page (/administration/users/:userId) still belongs to the "Users" entry
    const selectedKeys = items.map((item) => item!.key as string).filter((key) => pathname.startsWith(key));

    return <Menu selectedKeys={selectedKeys} mode="inline" items={items} />;
};
