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
package com.axelixlabs.axelix.master.api.internal.endpoint;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import com.axelixlabs.axelix.common.contract.heartbeatv2.HeartBeatMetadataV2;
import com.axelixlabs.axelix.common.contract.initialregistrationrequest.InitialSelfRegistrationRequest;
import com.axelixlabs.axelix.master.api.internal.ApiPaths;
import com.axelixlabs.axelix.master.api.internal.InternalApiRestController;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.service.discovery.CompatibilityDetectionStrategy;
import com.axelixlabs.axelix.master.service.registration.InstanceSelfRegistrationService;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;

/**
 * The API used for service self-registration.
 *
 * @author Sergey Cherkasov
 * @author Vyacheslav Yanin
 * @author Mikhail Polivakha
 * @author Nikita Kirillov
 */
@InternalApiRestController
@ConditionalOnProperty(
        prefix = "axelix.master.discovery.self-registration",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true)
public class InstanceSelfRegistrationInternalApi {

    private static final Logger log = LoggerFactory.getLogger(InstanceSelfRegistrationInternalApi.class);

    private final InstanceRegistry instanceRegistry;
    private final CompatibilityDetectionStrategy compatibilityDetectionStrategy;
    private final InstanceSelfRegistrationService instanceSelfRegistrationService;

    public InstanceSelfRegistrationInternalApi(
            InstanceRegistry instanceRegistry,
            CompatibilityDetectionStrategy compatibilityDetectionStrategy,
            InstanceSelfRegistrationService instanceSelfRegistrationService) {
        this.instanceRegistry = instanceRegistry;
        this.compatibilityDetectionStrategy = compatibilityDetectionStrategy;
        this.instanceSelfRegistrationService = instanceSelfRegistrationService;
    }

    @PostMapping(path = ApiPaths.SelfRegistrationApi.SERVICE_REGISTER)
    public ResponseEntity<Void> registryServiceInstance(@RequestBody InitialSelfRegistrationRequest request) {
        log.debug("Received registration request for {}", request.getInstanceId());

        String starterVersion = request.getBasicRegistrationMetadata().getVersion();

        if (!compatibilityDetectionStrategy.isCompatible(starterVersion)) {
            log.warn(
                    "Rejecting self-registration request from '{}': its Axelix starter version '{}' is not supported by this Axelix Master",
                    request.getInstanceName(),
                    starterVersion);
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }

        try {
            instanceSelfRegistrationService.register(request);
            return ResponseEntity.noContent().build();
        } catch (IllegalArgumentException iae) {
            log.warn("Unable to process self-registration request from '{}'", request.getInstanceName(), iae);
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping(path = ApiPaths.SelfRegistrationApi.HEARTBEAT)
    public ResponseEntity<Void> heartbeatV2(@RequestBody HeartBeatMetadataV2 heartBeatMetadataV2) {
        log.debug("Received heartbeat for {}", heartBeatMetadataV2.getInstanceId());

        if (!hasRequiredFields(heartBeatMetadataV2)) {
            log.warn("Rejecting heartbeat of '{}': required fields are missing", heartBeatMetadataV2.getInstanceId());
            return ResponseEntity.badRequest().build();
        }

        InstanceId instanceId = InstanceId.of(heartBeatMetadataV2.getInstanceId());
        Optional<Instance> instance = instanceRegistry.get(instanceId);

        if (instance.isEmpty()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }

        if (!compatibilityDetectionStrategy.isCompatible(instance.get().starterVersion())) {
            log.warn(
                    "Rejecting heartbeat of '{}': it is registered, but its Axelix starter version '{}' is not supported "
                            + "by this Axelix Master. This is unexpected, please report it to the Axelix maintainers",
                    instanceId.instanceId(),
                    instance.get().starterVersion());
            instanceRegistry.deRegister(instanceId);
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }

        instanceSelfRegistrationService.acceptHeartbeat(instance.get(), heartBeatMetadataV2);
        return ResponseEntity.noContent().build();
    }

    private static boolean hasRequiredFields(HeartBeatMetadataV2 heartBeat) {
        return heartBeat.getInstanceId() != null
                && heartBeat.getHealthStatus() != null
                && heartBeat.getMemoryDetails() != null
                && heartBeat.getMemoryDetails().getHeap() != null
                && heartBeat.getTransactions() != null;
    }
}
