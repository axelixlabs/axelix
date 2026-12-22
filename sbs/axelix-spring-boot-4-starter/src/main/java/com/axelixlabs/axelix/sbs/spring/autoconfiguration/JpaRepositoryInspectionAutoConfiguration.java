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

import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

import com.axelixlabs.axelix.sbs.spring.autoconfiguration.annotations.AxelixAutoConfiguration;
import com.axelixlabs.axelix.sbs.spring.core.log.SLF4JLogger;
import com.axelixlabs.axelix.sbs.spring.core.persistence.repositories.JpaRepositoryProfileProvider;
import com.axelixlabs.axelix.sbs.spring.core.persistence.repositories.JpaRepositoryScanner;

/**
 * Enables repository inspection when Spring Data JPA and an entity manager factory are present.
 *
 * @author Mikhail Polivakha
 */
@AxelixAutoConfiguration(afterName = "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration")
@ConditionalOnClass(name = "org.springframework.data.jpa.repository.support.JpaRepositoryFactoryBean")
@ConditionalOnBean(type = "jakarta.persistence.EntityManagerFactory")
public class JpaRepositoryInspectionAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public static JpaRepositoryScanner jpaRepositoryScanner(ConfigurableListableBeanFactory beanFactory) {
        return new JpaRepositoryScanner(beanFactory);
    }

    @Bean
    @ConditionalOnMissingBean
    public JpaRepositoryProfileProvider jpaRepositoryProfileProvider(JpaRepositoryScanner scanner) {
        return new JpaRepositoryProfileProvider(
                scanner::scan, new SLF4JLogger(LoggerFactory.getLogger(JpaRepositoryProfileProvider.class)));
    }
}
