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
import { type IJpaEntities, StatefulRequest } from "@/models";
import { getEntitiesMap } from "@/services";

import { EntityBrowser } from "./EntityBrowser";

interface IProps {
    /** The instance whose JPA mappings are displayed. */
    instanceId: string;
}

export const EntitiesMapContent = ({ instanceId }: IProps) => {
    const [entitiesMap, setEntitiesMap] = useState(StatefulRequest.loading<IJpaEntities>());

    useEffect(() => {
        fetchData(setEntitiesMap, () => getEntitiesMap(instanceId));
    }, [instanceId]);

    if (entitiesMap.loading) {
        return <Loader />;
    }

    const entities = entitiesMap.response?.entities ?? [];
    if (entitiesMap.error || entities.length === 0) {
        return <EmptyHandler isEmpty />;
    }

    return <EntityBrowser entities={entities} />;
};
