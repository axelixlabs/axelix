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
package com.axelixlabs.axelix.sbs.spring.core.beans;

import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.beans.factory.support.MergedBeanDefinitionPostProcessor;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.Ordered;
import org.springframework.core.PriorityOrdered;

/**
 * Installs the {@link BeanDefinitionReplacementTracker} before any configuration class is processed. An
 * auto-configuration would be too late, since the definitions of the application may already be replaced by then.
 *
 * @author Mahendra M R
 */
public class BeanDefinitionReplacementInitializer
        implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    private static final String TRACKER_BEAN_NAME = "axelixBeanDefinitionReplacementTracker";
    private static final String BEFORE_CONFIGURATION_CLASSES_BEAN_NAME = TRACKER_BEAN_NAME + ".before";
    private static final String AFTER_CONFIGURATION_CLASSES_BEAN_NAME = TRACKER_BEAN_NAME + ".after";

    private static final String STARTER_ENABLED_PROPERTY = "axelix.sbs.enabled";

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        if (isStarterDisabled(context)) {
            return;
        }

        ConfigurableListableBeanFactory beanFactory = context.getBeanFactory();
        BeanDefinitionReplacementTracker tracker = new BeanDefinitionReplacementTracker(beanFactory);

        // The listener must not be a bean itself. Otherwise, Spring counts it twice and warns about almost every bean
        // that it is not eligible for getting processed by all BeanPostProcessors.
        beanFactory.addBeanPostProcessor(new DefinitionResetListener(tracker));

        context.addBeanFactoryPostProcessor((BeanDefinitionRegistryPostProcessor) registry -> tracker.captureOrigins());

        // Spring processes the configuration classes in a post-processor that has the lowest precedence.
        // Post-processors
        // with the same precedence go in the order of registration, so ours still runs after it.
        beanFactory.registerSingleton(
                BEFORE_CONFIGURATION_CLASSES_BEAN_NAME,
                new PrioritizedPostProcessor(Ordered.HIGHEST_PRECEDENCE, tracker::beforeConfigurationClasses));
        beanFactory.registerSingleton(
                AFTER_CONFIGURATION_CLASSES_BEAN_NAME, new PrioritizedPostProcessor(Ordered.LOWEST_PRECEDENCE, () -> {
                    tracker.afterConfigurationClasses();

                    // The configuration classes may have added property sources.
                    if (!isStarterDisabled(context)) {
                        beanFactory.registerSingleton(TRACKER_BEAN_NAME, tracker);
                    }
                }));
    }

    private static boolean isStarterDisabled(ConfigurableApplicationContext context) {
        return "false".equalsIgnoreCase(context.getEnvironment().getProperty(STARTER_ENABLED_PROPERTY));
    }

    private record PrioritizedPostProcessor(int order, Runnable action)
            implements BeanDefinitionRegistryPostProcessor, PriorityOrdered {

        @Override
        public int getOrder() {
            return order;
        }

        @Override
        public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) {
            action.run();
        }
    }

    private record DefinitionResetListener(BeanDefinitionReplacementTracker tracker)
            implements MergedBeanDefinitionPostProcessor {

        @Override
        public void postProcessMergedBeanDefinition(
                RootBeanDefinition beanDefinition, Class<?> beanType, String beanName) {}

        @Override
        public void resetBeanDefinition(String beanName) {
            tracker.onDefinitionReset(beanName);
        }
    }
}
