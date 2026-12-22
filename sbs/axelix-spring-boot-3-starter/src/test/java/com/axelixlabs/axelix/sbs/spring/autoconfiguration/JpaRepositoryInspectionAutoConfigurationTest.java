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

import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.Test;

import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import com.axelixlabs.axelix.sbs.spring.core.persistence.repositories.JpaRepositoryScanner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Integration tests for {@link JpaRepositoryInspectionAutoConfiguration}.
 *
 * @author Mikhail Polivakha
 */
class JpaRepositoryInspectionAutoConfigurationTest {
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(JpaRepositoryInspectionAutoConfiguration.class));

    @Test
    void backsOffWithoutAPersistenceUnit() {
        // when / then.
        contextRunner.run(context -> assertThat(context).doesNotHaveBean(JpaRepositoryScanner.class));
    }

    @Test
    void backsOffWithoutSpringDataJpa() {
        // given.
        var runner = contextRunner
                .withClassLoader(new FilteredClassLoader("org.springframework.data.jpa"))
                .withBean(EntityManagerFactory.class, () -> mock(EntityManagerFactory.class));

        // when / then.
        runner.run(context -> assertThat(context).doesNotHaveBean(JpaRepositoryScanner.class));
    }

    @Test
    void registersScannerWhenSpringDataJpaIsAvailable() {
        // given.
        var runner = contextRunner.withBean(EntityManagerFactory.class, () -> mock(EntityManagerFactory.class));

        // when / then.
        runner.run(context -> {
            assertThat(context).hasSingleBean(JpaRepositoryScanner.class);
            assertThat(context.getBean(JpaRepositoryScanner.class).scan()).isEmpty();
        });
    }

    @Test
    void respectsTheStarterKillSwitch() {
        // given.
        var runner = contextRunner
                .withPropertyValues("axelix.sbs.enabled=false")
                .withBean(EntityManagerFactory.class, () -> mock(EntityManagerFactory.class));

        // when / then.
        runner.run(context -> assertThat(context).doesNotHaveBean(JpaRepositoryScanner.class));
    }
}
