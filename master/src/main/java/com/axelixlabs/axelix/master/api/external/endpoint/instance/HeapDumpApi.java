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

import java.util.Map;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import com.axelixlabs.axelix.master.api.external.ApiPaths;
import com.axelixlabs.axelix.master.api.external.ExternalApiRestController;
import com.axelixlabs.axelix.master.domain.ActuatorEndpoints;
import com.axelixlabs.axelix.master.domain.http.NoHttpPayload;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.service.HeapDumpCustomizer;
import com.axelixlabs.axelix.master.service.transport.EndpointInvoker;

/**
 * The API for Heap Dump.
 *
 * @since 12.11.2025
 * @author Nikita Kirillov
 */
@ExternalApiRestController
public class HeapDumpApi {

    private final ObjectProvider<HeapDumpCustomizer> heapDumpCustomizers;

    private final EndpointInvoker endpointInvoker;

    public HeapDumpApi(EndpointInvoker endpointInvoker, ObjectProvider<HeapDumpCustomizer> heapDumpCustomizers) {
        this.endpointInvoker = endpointInvoker;
        this.heapDumpCustomizers = heapDumpCustomizers;
    }

    @GetMapping(path = ApiPaths.HeapDumpApi.INSTANCE_ID)
    public ResponseEntity<Resource> getHeapDump(
            @PathVariable("instanceId") String instanceId, @RequestParam Map<String, String> parameters) {

        Resource resource = endpointInvoker.invoke(
                InstanceId.of(instanceId), ActuatorEndpoints.GET_HEAP_DUMP, NoHttpPayload.INSTANCE);

        for (HeapDumpCustomizer heapDumpCustomizer :
                heapDumpCustomizers.orderedStream().toList()) {
            resource = heapDumpCustomizer.customize(resource, parameters);
        }

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(resource.getFilename())
                                .build()
                                .toString())
                .body(resource);
    }
}
