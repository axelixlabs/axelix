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

import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.support.AbstractBeanDefinition;
import org.springframework.beans.factory.support.BeanDefinitionBuilder;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.beans.factory.support.BeanNameGenerator;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ClassPathBeanDefinitionScanner;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.ImportBeanDefinitionRegistrar;
import org.springframework.context.annotation.Profile;
import org.springframework.context.annotation.PropertySource;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.type.AnnotationMetadata;
import org.springframework.core.type.filter.AssignableTypeFilter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test for {@link BeanDefinitionReplacementTracker} and {@link BeanDefinitionReplacementInitializer}.
 *
 * @author Mahendra M R
 */
class BeanDefinitionReplacementTrackerTest {

    private static final String BEAN_NAME = "paymentClient";

    @Nested
    class WhenDefinitionIsReplaced {

        @Test // GH-2262
        void reportsBothBeanMethods() {
            // given.
            SpringApplicationBuilder application = application(CheckoutConfig.class, SharedPaymentsConfig.class);

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context))
                        .containsExactly(replacement(
                                beanMethod(CheckoutConfig.class, BEAN_NAME),
                                beanMethod(SharedPaymentsConfig.class, BEAN_NAME)));
            }
        }

        @Test // GH-2262
        void preservesBeanSelectedBySpring() {
            // given.
            SpringApplicationBuilder application = application(CheckoutConfig.class, SharedPaymentsConfig.class);

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(context.getBean(PaymentClient.class).declaredBy()).isEqualTo("shared");
            }
        }

        @Test // GH-2262
        void reportsEverySuccessiveReplacementInOrder() {
            // given.
            SpringApplicationBuilder application =
                    application(CheckoutConfig.class, SharedPaymentsConfig.class, ExplicitNameConfig.class);

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context))
                        .containsExactly(
                                replacement(
                                        beanMethod(CheckoutConfig.class, BEAN_NAME),
                                        beanMethod(SharedPaymentsConfig.class, BEAN_NAME)),
                                replacement(
                                        beanMethod(SharedPaymentsConfig.class, BEAN_NAME),
                                        beanMethod(ExplicitNameConfig.class, "legacyClient")));
            }
        }

        @Test // GH-2262
        void reportsOriginalDeclaredWithExplicitBeanName() {
            // given.
            SpringApplicationBuilder application = application(ExplicitNameConfig.class, SharedPaymentsConfig.class);

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context))
                        .containsExactly(replacement(
                                beanMethod(ExplicitNameConfig.class, "legacyClient"),
                                beanMethod(SharedPaymentsConfig.class, BEAN_NAME)));
            }
        }

        @Test // GH-2262
        void reportsUnknownOriginalWhenReplacementIsNotBeanMethod() {
            // given.
            SpringApplicationBuilder application = application(CheckoutConfig.class, RegistrarConfig.class);

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context))
                        .containsExactly(replacement(
                                null, new BeanDefinitionOrigin(PaymentClient.class.getName(), null, "payments.xml")));
            }
        }

        @Test // GH-2262
        void reportsOriginalRegisteredBeforeConfigurationClasses() {
            // given.
            SpringApplicationBuilder application = application(RegistrarConfig.class)
                    .initializers(registering(BEAN_NAME, paymentClientDefinition("programmatic.xml")));

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context))
                        .containsExactly(replacement(
                                new BeanDefinitionOrigin(PaymentClient.class.getName(), null, "programmatic.xml"),
                                new BeanDefinitionOrigin(PaymentClient.class.getName(), null, "payments.xml")));
            }
        }

        @Test // GH-2262
        void reportsScannedComponentReplacedByBeanMethodOfSameType() {
            // given.
            SpringApplicationBuilder application = application(ScanningConfig.class, SameTypeAsScannedConfig.class);

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context))
                        .containsExactly(replacement(
                                new BeanDefinitionOrigin(ScannedPaymentClient.class.getName(), null, null),
                                beanMethod(SameTypeAsScannedConfig.class, BEAN_NAME)));
            }
        }

        @Test // GH-2262
        void reportsScannedComponentFollowedByTwoBeanMethods() {
            // given.
            SpringApplicationBuilder application =
                    application(ScanningConfig.class, SameTypeAsScannedConfig.class, SharedPaymentsConfig.class);

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context))
                        .containsExactly(
                                replacement(
                                        new BeanDefinitionOrigin(ScannedPaymentClient.class.getName(), null, null),
                                        beanMethod(SameTypeAsScannedConfig.class, BEAN_NAME)),
                                replacement(
                                        beanMethod(SameTypeAsScannedConfig.class, BEAN_NAME),
                                        beanMethod(SharedPaymentsConfig.class, BEAN_NAME)));
            }
        }

        @Test // GH-2262
        void reportsUnknownOriginalForScannedComponentReplacedByBeanMethodOfOtherType() {
            // given.
            SpringApplicationBuilder application = application(ScanningConfig.class, SharedPaymentsConfig.class);

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context))
                        .containsExactly(replacement(null, beanMethod(SharedPaymentsConfig.class, BEAN_NAME)));
            }
        }

        @Test // GH-2262
        void doesNotBlameConditionalBeanMethodThatWasSkipped() {
            // given.
            SpringApplicationBuilder application =
                    application(ScanningConfig.class, InactiveProfileConfig.class, SharedPaymentsConfig.class);

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context))
                        .containsExactly(replacement(null, beanMethod(SharedPaymentsConfig.class, BEAN_NAME)));
            }
        }

        @Test // GH-2262
        void reportsSingleReplacementWhenDefinitionIsRegisteredAgainLater() {
            // given.
            SpringApplicationBuilder application = application(CheckoutConfig.class, SharedPaymentsConfig.class)
                    .initializers(postProcessor(BeanDefinitionReplacementTrackerTest::registerAgain));

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context))
                        .containsExactly(replacement(
                                beanMethod(CheckoutConfig.class, BEAN_NAME),
                                beanMethod(SharedPaymentsConfig.class, BEAN_NAME)));
            }
        }

        @Test // GH-2262
        void reportsInitiallyScannedComponentReplacedByBeanMethodOfSameType() {
            // given.
            SpringApplicationBuilder application =
                    application(SameTypeAsScannedConfig.class).initializers(scanningPaymentClient());

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context)).singleElement().satisfies(replacement -> {
                    assertThat(replacement.getOriginal())
                            .extracting(BeanDefinitionOrigin::getClassName)
                            .isEqualTo(ScannedPaymentClient.class.getName());
                    assertThat(replacement.getReplacement())
                            .isEqualTo(beanMethod(SameTypeAsScannedConfig.class, BEAN_NAME));
                });
            }
        }

        @Test // GH-2262
        void reportsOriginalReplacedAfterConfigurationClasses() {
            // given.
            SpringApplicationBuilder application = application(InactiveProfileConfig.class)
                    .profiles("inactive")
                    .initializers(postProcessor(registry ->
                            registry.registerBeanDefinition(BEAN_NAME, paymentClientDefinition("late.xml"))));

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context))
                        .containsExactly(replacement(
                                beanMethod(InactiveProfileConfig.class, BEAN_NAME),
                                new BeanDefinitionOrigin(PaymentClient.class.getName(), null, "late.xml")));
            }
        }

        @Test // GH-2262
        void reportsReplacementAsItWasWhenItHappened() {
            // given.
            SpringApplicationBuilder application = application(CheckoutConfig.class)
                    .initializers(postProcessor(registry -> {
                        registry.registerBeanDefinition(BEAN_NAME, paymentClientDefinition("late.xml"));
                        ((AbstractBeanDefinition) registry.getBeanDefinition(BEAN_NAME))
                                .setResourceDescription("changed.xml");
                    }));

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context))
                        .containsExactly(replacement(
                                beanMethod(CheckoutConfig.class, BEAN_NAME),
                                new BeanDefinitionOrigin(PaymentClient.class.getName(), null, "late.xml")));
            }
        }

        @Test // GH-2262
        void reportsUnknownOriginalOnceReplacementWasRemoved() {
            // given.
            SpringApplicationBuilder application = application(CheckoutConfig.class, SharedPaymentsConfig.class)
                    .initializers(postProcessor(registry -> {
                        registry.removeBeanDefinition(BEAN_NAME);
                        registry.registerBeanDefinition(BEAN_NAME, paymentClientDefinition("third.xml"));
                        registry.registerBeanDefinition(BEAN_NAME, paymentClientDefinition("fourth.xml"));
                    }));

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context))
                        .containsExactly(
                                replacement(
                                        beanMethod(CheckoutConfig.class, BEAN_NAME),
                                        beanMethod(SharedPaymentsConfig.class, BEAN_NAME)),
                                replacement(
                                        null,
                                        new BeanDefinitionOrigin(PaymentClient.class.getName(), null, "fourth.xml")));
            }
        }

        @Test // GH-2262
        void reportsUnknownOriginalOnceInitialDefinitionWasRemoved() {
            // given.
            SpringApplicationBuilder application = application(RemovingConfig.class)
                    .initializers(
                            registering(BEAN_NAME, paymentClientDefinition("first.xml")), postProcessor(registry -> {
                                registry.registerBeanDefinition(BEAN_NAME, paymentClientDefinition("second.xml"));
                                registry.registerBeanDefinition(BEAN_NAME, paymentClientDefinition("third.xml"));
                            }));

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context))
                        .containsExactly(replacement(
                                null, new BeanDefinitionOrigin(PaymentClient.class.getName(), null, "third.xml")));
            }
        }

        @Test // GH-2262
        void doesNotBlameBeanMethodSkippedAlongWithItsOverload() {
            // given.
            SpringApplicationBuilder application =
                    application(ScanningConfig.class, SkippedOverloadsConfig.class, SharedPaymentsConfig.class);

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context))
                        .containsExactly(replacement(null, beanMethod(SharedPaymentsConfig.class, BEAN_NAME)));
            }
        }

        @Test // GH-2262
        void reportsBothBeanMethodsWhenManualSingletonWasDestroyedBefore() {
            // given.
            SpringApplicationBuilder application = application(CheckoutConfig.class, SharedPaymentsConfig.class)
                    .initializers(
                            context -> context.getBeanFactory()
                                    .registerSingleton(BEAN_NAME, new PaymentClient("singleton")),
                            earlyPostProcessor(beanFactory -> beanFactory.destroySingleton(BEAN_NAME)));

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context))
                        .containsExactly(replacement(
                                beanMethod(CheckoutConfig.class, BEAN_NAME),
                                beanMethod(SharedPaymentsConfig.class, BEAN_NAME)));
            }
        }

        @Test // GH-2262
        void doesNotReportChildDefinitionsOfReplacedParent() {
            // given.
            BeanDefinition child =
                    BeanDefinitionBuilder.childBeanDefinition(BEAN_NAME).getBeanDefinition();
            SpringApplicationBuilder application = application(CheckoutConfig.class, SharedPaymentsConfig.class)
                    .initializers(registering("childClient", child));

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context))
                        .extracting(BeanDefinitionReplacement::getBeanName)
                        .containsExactly(BEAN_NAME);
            }
        }
    }

    @Nested
    class WhenNothingIsReplaced {

        @Test // GH-2262
        void reportsNothingForSingleDefinition() {
            // given.
            SpringApplicationBuilder application = application(CheckoutConfig.class);

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context)).isEmpty();
            }
        }

        @Test // GH-2262
        void reportsNothingForBeansOfSameTypeWithDistinctNames() {
            // given.
            SpringApplicationBuilder application = application(CheckoutConfig.class, RefundsConfig.class);

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context)).isEmpty();
            }
        }

        @Test // GH-2262
        void reportsNothingForFirstDefinitionNamedAsManualSingleton() {
            // given.
            SpringApplicationBuilder application = application(CheckoutConfig.class)
                    .initializers(context ->
                            context.getBeanFactory().registerSingleton(BEAN_NAME, new PaymentClient("singleton")));

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context)).isEmpty();
            }
        }

        @Test // GH-2262
        void reportsNothingForDefinitionRegisteredAgain() {
            // given.
            SpringApplicationBuilder application = application(CheckoutConfig.class)
                    .initializers(postProcessor(BeanDefinitionReplacementTrackerTest::registerAgain));

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context)).isEmpty();
            }
        }

        @Test // GH-2262
        void reportsNothingForBeanMethodNamedAsSingletonOfPostProcessor() {
            // given.
            SpringApplicationBuilder application = application(CheckoutConfig.class)
                    .initializers(earlyPostProcessor(
                            beanFactory -> beanFactory.registerSingleton(BEAN_NAME, new PaymentClient("singleton"))));

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context)).isEmpty();
            }
        }

        @Test // GH-2262
        void reportsNothingForLateDefinitionNamedAsManualSingleton() {
            // given.
            SpringApplicationBuilder application = application(RefundsConfig.class)
                    .initializers(earlyPostProcessor(beanFactory -> {
                        beanFactory.registerSingleton(BEAN_NAME, new PaymentClient("singleton"));
                        beanFactory.registerBeanDefinition(BEAN_NAME, paymentClientDefinition("late.xml"));
                    }));

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context)).isEmpty();
            }
        }

        @Test // GH-2262
        void reportsNothingForRenamedDefinition() {
            // given.
            SpringApplicationBuilder application = application(CheckoutConfig.class)
                    .initializers(postProcessor(registry -> {
                        BeanDefinition definition = registry.getBeanDefinition(BEAN_NAME);
                        registry.removeBeanDefinition(BEAN_NAME);
                        registry.registerBeanDefinition("renamedPaymentClient", definition);
                    }));

            // when.
            try (ConfigurableApplicationContext context = application.run()) {

                // then.
                assertThat(replacementsIn(context)).isEmpty();
            }
        }
    }

    @Test // GH-2262
    void isNotInstalledWhenStarterIsDisabled() {
        // given.
        SpringApplicationBuilder application =
                application(CheckoutConfig.class, SharedPaymentsConfig.class).properties("axelix.sbs.enabled=false");

        // when.
        try (ConfigurableApplicationContext context = application.run()) {

            // then.
            assertThat(context.getBeanNamesForType(BeanDefinitionReplacementTracker.class))
                    .isEmpty();
        }
    }

    @Test // GH-2262
    void isNotExposedWhenConfigurationClassDisablesStarter() {
        // given.
        SpringApplicationBuilder application = application(DisablingConfig.class);

        // when.
        try (ConfigurableApplicationContext context = application.run()) {

            // then.
            assertThat(context.getBeanNamesForType(BeanDefinitionReplacementTracker.class))
                    .isEmpty();
        }
    }

    private static SpringApplicationBuilder application(Class<?>... sources) {
        return new SpringApplicationBuilder(sources)
                .web(WebApplicationType.NONE)
                .properties("spring.main.allow-bean-definition-overriding=true");
    }

    private static List<BeanDefinitionReplacement> replacementsIn(ConfigurableApplicationContext context) {
        return context.getBean(BeanDefinitionReplacementTracker.class).getReplacements();
    }

    private static BeanDefinitionReplacement replacement(
            @Nullable BeanDefinitionOrigin original, BeanDefinitionOrigin replacement) {
        return new BeanDefinitionReplacement(BEAN_NAME, original, replacement);
    }

    private static BeanDefinitionOrigin beanMethod(Class<?> declaringClass, String methodName) {
        return new BeanDefinitionOrigin(declaringClass.getName(), methodName, null);
    }

    private static ApplicationContextInitializer<GenericApplicationContext> registering(
            String beanName, BeanDefinition definition) {
        return context -> context.registerBeanDefinition(beanName, definition);
    }

    // Runs before the configuration classes are processed.
    private static ApplicationContextInitializer<GenericApplicationContext> earlyPostProcessor(
            Consumer<DefaultListableBeanFactory> action) {
        return context -> context.addBeanFactoryPostProcessor((BeanDefinitionRegistryPostProcessor)
                registry -> action.accept(context.getDefaultListableBeanFactory()));
    }

    // Runs after the configuration classes are processed.
    private static ApplicationContextInitializer<GenericApplicationContext> postProcessor(
            Consumer<BeanDefinitionRegistry> action) {
        return context -> context.registerBean(BeanDefinitionRegistryPostProcessor.class, () -> action::accept);
    }

    private static void registerAgain(BeanDefinitionRegistry registry) {
        BeanDefinition definition = registry.getBeanDefinition(BEAN_NAME);
        registry.removeBeanDefinition(BEAN_NAME);
        registry.registerBeanDefinition(BEAN_NAME, definition);
    }

    private static ApplicationContextInitializer<GenericApplicationContext> scanningPaymentClient() {
        return context -> {
            ClassPathBeanDefinitionScanner scanner = new ClassPathBeanDefinitionScanner(context, false);
            scanner.addIncludeFilter(new AssignableTypeFilter(ScannedPaymentClient.class));
            scanner.setBeanNameGenerator(new PaymentClientNameGenerator());
            scanner.scan(ScannedPaymentClient.class.getPackageName());
        };
    }

    private static BeanDefinition paymentClientDefinition(String resourceDescription) {
        BeanDefinitionBuilder builder = BeanDefinitionBuilder.genericBeanDefinition(PaymentClient.class)
                .addConstructorArgValue(resourceDescription);
        builder.getRawBeanDefinition().setResourceDescription(resourceDescription);
        return builder.getBeanDefinition();
    }

    record PaymentClient(String declaredBy) {}

    @TestConfiguration(proxyBeanMethods = false)
    static class CheckoutConfig {

        @Bean
        PaymentClient paymentClient() {
            return new PaymentClient("checkout");
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class SharedPaymentsConfig {

        @Bean
        PaymentClient paymentClient() {
            return new PaymentClient("shared");
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ExplicitNameConfig {

        @Bean(BEAN_NAME)
        PaymentClient legacyClient() {
            return new PaymentClient("legacy");
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class RefundsConfig {

        @Bean
        PaymentClient refundsClient() {
            return new PaymentClient("refunds");
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class InactiveProfileConfig {

        @Bean
        @Profile("inactive")
        PaymentClient paymentClient() {
            return new PaymentClient("inactive");
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    @ComponentScan(
            useDefaultFilters = false,
            includeFilters =
                    @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = ScannedPaymentClient.class),
            nameGenerator = PaymentClientNameGenerator.class)
    static class ScanningConfig {}

    static class PaymentClientNameGenerator implements BeanNameGenerator {

        @Override
        public String generateBeanName(BeanDefinition definition, BeanDefinitionRegistry registry) {
            return BEAN_NAME;
        }
    }

    // Not annotated with @Component on purpose, otherwise the other tests of this module would scan it too.
    static class ScannedPaymentClient {}

    @TestConfiguration(proxyBeanMethods = false)
    static class SameTypeAsScannedConfig {

        @Bean
        ScannedPaymentClient paymentClient() {
            return new ScannedPaymentClient();
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    @Import(PaymentClientRegistrar.class)
    static class RegistrarConfig {}

    static class PaymentClientRegistrar implements ImportBeanDefinitionRegistrar {

        @Override
        public void registerBeanDefinitions(AnnotationMetadata metadata, BeanDefinitionRegistry registry) {
            registry.registerBeanDefinition(BEAN_NAME, paymentClientDefinition("payments.xml"));
        }
    }

    // Not annotated on purpose, since @TestConfiguration does not allow overloaded @Bean methods.
    static class SkippedOverloadsConfig {

        @Bean(BEAN_NAME)
        @Profile("inactive")
        PaymentClient overloadedClient() {
            return new PaymentClient("inactive");
        }

        @Bean(BEAN_NAME)
        PaymentClient overloadedClient(String declaredBy) {
            return new PaymentClient(declaredBy);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    @Import(RemovingRegistrar.class)
    static class RemovingConfig {}

    static class RemovingRegistrar implements ImportBeanDefinitionRegistrar {

        @Override
        public void registerBeanDefinitions(AnnotationMetadata metadata, BeanDefinitionRegistry registry) {
            registry.removeBeanDefinition(BEAN_NAME);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    @PropertySource("classpath:starter-disabled.properties")
    static class DisablingConfig {}
}
