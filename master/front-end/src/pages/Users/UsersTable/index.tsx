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
import { Checkbox, Pagination } from "antd";
import { useState } from "react";
import { useTranslation } from "react-i18next";

import { EmptyHandler } from "@/components";
import type { IUser } from "@/models";

import { SelectionBar } from "./SelectionBar";
import { UserRow } from "./UserRow";
import styles from "./styles.module.css";

interface IProps {
    /**
     * Users shown on the current page
     */
    users: IUser[];

    /**
     * Number of users matching the search and filters, across all pages
     */
    total: number;

    /**
     * Current page, starting from 1
     */
    page: number;

    /**
     * Number of users per page
     */
    pageSize: number;

    /**
     * Called when the page changes
     */
    onPageChange: (page: number) => void;

    /**
     * Called when the selected users should be suspended
     */
    onSuspend?: (users: IUser[]) => void;

    /**
     * Called when the selected users should be deleted
     */
    onDelete?: (users: IUser[]) => void;
}

export const UsersTable = ({ users, total, page, pageSize, onPageChange, onSuspend, onDelete }: IProps) => {
    const { t } = useTranslation();

    const [selected, setSelected] = useState(new Map<string, IUser>());
    const selectedOnPage = users.filter((user) => selected.has(user.id)).length;
    const allOnPageSelected = users.length > 0 && selectedOnPage === users.length;
    const pageStart = (page - 1) * pageSize;

    const toggleUsers = (rows: IUser[], remove: boolean): void => {
        const next = new Map(selected);
        rows.forEach((user) => (remove ? next.delete(user.id) : next.set(user.id, user)));
        setSelected(next);
    };

    return (
        <>
            <div className={styles.Table}>
                {selected.size > 0 && (
                    <SelectionBar
                        selectedUsers={Array.from(selected.values())}
                        onSuspend={onSuspend}
                        onDelete={onDelete}
                        onClear={() => setSelected(new Map())}
                    />
                )}

                <div className={`TextCaps ${styles.Grid} ${styles.TableHeader}`}>
                    <Checkbox
                        checked={allOnPageSelected}
                        indeterminate={selectedOnPage > 0 && !allOnPageSelected}
                        onChange={() => toggleUsers(users, allOnPageSelected)}
                        aria-label={t("Users.selectAll")}
                    />
                    <div>{t("Users.user")}</div>
                    <div>{t("username")}</div>
                    <div>{t("Users.status")}</div>
                    <div>{t("Users.roles")}</div>
                    <div>{t("Users.origin")}</div>
                    <div>{t("Users.lastActivity")}</div>
                </div>

                <EmptyHandler isEmpty={users.length === 0}>
                    {users.map((user) => (
                        <UserRow
                            key={user.id}
                            user={user}
                            selected={selected.has(user.id)}
                            onToggle={() => toggleUsers([user], selected.has(user.id))}
                        />
                    ))}
                </EmptyHandler>

                <div className={`TextUltraSmall ${styles.Footer}`}>
                    <span>
                        {t("Users.rangeOf", {
                            from: users.length ? pageStart + 1 : 0,
                            to: users.length ? pageStart + users.length : 0,
                            total,
                        })}
                    </span>
                    <Pagination
                        size="small"
                        current={page}
                        pageSize={pageSize}
                        total={total}
                        showSizeChanger={false}
                        onChange={onPageChange}
                    />
                </div>
            </div>
        </>
    );
};
