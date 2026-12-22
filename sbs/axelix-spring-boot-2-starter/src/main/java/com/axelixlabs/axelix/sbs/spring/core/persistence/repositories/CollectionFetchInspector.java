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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import javax.persistence.AttributeNode;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.Subgraph;
import javax.persistence.metamodel.Attribute;
import javax.persistence.metamodel.ManagedType;
import javax.persistence.metamodel.Metamodel;
import javax.persistence.metamodel.PluralAttribute;

import antlr.RecognitionException;
import antlr.TokenStreamException;
import antlr.collections.AST;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.hql.internal.antlr.HqlTokenTypes;
import org.hibernate.hql.internal.ast.HqlParser;
import org.hibernate.hql.internal.ast.util.ASTUtil;
import org.jspecify.annotations.Nullable;

import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.util.ClassUtils;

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
            Hibernate.inspectQuery(factory, domain, method, query, collections, findings);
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
            if (attribute instanceof PluralAttribute<?, ?, ?>) {
                collections.add(prefix);
                type = ((PluralAttribute<?, ?, ?>) attribute).getElementType().getJavaType();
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
                .collect(Collectors.toUnmodifiableList());
    }

    private static class Hibernate {
        static boolean isProvider(EntityManagerFactory factory) {
            return factory instanceof org.hibernate.SessionFactory;
        }

        static List<AttributeNode<?>> graphNodes(EntityManagerFactory factory, String name) {
            var graph = factory.unwrap(SessionFactoryImplementor.class).findEntityGraphByName(name);
            return graph == null ? List.of() : graph.getAttributeNodes();
        }

        static void inspectQuery(
                EntityManagerFactory factory,
                Class<?> domain,
                Method method,
                @Nullable Query query,
                Set<String> collections,
                List<Finding> findings) {
            String hql = resolveHql(factory, domain, method, query);
            if (hql == null || hql.contains("#{")) {
                return;
            }
            Set<String> joins = fetches(factory.getMetamodel(), domain, hql);
            if (joins.isEmpty()) {
                return;
            }
            boolean parallelGraph = branches(collections).size() > 1;
            collections.addAll(joins);
            List<String> paths = branches(collections);
            if (paths.size() > 1 && (!parallelGraph || branches(joins).size() > 1)) {
                findings.add(new Finding(Check.PARALLEL_FETCH_JOINS, paths));
            }
        }

        private static @Nullable String resolveHql(
                EntityManagerFactory factory, Class<?> domain, Method method, @Nullable Query query) {
            if (query != null && !query.value().isBlank()) {
                return query.value();
            }
            String name = query != null && !query.name().isBlank()
                    ? query.name()
                    : domain.getSimpleName() + "." + method.getName();
            // Hibernate 5 exposes named HQL through this deprecated API without opening a session.
            var definition = factory.unwrap(SessionFactoryImplementor.class).getNamedQuery(name);
            return definition == null ? null : definition.getQueryString();
        }

        // Hibernate 5 exposes the original join paths and aliases in the HQL syntax tree.
        private static Set<String> fetches(Metamodel metamodel, Class<?> domain, String hql) {
            AST root = queryRoot(hql, domain, metamodel);
            if (root == null) {
                return Set.of();
            }
            AST alias = ASTUtil.findTypeInChildren(root, HqlTokenTypes.ALIAS);
            if (alias == null) {
                return Set.of();
            }
            Set<String> joins = new TreeSet<>();
            Map<String, String> prefixes = new HashMap<>();
            prefixes.put(alias.getText(), "");
            for (AST join = root.getNextSibling(); join != null; join = join.getNextSibling()) {
                if (join.getType() == HqlTokenTypes.RANGE) {
                    return Set.of();
                }
                if (ASTUtil.findTypeInChildren(join, HqlTokenTypes.FETCH) == null) {
                    continue;
                }
                AST dot = ASTUtil.findTypeInChildren(join, HqlTokenTypes.DOT);
                if (dot == null) {
                    continue;
                }
                String path = ASTUtil.getPathText(dot);
                int separator = path.indexOf('.');
                String prefix = prefixes.get(path.substring(0, separator));
                if (prefix == null) {
                    continue;
                }
                String resolved = prefix + path.substring(separator + 1);
                collectPath(metamodel, domain, resolved, joins);
                AST joinAlias = ASTUtil.findTypeInChildren(join, HqlTokenTypes.ALIAS);
                if (joinAlias != null) {
                    prefixes.put(joinAlias.getText(), resolved + ".");
                }
            }
            return joins;
        }

        private static @Nullable AST queryRoot(String hql, Class<?> domain, Metamodel metamodel) {
            HqlParser parser = HqlParser.getInstance(hql);
            try {
                parser.statement();
            } catch (RecognitionException | TokenStreamException e) {
                return null;
            }
            if (parser.getParseErrorHandler().getErrorCount() != 0
                    || parser.getAST().getType() != HqlTokenTypes.QUERY) {
                return null;
            }
            AST from = ASTUtil.findTypeInChildren(parser.getAST().getFirstChild(), HqlTokenTypes.FROM);
            AST root = from.getFirstChild();
            String entity = ASTUtil.getPathText(root.getFirstChild());
            return domain.getName().equals(entity)
                            || metamodel.entity(domain).getName().equals(entity)
                    ? root
                    : null;
        }
    }
}
