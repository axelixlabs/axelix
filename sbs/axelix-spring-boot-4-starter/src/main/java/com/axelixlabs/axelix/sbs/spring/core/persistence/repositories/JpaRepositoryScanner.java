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
package com.axelixlabs.axelix.sbs.spring.core.persistence.repositories;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.persistence.EntityManagerFactory;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.core.ResolvableType;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaContext;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.query.PartTreeJpaQuery;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactoryBean;
import org.springframework.data.repository.core.RepositoryInformation;
import org.springframework.data.repository.core.support.QueryCreationListener;
import org.springframework.data.repository.query.parser.PartTree;

/**
 * Inspects initialized Spring Data JPA repositories without invoking their methods.
 * Includes application-defined methods, including inherited queries and redeclared CRUD methods.
 * Each finding describes a potential problem, independent of transaction monitoring.
 */
public final class JpaRepositoryScanner implements BeanPostProcessor {

    private static final Logger log = LoggerFactory.getLogger(JpaRepositoryScanner.class);
    private final ConfigurableListableBeanFactory beans;
    private final Map<String, Repository> repositories = new ConcurrentHashMap<>();

    public JpaRepositoryScanner(ConfigurableListableBeanFactory beans) {
        this.beans = beans;
    }

    public record RepositoryProfile(
            String beanName, String repositoryInterface, String domainType, List<MethodProfile> methods) {}

    public record MethodProfile(
            String name, List<String> parameterTypes, String returnType, Source source, List<Finding> findings) {}

    public enum Source {
        DERIVED,
        JPQL,
        NATIVE,
        NAMED,
        CUSTOM,
        CRUD
    }

    public enum Check {
        PARALLEL_ENTITY_GRAPH_COLLECTIONS,
        PARALLEL_FETCH_JOINS,
        PAGINATION_WITH_COLLECTION_FETCH,
        DERIVED_DELETE,
        UNUSED_PAGE_TOTALS
    }

    public record Finding(
            Check check, List<String> paths, @Nullable Caller caller) {}

    public record Caller(String className, String methodName, int line) {}

    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) {
        if (bean instanceof JpaRepositoryFactoryBean<?, ?, ?> jpa) {
            jpa.addRepositoryFactoryCustomizer(factory -> {
                DerivedQueries derived = new DerivedQueries();
                factory.addQueryCreationListener(derived);
                factory.addRepositoryProxyPostProcessor(
                        (proxy, info) -> repositories.put(beanName, new Repository(info, derived)));
            });
        }
        return bean;
    }

    /** Returns a snapshot sorted by repository interface and method signature. */
    public List<RepositoryProfile> scan() {
        return repositories.entrySet().stream()
                .map(entry -> inspect(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing(RepositoryProfile::repositoryInterface)
                        .thenComparing(RepositoryProfile::beanName))
                .toList();
    }

    private RepositoryProfile inspect(String beanName, Repository repository) {
        RepositoryInformation info = repository.info();
        Class<?> type = info.getRepositoryInterface();
        Class<?> domain = info.getDomainType();
        EntityManagerFactory factory = resolveFactory(domain);
        List<Method> declared = Arrays.stream(type.getMethods())
                .filter(method -> !method.isSynthetic() && !Modifier.isStatic(method.getModifiers()))
                .filter(method -> !method.getDeclaringClass().getName().startsWith("org.springframework.data."))
                .sorted(Comparator.comparing(Method::getName).thenComparing(Method::toGenericString))
                .toList();
        Map<Method, List<Caller>> callers = PageUsageInspector.inspect(beans, beanName, type, declared);
        List<MethodProfile> methods = declared.stream()
                .map(method -> inspectMethod(repository, method, factory, callers.getOrDefault(method, List.of())))
                .toList();
        return new RepositoryProfile(beanName, type.getName(), domain.getName(), methods);
    }

    private @Nullable EntityManagerFactory resolveFactory(Class<?> domain) {
        try {
            JpaContext context = beans.getBeanProvider(JpaContext.class).getIfUnique();
            if (context != null) {
                return context.getEntityManagerByManagedType(domain).getEntityManagerFactory();
            }
            return beans.getBeanProvider(EntityManagerFactory.class).getIfUnique();
        } catch (IllegalArgumentException | IllegalStateException e) {
            // The same domain type may belong to multiple persistence units.
            log.debug("Cannot resolve a unique persistence unit for {}", domain, e);
            return null;
        }
    }

    private MethodProfile inspectMethod(
            Repository repository, Method method, @Nullable EntityManagerFactory factory, List<Caller> callers) {
        Query query = AnnotatedElementUtils.findMergedAnnotation(method, Query.class);
        Source source = repository.source(method, query);
        List<Finding> findings = new ArrayList<>();
        boolean limited = Arrays.stream(method.getParameterTypes())
                .anyMatch(type -> Pageable.class.isAssignableFrom(type) || Limit.class.isAssignableFrom(type));
        Class<?> domain = repository.info().getDomainType();
        if (source == Source.DERIVED) {
            PartTree tree = new PartTree(method.getName(), domain);
            limited |= tree.isLimiting();
            if (tree.isDelete()) {
                findings.add(new Finding(Check.DERIVED_DELETE, List.of(), null));
            }
        }
        if (factory != null && source != Source.NATIVE && source != Source.CUSTOM) {
            try {
                CollectionFetchInspector.inspect(factory, domain, method, source, query, limited, findings);
            } catch (RuntimeException | LinkageError e) {
                log.debug("Cannot inspect fetches for {}", method, e);
            }
        }
        for (Caller caller : callers) {
            findings.add(new Finding(Check.UNUSED_PAGE_TOTALS, List.of(), caller));
        }
        return new MethodProfile(
                method.getName(),
                Arrays.stream(method.getParameterTypes())
                        .map(Class::getTypeName)
                        .toList(),
                ResolvableType.forMethodReturnType(method, repository.info().getRepositoryInterface())
                        .toString(),
                source,
                List.copyOf(findings));
    }

    private record Repository(RepositoryInformation info, DerivedQueries derived) {
        Source source(Method method, @Nullable Query query) {
            if (query != null && !query.value().isBlank()) {
                return query.nativeQuery() ? Source.NATIVE : Source.JPQL;
            }
            if (derived.signatures.contains(new Signature(method.getName(), List.of(method.getParameterTypes())))) {
                return Source.DERIVED;
            }
            if (info.isQueryMethod(method)) {
                return Source.NAMED;
            }
            return info.isBaseClassMethod(method) ? Source.CRUD : Source.CUSTOM;
        }
    }

    private record Signature(String name, List<Class<?>> parameters) {}

    // Listen to the query implementation Spring Data selected. A named or custom query may also start with deleteBy.
    private static final class DerivedQueries implements QueryCreationListener<PartTreeJpaQuery> {
        private final Set<Signature> signatures = ConcurrentHashMap.newKeySet();

        @Override
        public void onCreation(PartTreeJpaQuery query) {
            var method = query.getQueryMethod();
            signatures.add(new Signature(
                    method.getName(),
                    method.getParameters().stream()
                            .<Class<?>>map(p -> p.getType())
                            .toList()));
        }
    }
}
