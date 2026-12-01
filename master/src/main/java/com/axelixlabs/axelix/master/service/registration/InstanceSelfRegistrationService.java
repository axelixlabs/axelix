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
package com.axelixlabs.axelix.master.service.registration;

import com.axelixlabs.axelix.common.contract.heartbeatv2.HeartBeatMetadataV2;
import com.axelixlabs.axelix.common.contract.initialregistrationrequest.InitialSelfRegistrationRequest;
import com.axelixlabs.axelix.master.domain.instance.Instance;

/**
 * Service that accepts the data sent by self-registering {@link Instance instances} and records it
 * into the Master's state.
 *
 * @author Vyacheslav Yanin
 */
public interface InstanceSelfRegistrationService {

    /**
     * @param request the initial self-registration payload, including the basic metadata
     *                the instance describes itself with
     */
    void register(InitialSelfRegistrationRequest request);

    /**
     * @param instance the instance the heartbeat belongs to, as currently known to the Master
     * @param heartBeatMetadataV2 the heartbeat payload reported by the instance
     */
    void acceptHeartbeat(Instance instance, HeartBeatMetadataV2 heartBeatMetadataV2);
}
