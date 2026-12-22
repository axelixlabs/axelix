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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import jakarta.persistence.AttributeNode;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Subgraph;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.ManagedType;
import jakarta.persistence.metamodel.Metamodel;
import jakarta.persistence.metamodel.PluralAttribute;

import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.query.hql.HqlTranslator;
import org.hibernate.query.named.NamedObjectRepository;
import org.hibernate.query.spi.QueryEngine;
import org.hibernate.query.sqm.tree.from.SqmAttributeJoin;
import org.hibernate.query.sqm.tree.from.SqmFrom;
import org.hibernate.query.sqm.tree.select.SqmQuerySpec;
import org.hibernate.query.sqm.tree.select.SqmSelectStatement;
import org.jspecify.annotations.Nullable;

import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.util.ClassUtils;
import org.springframework.util.ReflectionUtils;

import com.axelixlabs.axelix.sbs.spring.core.persistence.repositories.Finding.Check;
import com.axelixlabs.axelix.sbs.spring.core.persistence.repositories.MethodProfile.Source;

/**
 * Resolves entity graph and fetch join paths against the repository's domain model.
 *
 * @author Mikhail Polivakha
 */
final class CollectionFetchInspector {

    static void inspect(
            EntityManagerFactory factory,
            Class<?> domain,
            Method method,
            Source source,
            @Nullable Query query,
            boolean limited,
            List<Finding> findings) {
        Set<String> collections = inspectGraph(factory, domain, method, findings);
        if (!isHibernate(factory)) {
            return;
        }
        if (source == Source.JPQL || source == Source.NAMED) {
            limited |= Hibernate.inspectQuery(factory, domain, method, query, collections, findings);
        }
        if (limited && !collections.isEmpty()) {
            findings.add(new Finding(Check.PAGINATION_WITH_COLLECTION_FETCH, branches(collections)));
        }
    }

    private static boolean isHibernate(EntityManagerFactory factory) {
        return ClassUtils.isPresent(
                        "org.hibernate.SessionFactory", factory.getClass().getClassLoader())
                && Hibernate.isProvider(factory);
    }

    private static Set<String> inspectGraph(
            EntityManagerFactory factory, Class<?> domain, Method method, List<Finding> findings) {
        EntityGraph graph = AnnotatedElementUtils.findMergedAnnotation(method, EntityGraph.class);
        Set<String> collections = new TreeSet<>();
        if (graph != null) {
            for (String path : paths(factory, domain, method, graph)) {
                collectPath(factory.getMetamodel(), domain, path, collections);
            }
            List<String> branches = branches(collections);
            if (branches.size() > 1) {
                findings.add(new Finding(Check.PARALLEL_ENTITY_GRAPH_COLLECTIONS, branches));
            }
        }
        return collections;
    }

    private static List<String> paths(EntityManagerFactory factory, Class<?> domain, Method method, EntityGraph graph) {
        if (graph.attributePaths().length > 0) {
            return Arrays.asList(graph.attributePaths());
        }
        String name = graph.value().isBlank() ? domain.getSimpleName() + "." + method.getName() : graph.value();
        List<String> paths = new ArrayList<>();
        if (isHibernate(factory)) {
            collectGraph(Hibernate.graphNodes(factory, name), "", paths);
            return paths;
        }
        EntityManager manager = factory.createEntityManager();
        try {
            collectGraph(manager.getEntityGraph(name).getAttributeNodes(), "", paths);
            return paths;
        } finally {
            manager.close();
        }
    }

    private static void collectGraph(List<AttributeNode<?>> nodes, String prefix, List<String> paths) {
        for (AttributeNode<?> node : nodes) {
            String path = prefix + node.getAttributeName();
            paths.add(path);
            for (Subgraph<?> subgraph : node.getSubgraphs().values()) {
                collectGraph(subgraph.getAttributeNodes(), path + ".", paths);
            }
        }
    }

    private static void collectPath(Metamodel metamodel, Class<?> domain, String path, Set<String> collections) {
        Class<?> type = domain;
        String prefix = "";
        for (String name : path.split("\\.")) {
            ManagedType<?> managed = metamodel.managedType(type);
            Attribute<?, ?> attribute = managed.getAttribute(name);
            prefix += name;
            if (attribute instanceof PluralAttribute<?, ?, ?> plural) {
                collections.add(prefix);
                type = plural.getElementType().getJavaType();
            } else {
                type = attribute.getJavaType();
            }
            prefix += ".";
        }
    }

    // Only the deepest plural paths matter. "orders" and "orders.items" form a single chain.
    private static List<String> branches(Set<String> paths) {
        return paths.stream()
                .filter(path -> paths.stream().noneMatch(other -> other.startsWith(path + ".")))
                .toList();
    }

    private static class Hibernate {
        // QueryEngine changed from a class to an interface within Hibernate 6.
        private static final Method HQL_TRANSLATOR = ClassUtils.getMethod(QueryEngine.class, "getHqlTranslator");
        private static final Method NAMED_OBJECTS = ClassUtils.getMethod(QueryEngine.class, "getNamedObjectRepository");

        static boolean isProvider(EntityManagerFactory factory) {
            return factory instanceof org.hibernate.SessionFactory;
        }

        static List<AttributeNode<?>> graphNodes(EntityManagerFactory factory, String name) {
            var graph = factory.unwrap(SessionFactoryImplementor.class).findEntityGraphByName(name);
            return graph == null ? List.of() : graph.getAttributeNodes();
        }

        static boolean inspectQuery(
                EntityManagerFactory factory,
                Class<?> domain,
                Method method,
                @Nullable Query query,
                Set<String> collections,
                List<Finding> findings) {
            QueryEngine engine = factory.unwrap(SessionFactoryImplementor.class).getQueryEngine();
            SqmQuerySpec<?> spec = querySpec(engine, resolveHql(engine, domain, method, query));
            if (spec == null || spec.getRoots().size() != 1) {
                return false;
            }
            var root = spec.getRoots().iterator().next();
            if (!domain.equals(root.getJavaType())) {
                return false;
            }
            Set<String> joins = new TreeSet<>();
            collectFetches(root, "", joins);
            boolean parallelGraph = branches(collections).size() > 1;
            collections.addAll(joins);
            List<String> paths = branches(collections);
            if (paths.size() > 1 && (!parallelGraph || branches(joins).size() > 1)) {
                findings.add(new Finding(Check.PARALLEL_FETCH_JOINS, paths));
            }
            return spec.getFetchExpression() != null || spec.getOffsetExpression() != null;
        }

        private static @Nullable SqmQuerySpec<?> querySpec(QueryEngine engine, @Nullable String hql) {
            if (hql == null
                    || !(ReflectionUtils.invokeMethod(HQL_TRANSLATOR, engine) instanceof HqlTranslator translator)
                    || !(translator.translate(hql, null) instanceof SqmSelectStatement<?> select)) {
                return null;
            }
            return select.getQueryPart() instanceof SqmQuerySpec<?> spec ? spec : null;
        }

        private static @Nullable String resolveHql(
                QueryEngine engine, Class<?> domain, Method method, @Nullable Query query) {
            if (query != null && !query.value().isBlank()) {
                return query.value();
            }
            String name = query != null && !query.name().isBlank()
                    ? query.name()
                    : domain.getSimpleName() + "." + method.getName();
            if (!(ReflectionUtils.invokeMethod(NAMED_OBJECTS, engine) instanceof NamedObjectRepository named)) {
                return null;
            }
            var memento = named.getSqmQueryMemento(name);
            return memento == null ? null : memento.getHqlString();
        }

        private static void collectFetches(SqmFrom<?, ?> from, String prefix, Set<String> joins) {
            for (var join : from.getSqmJoins()) {
                if (join instanceof SqmAttributeJoin<?, ?> attribute && attribute.isFetched()) {
                    String path = prefix + attribute.getAttribute().getName();
                    if (attribute.getAttribute().isCollection()) {
                        joins.add(path);
                    }
                    collectFetches(join, path + ".", joins);
                }
            }
        }
    }
}
