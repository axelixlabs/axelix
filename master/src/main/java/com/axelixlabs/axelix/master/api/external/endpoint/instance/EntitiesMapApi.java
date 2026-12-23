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
package com.axelixlabs.axelix.master.api.external.endpoint.instance;

import java.util.Optional;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import com.axelixlabs.axelix.common.contract.metadata.JpaEntities;
import com.axelixlabs.axelix.common.contract.metadata.PersistenceInsights;
import com.axelixlabs.axelix.master.api.external.ApiPaths;
import com.axelixlabs.axelix.master.api.external.ExternalApiRestController;
import com.axelixlabs.axelix.master.api.external.response.EntitiesMapResponse;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.exception.InstanceNotFoundException;
import com.axelixlabs.axelix.master.service.convert.response.Converter;
import com.axelixlabs.axelix.master.service.state.DatabaseHistoricalApplicationSnapshotService;

/**
 * The JPA entity mappings reported for an instance.
 */
@ExternalApiRestController
public class EntitiesMapApi {

    private final DatabaseHistoricalApplicationSnapshotService historicalApplicationSnapshotService;
    private final Converter<JpaEntities, EntitiesMapResponse> converter;

    public EntitiesMapApi(
            DatabaseHistoricalApplicationSnapshotService historicalApplicationSnapshotService,
            Converter<JpaEntities, EntitiesMapResponse> converter) {
        this.historicalApplicationSnapshotService = historicalApplicationSnapshotService;
        this.converter = converter;
    }

    @GetMapping(path = ApiPaths.EntitiesMapApi.INSTANCE_ID, produces = MediaType.APPLICATION_JSON_VALUE)
    public EntitiesMapResponse getEntitiesMap(@PathVariable("instanceId") String instanceId) {
        InstanceId id = InstanceId.of(instanceId);

        PersistenceInsights insights = Optional.ofNullable(
                        historicalApplicationSnapshotService.getLatestPersistenceInsights(id))
                .orElseThrow(() -> new InstanceNotFoundException(id));
        JpaEntities entities = insights.getEntitiesMap();
        return converter.convertNonNull(entities == null ? new JpaEntities() : entities);
    }
}
