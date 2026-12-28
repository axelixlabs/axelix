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
package com.axelixlabs.axelix.sbs.spring.core.persistence.entities;

import java.lang.reflect.AnnotatedElement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;

import jakarta.persistence.Convert;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumeratedValue;
import jakarta.persistence.Table;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.EntityType;

import org.springframework.util.ClassUtils;

import com.axelixlabs.axelix.common.contract.metadata.Association;
import com.axelixlabs.axelix.common.contract.metadata.FlaggedAssociation;
import com.axelixlabs.axelix.common.contract.metadata.JpaEntities;
import com.axelixlabs.axelix.common.contract.metadata.MappedEntity;
import com.axelixlabs.axelix.sbs.spring.core.persistence.entities.EntityInspector.AssociationInspection;
import com.axelixlabs.axelix.sbs.spring.core.persistence.entities.EntityInspector.EntityInspection;

/**
 * Scans the JPA metamodel of an {@link EntityManagerFactory} to build the {@link JpaEntities}: every
 * mapped entity together with the problems detected in its mappings.
 *
 * <p>The scan works with any JPA provider. With Hibernate, it uses the resolved mappings to
 * identify ordinal enums and ineffective lazy one-to-one associations.
 *
 * @author Mikhail Polivakha
 * @author Nikita Kirillov
 */
public class EntityMappingScanner {

    private static final Set<Class<?>> LEGACY_TEMPORAL_TYPES = Set.of(
            java.sql.Date.class,
            java.sql.Time.class,
            java.sql.Timestamp.class,
            java.util.Date.class,
            java.util.Calendar.class);

    private final EntityManagerFactory entityManagerFactory;
    private final EntityInspector entityInspector;
    private final BiPredicate<EntityType<?>, Attribute<?, ?>> ordinalEnum;

    public EntityMappingScanner(EntityManagerFactory entityManagerFactory) {
        this.entityManagerFactory = entityManagerFactory;
        HibernateMappingChecks hibernate = ClassUtils.isPresent(
                        "org.hibernate.engine.spi.SessionFactoryImplementor",
                        getClass().getClassLoader())
                ? HibernateMappingChecks.create(entityManagerFactory)
                : null;
        this.entityInspector = new EntityInspector(
                hibernate == null ? (entity, attribute) -> false : hibernate::isIneffectiveLazyOneToOne);
        this.ordinalEnum =
                hibernate == null ? (entity, attribute) -> isOrdinalByJpaRules(attribute) : hibernate::isOrdinal;
    }

    /**
     * @return the map of every mapped entity, ordered by entity name, with the mapping problems
     *     detected inside each.
     */
    public JpaEntities scan() {
        List<MappedEntity> entities = new ArrayList<>();

        for (EntityType<?> entityType : entityManagerFactory.getMetamodel().getEntities()) {
            entities.add(scanEntity(entityType));
        }

        entities.sort(Comparator.comparing(MappedEntity::getName));
        return new JpaEntities().entities(entities);
    }

    private MappedEntity scanEntity(EntityType<?> entityType) {
        String entityName = entityType.getName();
        EntityInspection inspection = entityInspector.inspect(entityType);
        List<FlaggedAssociation> flagged = new ArrayList<>();

        for (AssociationInspection associationInspection : inspection.flaggedAssociations()) {
            Association association = new Association().entity(entityName).field(associationInspection.name());
            flagged.add(new FlaggedAssociation()
                    .association(association)
                    .mapping(associationInspection.mapping())
                    .problems(List.copyOf(associationInspection.problems())));
        }

        return new MappedEntity()
                .name(entityName)
                .table(resolveTable(entityType.getJavaType(), entityName))
                .associationsCount(inspection.associationsCount())
                .flaggedAssociations(flagged)
                .ordinalEnumAttributes(findOrdinalEnumAttributes(entityType))
                .legacyTemporalAttributes(findLegacyTemporalAttributes(entityType));
    }

    private static List<String> findLegacyTemporalAttributes(EntityType<?> entityType) {
        return entityType.getAttributes().stream()
                .filter(attribute -> LEGACY_TEMPORAL_TYPES.contains(attribute.getJavaType()))
                .map(Attribute::getName)
                .sorted()
                .toList();
    }

    private List<String> findOrdinalEnumAttributes(EntityType<?> entityType) {
        return entityType.getAttributes().stream()
                .filter(attribute -> attribute.getJavaType().isEnum())
                .filter(attribute -> ordinalEnum.test(entityType, attribute))
                .map(Attribute::getName)
                .sorted()
                .toList();
    }

    private static boolean isOrdinalByJpaRules(Attribute<?, ?> attribute) {
        if (!(attribute.getJavaMember() instanceof AnnotatedElement member)) {
            return false;
        }
        if (Arrays.stream(attribute.getJavaType().getDeclaredFields())
                .anyMatch(field -> field.isAnnotationPresent(EnumeratedValue.class))) {
            return false;
        }
        Enumerated enumerated = member.getAnnotation(Enumerated.class);
        if (enumerated != null) {
            return enumerated.value() == EnumType.ORDINAL;
        }
        Convert convert = member.getAnnotation(Convert.class);
        return convert == null || convert.disableConversion();
    }

    private static String resolveTable(Class<?> javaType, String entityName) {
        Table table = javaType.getAnnotation(Table.class);
        if (table != null && !table.name().isEmpty()) {
            return table.name();
        }
        return entityName;
    }
}
