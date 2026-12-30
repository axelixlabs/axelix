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
package com.axelixlabs.axelix.master.service.convert.response.details;

import org.jspecify.annotations.NonNull;

import org.springframework.stereotype.Service;

import com.axelixlabs.axelix.common.contract.details.BuildDetails;
import com.axelixlabs.axelix.common.contract.details.GitDetails;
import com.axelixlabs.axelix.common.contract.details.InstanceDetails;
import com.axelixlabs.axelix.common.contract.details.OsDetails;
import com.axelixlabs.axelix.common.contract.details.RuntimeDetails;
import com.axelixlabs.axelix.common.contract.details.SpringDetails;
import com.axelixlabs.axelix.master.api.external.contract.InstanceDetailsBuild;
import com.axelixlabs.axelix.master.api.external.contract.InstanceDetailsGit;
import com.axelixlabs.axelix.master.api.external.contract.InstanceDetailsOs;
import com.axelixlabs.axelix.master.api.external.contract.InstanceDetailsResponse;
import com.axelixlabs.axelix.master.api.external.contract.InstanceDetailsRuntime;
import com.axelixlabs.axelix.master.api.external.contract.InstanceDetailsSpring;
import com.axelixlabs.axelix.master.domain.HistoricalApplicationSnapshot;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.service.convert.response.Converter;
import com.axelixlabs.axelix.master.service.state.DatabaseHistoricalApplicationSnapshotService;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;

/**
 * The {@link Converter} from {@link InstanceDetails} to {@link InstanceDetailsResponse}.
 *
 * @author Nikita Kirillov
 * @author Sergey Cherkasov
 * @author Mikhail Polivakha
 */
// TODO: Some of the information that we request from axelix-details endpoint is actually
//  available in the Instance itself. But it is also present in the axelix-details endpoint response.
//  What should we do about it?
@Service
public class InstanceDetailsConverter implements Converter<DetailsConversionRequest, InstanceDetailsResponse> {

    private final InstanceRegistry instanceRegistry;
    private final DatabaseHistoricalApplicationSnapshotService applicationSnapshotService;

    public InstanceDetailsConverter(
            InstanceRegistry instanceRegistry,
            DatabaseHistoricalApplicationSnapshotService applicationSnapshotService) {
        this.instanceRegistry = instanceRegistry;
        this.applicationSnapshotService = applicationSnapshotService;
    }

    @Override
    public @NonNull InstanceDetailsResponse convertNonNull(@NonNull DetailsConversionRequest request) {
        InstanceDetails source = request.instanceDetails();
        InstanceId instanceId = request.instanceId();

        // Strictly speaking, there must be a wrapping tran
        Instance instance = instanceRegistry.getOrThrow(instanceId);
        HistoricalApplicationSnapshot currentRecord =
                applicationSnapshotService.getCurrentRecord(instance.applicationId());

        return new InstanceDetailsResponse()
                .serviceName(instance.name())
                .starterVersion(instance.starterVersion())
                .git(gitDetailsConverter(source.getGit()))
                .runtime(runtimeDetailsConverter(source.getRuntime(), currentRecord))
                .spring(springDetailsConverter(source.getSpring()))
                .build(buildDetailsConverter(source.getBuild()))
                .os(osDetailsConverter(source.getOs()));
    }

    private InstanceDetailsGit gitDetailsConverter(GitDetails gitDetails) {
        return new InstanceDetailsGit()
                .commitShaShort(gitDetails.getCommitShaShort())
                .branch(gitDetails.getBranch())
                .authorName(gitDetails.getCommitAuthor().getName())
                .authorEmail(gitDetails.getCommitAuthor().getEmail())
                .commitTimestamp(gitDetails.getCommitTimestamp());
    }

    private InstanceDetailsRuntime runtimeDetailsConverter(
            RuntimeDetails runtimeDetails, HistoricalApplicationSnapshot currentRecord) {
        return new InstanceDetailsRuntime()
                .javaVersion(runtimeDetails.getJavaVersion())
                .kotlinVersion(runtimeDetails.getKotlinVersion())
                .jdkVendor(runtimeDetails.getJdkVendor())
                .garbageCollector(
                        currentRecord.insights().hotSpot().gc().gcInUse().name());
    }

    private InstanceDetailsSpring springDetailsConverter(SpringDetails springDetails) {
        return new InstanceDetailsSpring()
                .springBootVersion(springDetails.getSpringBootVersion())
                .springFrameworkVersion(springDetails.getSpringFrameworkVersion())
                .springCloudVersion(springDetails.getSpringCloudVersion());
    }

    private InstanceDetailsBuild buildDetailsConverter(BuildDetails buildDetails) {
        return new InstanceDetailsBuild()
                .artifact(buildDetails.getArtifact())
                .version(buildDetails.getVersion())
                .group(buildDetails.getGroup())
                .time(buildDetails.getTime());
    }

    private InstanceDetailsOs osDetailsConverter(OsDetails osDetails) {
        return new InstanceDetailsOs()
                .name(osDetails.getName())
                .version(osDetails.getVersion())
                .arch(osDetails.getArch())
                .pid(osDetails.getPid())
                .processUser(osDetails.getProcessUser());
    }
}
