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

import { EmptyHandler, Loader } from "@/components";
import { fetchData } from "@/helpers";
import { type IUsersFeed, type IUsersFilters, StatefulRequest } from "@/models";
import { getUsers } from "@/services";

import { UsersFirstSection } from "./UsersFirstSection";
import { UsersTable } from "./UsersTable";

const Users = () => {
    const [usersData, setUsersData] = useState(StatefulRequest.loading<IUsersFeed>());
    const [search, setSearch] = useState("");
    const [page, setPage] = useState(1);
    const [revision, setRevision] = useState(0);
    const [filters, setFilters] = useState<IUsersFilters>({
        statuses: [],
        roleIds: [],
        userOrigins: [],
    });

    useEffect(() => {
        let stale = false;
        fetchData<IUsersFeed>(
            (update) => !stale && setUsersData(update),
            () => getUsers(page - 1, search, filters),
        );
        return () => {
            stale = true;
        };
    }, [page, search, filters, revision]);

    if (usersData.loading) {
        return <Loader />;
    }

    if (usersData.error) {
        return <EmptyHandler isEmpty />;
    }

    const { users, metrics, totalMatchingCount, page: currentPage, size } = usersData.response!;

    return (
        <>
            <UsersFirstSection
                metrics={metrics}
                filters={filters}
                setFilters={(value) => {
                    setPage(1);
                    setFilters(value);
                }}
                setSearch={(value) => {
                    setPage(1);
                    setSearch(value);
                }}
                fetchUsers={() => setRevision((value) => value + 1)}
            />
            <UsersTable
                users={users}
                total={totalMatchingCount}
                page={currentPage + 1}
                pageSize={size}
                onPageChange={setPage}
            />
        </>
    );
};

export default Users;
