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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.type.AnnotationMetadata;
import org.springframework.core.type.MethodMetadata;

/**
 * Tracks the bean definitions that were replaced by another definition with the same bean name.
 * <p>
 * Spring reports a replacement only after the original definition has left the registry. So, we remember the definitions
 * that are there before and after the configuration classes are processed. For the replacements that happen in between,
 * the original is recovered from the {@code @Bean} methods of the configuration classes. When that is not conclusive, the
 * original is reported as unknown. Notably, this is the case for a scanned component replaced by a bean of another type,
 * for a conditional {@code @Bean} method, and for anything replaced by a definition that is not a {@code @Bean} method
 * itself, e.g. the one from XML.
 *
 * @author Mahendra M R
 */
public class BeanDefinitionReplacementTracker {

    private final ConfigurableListableBeanFactory beanFactory;
    private final List<BeanDefinitionReplacement> replacements = new CopyOnWriteArrayList<>();

    // An empty origin means that there was a definition, but we do not know the origin of the current one, if any.
    private final Map<String, Optional<BeanDefinitionOrigin>> knownOrigins = new ConcurrentHashMap<>();

    private final Set<String> manualSingletons = ConcurrentHashMap.newKeySet();
    private final List<DefinitionReset> configurationResets = new CopyOnWriteArrayList<>();
    private volatile boolean processingConfigurationClasses;

    public BeanDefinitionReplacementTracker(ConfigurableListableBeanFactory beanFactory) {
        this.beanFactory = beanFactory;
    }

    /**
     * @return the replacements observed so far. Replacements of the same bean go in the order they happened.
     */
    public List<BeanDefinitionReplacement> getReplacements() {
        return List.copyOf(replacements);
    }

    void captureOrigins() {
        knownOrigins.replaceAll((beanName, origin) -> Optional.empty());
        for (String beanName : beanFactory.getBeanDefinitionNames()) {
            knownOrigins.put(beanName, Optional.of(originOf(beanFactory.getBeanDefinition(beanName))));
        }
    }

    void beforeConfigurationClasses() {
        captureOrigins();
        Stream.of(beanFactory.getSingletonNames())
                .filter(singletonName -> !beanFactory.containsBeanDefinition(singletonName))
                .forEach(manualSingletons::add);
        processingConfigurationClasses = true;
    }

    void afterConfigurationClasses() {
        processingConfigurationClasses = false;
        configurationResets.stream()
                .collect(Collectors.groupingBy(
                        DefinitionReset::beanName, LinkedHashMap::new, Collectors.toUnmodifiableList()))
                .forEach(this::resolveConfigurationResets);
        configurationResets.clear();
        captureOrigins();
    }

    void onDefinitionReset(String beanName) {
        DefinitionReset reset = resetOf(beanName);

        if (!processingConfigurationClasses) {
            handleReset(reset);
            return;
        }

        // Spring also resets a bean when its very first definition takes the name of a manual singleton.
        if (!manualSingletons.remove(beanName)) {
            configurationResets.add(reset);
        }
    }

    private void handleReset(DefinitionReset reset) {
        String beanName = reset.beanName();
        boolean isKnown = knownOrigins.containsKey(beanName);
        BeanDefinitionOrigin original = knownOriginOf(beanName);
        knownOrigins.put(beanName, Optional.ofNullable(reset.successor()));

        // An unknown definition that was registered last may be the very first one, see the manual singletons above.
        if (reset.successor() != null && (isKnown || !isRegisteredLast(beanName))) {
            addReplacement(beanName, original, reset.successor());
        }
    }

    private void resolveConfigurationResets(String beanName, List<DefinitionReset> resets) {
        boolean startsWithRemoval = resets.get(0).successor() == null;
        List<DefinitionReset> successors = startsWithRemoval ? resets.subList(1, resets.size()) : resets;

        BeanDefinitionOrigin original =
                startsWithRemoval ? resolveRemovedComponent(beanName, successors) : findOriginal(beanName, successors);

        for (DefinitionReset reset : successors) {
            if (reset.successor() != null) {
                addReplacement(beanName, original, reset.successor());
            }
            original = reset.successor();
        }
    }

    // When a @Bean method returns exactly the class of a scanned component with the same name, Spring does not override
    // the component's definition, but removes it before registering the method.
    @Nullable
    private BeanDefinitionOrigin resolveRemovedComponent(String beanName, List<DefinitionReset> successors) {
        MethodMetadata beanMethod =
                successors.isEmpty() ? currentBeanMethod(beanName) : findReplacedBeanMethod(beanName, successors);
        if (beanMethod == null) {
            return null;
        }

        String componentClass = beanMethod.getReturnTypeName();
        BeanDefinitionOrigin removed = knownOriginOf(beanName);
        if (removed == null) {
            removed = new BeanDefinitionOrigin(componentClass, null, null);
        }
        if (componentClass.equals(removed.getClassName())) {
            addReplacement(beanName, removed, originOf(beanMethod));
        }
        return originOf(beanMethod);
    }

    @Nullable
    private BeanDefinitionOrigin findOriginal(String beanName, List<DefinitionReset> successors) {
        BeanDefinitionOrigin original = knownOriginOf(beanName);
        if (original != null) {
            return original;
        }
        MethodMetadata beanMethod = findReplacedBeanMethod(beanName, successors);
        return beanMethod != null ? originOf(beanMethod) : null;
    }

    @Nullable
    private BeanDefinitionOrigin knownOriginOf(String beanName) {
        return knownOrigins.getOrDefault(beanName, Optional.empty()).orElse(null);
    }

    @Nullable
    private MethodMetadata currentBeanMethod(String beanName) {
        return beanFactory.containsBeanDefinition(beanName)
                ? beanMethodOf(beanFactory.getBeanDefinition(beanName))
                : null;
    }

    // Spring registers every unconditional @Bean method, unless there already is a definition that does not come from
    // a @Bean method. So, when all the successors are @Bean methods, nothing was skipped, and the method missing among
    // them is the original. Otherwise, we could blame a method that has never been in the registry.
    @Nullable
    private MethodMetadata findReplacedBeanMethod(String beanName, List<DefinitionReset> successors) {
        if (successors.stream().anyMatch(successor -> successor.configurationClass() == null)) {
            return null;
        }

        Set<String> successorClasses =
                successors.stream().map(DefinitionReset::configurationClass).collect(Collectors.toSet());

        Map<BeanDefinitionOrigin, MethodMetadata> candidates = Stream.of(beanFactory.getBeanDefinitionNames())
                .map(beanFactory::getBeanDefinition)
                .filter(definition -> beanMethodOf(definition) == null)
                .filter(AnnotatedBeanDefinition.class::isInstance)
                .map(definition -> ((AnnotatedBeanDefinition) definition).getMetadata())
                .filter(metadata -> !successorClasses.contains(metadata.getClassName()))
                .flatMap(this::unconditionalBeanMethodsOf)
                .filter(method -> beanName.equals(beanNameOf(method)))
                .collect(Collectors.toMap(this::originOf, method -> method, (first, overloaded) -> first));

        return candidates.size() == 1 ? candidates.values().iterator().next() : null;
    }

    private Stream<MethodMetadata> unconditionalBeanMethodsOf(AnnotationMetadata configurationClass) {
        Set<MethodMetadata> beanMethods = configurationClass.getAnnotatedMethods(Bean.class.getName());

        // When Spring skips a @Bean method because of its condition, it skips the overloads of this method as well.
        Set<String> conditionalMethodNames = beanMethods.stream()
                .filter(method -> method.isAnnotated(Conditional.class.getName()))
                .map(MethodMetadata::getMethodName)
                .collect(Collectors.toSet());

        return beanMethods.stream().filter(method -> !conditionalMethodNames.contains(method.getMethodName()));
    }

    private String beanNameOf(MethodMetadata beanMethod) {
        String[] names = beanMethod.getAnnotations().get(Bean.class).getStringArray("name");
        return names.length > 0 ? names[0] : beanMethod.getMethodName();
    }

    private boolean isRegisteredLast(String beanName) {
        String[] beanNames = beanFactory.getBeanDefinitionNames();
        return beanNames[beanNames.length - 1].equals(beanName);
    }

    private void addReplacement(
            String beanName, @Nullable BeanDefinitionOrigin original, BeanDefinitionOrigin replacement) {
        replacements.add(new BeanDefinitionReplacement(beanName, original, replacement));
    }

    private DefinitionReset resetOf(String beanName) {
        BeanDefinition successor =
                beanFactory.containsBeanDefinition(beanName) ? beanFactory.getBeanDefinition(beanName) : null;

        // Spring also resets a child definition when only its parent has changed, and we cannot tell these cases apart.
        if (successor == null || successor.getParentName() != null) {
            return new DefinitionReset(beanName, null, null);
        }

        String configurationClass = beanMethodOf(successor) != null
                ? ((AnnotatedBeanDefinition) successor).getMetadata().getClassName()
                : null;
        return new DefinitionReset(beanName, originOf(successor), configurationClass);
    }

    private BeanDefinitionOrigin originOf(BeanDefinition definition) {
        MethodMetadata beanMethod = beanMethodOf(definition);
        return beanMethod != null
                ? originOf(beanMethod)
                : new BeanDefinitionOrigin(
                        definition.getBeanClassName(),
                        definition.getFactoryMethodName(),
                        definition.getResourceDescription());
    }

    private BeanDefinitionOrigin originOf(MethodMetadata beanMethod) {
        return new BeanDefinitionOrigin(beanMethod.getDeclaringClassName(), beanMethod.getMethodName(), null);
    }

    @Nullable
    private MethodMetadata beanMethodOf(BeanDefinition definition) {
        return definition instanceof AnnotatedBeanDefinition annotatedDefinition
                ? annotatedDefinition.getFactoryMethodMetadata()
                : null;
    }

    private record DefinitionReset(
            String beanName,
            @Nullable BeanDefinitionOrigin successor,
            @Nullable String configurationClass) {}
}
