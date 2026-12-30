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
package com.axelixlabs.axelix.master.service.convert;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.axelixlabs.axelix.common.contract.details.BuildDetails;
import com.axelixlabs.axelix.common.contract.details.CommitAuthor;
import com.axelixlabs.axelix.common.contract.details.GitDetails;
import com.axelixlabs.axelix.common.contract.details.InstanceDetails;
import com.axelixlabs.axelix.common.contract.details.OsDetails;
import com.axelixlabs.axelix.common.contract.details.RuntimeDetails;
import com.axelixlabs.axelix.common.contract.details.SpringDetails;
import com.axelixlabs.axelix.common.contract.metadata.GarbageCollector;
import com.axelixlabs.axelix.master.api.external.contract.InstanceDetailsBuild;
import com.axelixlabs.axelix.master.api.external.contract.InstanceDetailsGit;
import com.axelixlabs.axelix.master.api.external.contract.InstanceDetailsOs;
import com.axelixlabs.axelix.master.api.external.contract.InstanceDetailsResponse;
import com.axelixlabs.axelix.master.api.external.contract.InstanceDetailsRuntime;
import com.axelixlabs.axelix.master.api.external.contract.InstanceDetailsSpring;
import com.axelixlabs.axelix.master.domain.ApplicationId;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.service.convert.response.details.DetailsConversionRequest;
import com.axelixlabs.axelix.master.service.convert.response.details.InstanceDetailsConverter;
import com.axelixlabs.axelix.master.service.state.DatabaseHistoricalApplicationSnapshotService;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.utils.TestInstanceFactory;
import com.axelixlabs.axelix.master.utils.TestMetadataFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InstanceDetailsConverter}
 *
 * @author Sergey Cherkasov
 */
@SpringBootTest
public class InstanceDetailsConverterTest {

    @Autowired
    private InstanceRegistry instanceRegistry;

    @Autowired
    private DatabaseHistoricalApplicationSnapshotService applicationSnapshotService;

    private final String activeInstanceId = UUID.randomUUID().toString();

    private InstanceDetailsConverter converter;

    @BeforeEach
    void prepare() {
        instanceRegistry.register(TestInstanceFactory.withApplicationId(
                activeInstanceId, ApplicationId.of("org.springframework.samples", "spring-petclinic")));
        applicationSnapshotService.reloadCurrentState(
                TestMetadataFactory.create("org.springframework.samples", "spring-petclinic", GarbageCollector.G1));
        converter = new InstanceDetailsConverter(instanceRegistry, applicationSnapshotService);
    }

    @Test
    void testConvertHappyPath() {
        // when.
        InstanceDetailsResponse response = converter.convertNonNull(
                new DetailsConversionRequest(getInstanceDetails(), InstanceId.of(activeInstanceId)));

        assertThat(response.getServiceName()).isEqualTo("test-object-factory-instance");

        InstanceDetailsGit git = response.getGit();
        assertThat(git).isNotNull();
        assertThat(git.getCommitShaShort()).isEqualTo("7a663cb");
        assertThat(git.getBranch()).isEqualTo("local/local-test");
        assertThat(git.getAuthorName()).isEqualTo("sergeycherkasovv");
        assertThat(git.getAuthorEmail()).isEqualTo("sergeycherkasovv@github.com");
        assertThat(git.getCommitTimestamp()).isEqualTo("2025-11-23T02:25:22Z");

        InstanceDetailsSpring spring = response.getSpring();
        assertThat(spring.getSpringBootVersion()).isEqualTo("3.5.0");
        assertThat(spring.getSpringFrameworkVersion()).isEqualTo("7.0");
        assertThat(spring.getSpringCloudVersion()).isEqualTo("2023.0.1");

        InstanceDetailsRuntime runtime = response.getRuntime();
        assertThat(runtime.getJavaVersion()).isEqualTo("17.0.16");
        assertThat(runtime.getJdkVendor()).isEqualTo("Corretto-17.0.16.8.1");
        assertThat(runtime.getKotlinVersion()).isEqualTo(null);
        assertThat(runtime.getGarbageCollector()).isEqualTo(GarbageCollector.G1.name());

        InstanceDetailsBuild build = response.getBuild();
        assertThat(build).isNotNull();
        assertThat(build.getArtifact()).isEqualTo("spring-petclinic");
        assertThat(build.getVersion()).isEqualTo("3.5.0-SNAPSHOT");
        assertThat(build.getGroup()).isEqualTo("org.springframework.samples");
        assertThat(build.getTime()).isEqualTo("2025-10-29T15:10:54.770Z");

        InstanceDetailsOs os = response.getOs();
        assertThat(os.getName()).isEqualTo("Windows 10");
        assertThat(os.getVersion()).isEqualTo("10.0");
        assertThat(os.getArch()).isEqualTo("amd64");
        assertThat(os.getPid()).isEqualTo(4821L);
        assertThat(os.getProcessUser()).isEqualTo("spring");
    }

    private static InstanceDetails getInstanceDetails() {
        CommitAuthor commitAuthor = new CommitAuthor().name("sergeycherkasovv").email("sergeycherkasovv@github.com");

        GitDetails gitDetails = new GitDetails()
                .commitShaShort("7a663cb")
                .branch("local/local-test")
                .commitAuthor(commitAuthor)
                .commitTimestamp("2025-11-23T02:25:22Z");

        SpringDetails springDetails = new SpringDetails()
                .springBootVersion("3.5.0")
                .springFrameworkVersion("7.0")
                .springCloudVersion("2023.0.1");

        RuntimeDetails runtimeDetails =
                new RuntimeDetails().javaVersion("17.0.16").jdkVendor("Corretto-17.0.16.8.1");

        BuildDetails buildDetails = new BuildDetails()
                .artifact("spring-petclinic")
                .version("3.5.0-SNAPSHOT")
                .group("org.springframework.samples")
                .time("2025-10-29T15:10:54.770Z");

        OsDetails osDetails = new OsDetails()
                .name("Windows 10")
                .version("10.0")
                .arch("amd64")
                .pid(4821L)
                .processUser("spring");

        return new InstanceDetails()
                .git(gitDetails)
                .spring(springDetails)
                .runtime(runtimeDetails)
                .build(buildDetails)
                .os(osDetails);
    }
}
