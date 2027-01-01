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
import { Button } from "antd";
import { useTranslation } from "react-i18next";

import { StyledTag } from "@/components";
import { roleOptions } from "@/helpers";
import type { IRoleProfile, IUser } from "@/models";

import { ProfileCard } from "../ProfileCard";

import styles from "./styles.module.css";

interface IProps {
    /**
     * User whose roles are shown
     */
    user: IUser;

    /**
     * Roles from the roles feed. Null until the feed has loaded.
     */
    roles: IRoleProfile[] | null;

    /**
     * Opens the change-roles dialog
     */
    onChangeRoles: () => void;
}

export const ProfileRoles = ({ user, roles, onChangeRoles }: IProps) => {
    const { t } = useTranslation();
    const held = new Set(user.roles.map((role) => role.id));
    const heldRoles = roleOptions(roles ?? [], user.roles).filter((role) => held.has(role.id));

    return (
        <ProfileCard
            title={t("Users.roles")}
            extra={
                <Button type="link" className={styles.ChangeRoles} disabled={roles === null} onClick={onChangeRoles}>
                    {t("Users.Profile.changeRoles")}
                </Button>
            }
        >
            {heldRoles.map((role) => (
                <div key={role.id} className={styles.Role}>
                    <StyledTag>{role.name}</StyledTag>
                    {role.description && <p>{role.description}</p>}
                </div>
            ))}
        </ProfileCard>
    );
};
