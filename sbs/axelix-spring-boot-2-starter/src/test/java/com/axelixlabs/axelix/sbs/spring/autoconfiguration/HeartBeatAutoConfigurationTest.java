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
package com.axelixlabs.axelix.sbs.spring.autoconfiguration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;

import com.axelixlabs.axelix.common.auth.core.JwtDefaults;
import com.axelixlabs.axelix.common.auth.service.Jackson2JwtJsonCodec;
import com.axelixlabs.axelix.common.auth.service.tech.DefaultTechUserJwtSerializer;
import com.axelixlabs.axelix.common.auth.service.tech.TechUserJwtSerializer;
import com.axelixlabs.axelix.sbs.spring.core.config.HeartBeatConfigurationProperties;
import com.axelixlabs.axelix.sbs.spring.core.master.BasicRegistrationMetadataAssembler;
import com.axelixlabs.axelix.sbs.spring.core.master.HealthDetectionFunction;
import com.axelixlabs.axelix.sbs.spring.core.master.HeartBeatLifecycleIgnitor;
import com.axelixlabs.axelix.sbs.spring.core.master.HeartBeatMetadataAssembler;
import com.axelixlabs.axelix.sbs.spring.core.master.HeartBeatService;
import com.axelixlabs.axelix.sbs.spring.core.master.insights.InsightsInfoProvider;
import com.axelixlabs.axelix.sbs.spring.core.scheduled.ScheduledTaskExecutionHistory;
import com.axelixlabs.axelix.sbs.spring.core.validate.ValidationListener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Integration tests for {@link HeartBeatAutoConfiguration}
 *
 * @author Sergey Cherkasov
 */
class HeartBeatAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withPropertyValues("axelix.sbs.discovery.self-registration=true")
            .withUserConfiguration(RequiredDependenciesConfig.class, ScheduledTaskExecutionHistoryConfig.class)
            .withConfiguration(
                    AutoConfigurations.of(HeartBeatAutoConfiguration.class, ValidationListenerAutoConfiguration.class));

    @Test
    void shouldCreateAllBeansInDefaultScenario() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(HeartBeatAutoConfiguration.class);
            assertThat(context).hasSingleBean(ValidationListener.class);
            assertThat(context).hasSingleBean(HeartBeatConfigurationProperties.class);
            assertThat(context).hasSingleBean(HeartBeatMetadataAssembler.class);
            assertThat(context).hasSingleBean(HeartBeatService.class);
            assertThat(context).hasSingleBean(HeartBeatLifecycleIgnitor.class);
        });
    }

    @Test
    void shouldNotActivateAutoConfiguration_withoutRequiredProperty() {
        new ApplicationContextRunner()
                .withUserConfiguration(RequiredDependenciesConfig.class)
                .withConfiguration(AutoConfigurations.of(HeartBeatAutoConfiguration.class))
                .run(context -> {
                    assertThat(context).doesNotHaveBean(HeartBeatAutoConfiguration.class);
                    assertThat(context).doesNotHaveBean(HeartBeatConfigurationProperties.class);
                    assertThat(context).doesNotHaveBean(HeartBeatService.class);
                    assertThat(context).doesNotHaveBean(HeartBeatLifecycleIgnitor.class);
                });
    }

    @Test
    void shouldNotActivateAutoConfiguration_whenSelfRegistrationIsFalse() {
        new ApplicationContextRunner()
                .withPropertyValues("axelix.sbs.discovery.self-registration=false")
                .withUserConfiguration(RequiredDependenciesConfig.class)
                .withConfiguration(AutoConfigurations.of(HeartBeatAutoConfiguration.class))
                .run(context -> {
                    assertThat(context).doesNotHaveBean(HeartBeatAutoConfiguration.class);
                    assertThat(context).doesNotHaveBean(HeartBeatConfigurationProperties.class);
                    assertThat(context).doesNotHaveBean(HeartBeatService.class);
                    assertThat(context).doesNotHaveBean(HeartBeatLifecycleIgnitor.class);
                });
    }

    @Test // the heart-beating must not fail when the scheduled task execution history is absent.
    void shouldCreateAllBeans_whenScheduledTaskExecutionHistoryIsAbsent() {
        new ApplicationContextRunner()
                .withPropertyValues("axelix.sbs.discovery.self-registration=true")
                .withUserConfiguration(RequiredDependenciesConfig.class)
                .withConfiguration(AutoConfigurations.of(
                        HeartBeatAutoConfiguration.class, ValidationListenerAutoConfiguration.class))
                .run(context -> {
                    assertThat(context).doesNotHaveBean(ScheduledTaskExecutionHistory.class);
                    assertThat(context).hasSingleBean(HeartBeatService.class);
                    assertThat(context).hasSingleBean(HeartBeatLifecycleIgnitor.class);
                });
    }

    @TestConfiguration
    static class RequiredDependenciesConfig {

        @Bean
        public BasicRegistrationMetadataAssembler serviceMetadataAssembler() {
            return mock(BasicRegistrationMetadataAssembler.class);
        }

        @Bean
        public HealthDetectionFunction healthDetectionFunction() {
            return mock(HealthDetectionFunction.class);
        }

        @Bean
        public InsightsInfoProvider insightsInfoProvider() {
            return mock(InsightsInfoProvider.class);
        }

        @Bean
        public ObjectMapper objectMapper() {
            return new ObjectMapper();
        }

        @Bean
        public TechUserJwtSerializer techUserJwtSerializer() {
            return new DefaultTechUserJwtSerializer(
                    JwtDefaults.DEFAULT_ALGORITHM, JwtDefaults.DEFAULT_SIGNING_KEY, new Jackson2JwtJsonCodec());
        }
    }

    @TestConfiguration
    static class ScheduledTaskExecutionHistoryConfig {

        @Bean
        public ScheduledTaskExecutionHistory scheduledTaskExecutionHistory() {
            return mock(ScheduledTaskExecutionHistory.class);
        }
    }
}
