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
import java.sql.Blob;
import java.sql.Clob;
import java.sql.NClob;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Set;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Convert;
import jakarta.persistence.Converter;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumeratedValue;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.persistence.metamodel.Attribute;

import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Configuration;

import com.axelixlabs.axelix.common.contract.metadata.AssociationProblem;
import com.axelixlabs.axelix.common.contract.metadata.JpaEntities;
import com.axelixlabs.axelix.common.contract.metadata.MappedEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Integration tests for {@link AssociationInspector}. A real JPA persistence unit is bootstrapped over
 * the fixture entities, and the inspector is driven with the actual metamodel {@link Attribute}s and
 * mapping members it produces.
 *
 * @author Mikhail Polivakha
 * @author Nikita Kirillov
 */
class AssociationInspectorTest {

    private final ApplicationContextRunner jpaContextRunner = new ApplicationContextRunner()
            .withConfiguration(
                    AutoConfigurations.of(DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class))
            .withUserConfiguration(JpaTestConfiguration.class);

    @Nested
    class DetectProblems {

        @Test // GH-2034
        void shouldFlagOnlyTheIneffectiveSideOfALazyOneToOne() {
            jpaContextRunner.run(context -> {
                // given.
                EntityManagerFactory entityManagerFactory = context.getBean(EntityManagerFactory.class);

                // when.
                JpaEntities profile = new EntityMappingScanner(entityManagerFactory).scan();

                // then.
                assertThat(entity(profile, "Customer").getFlaggedAssociations())
                        .singleElement()
                        .satisfies(flagged -> {
                            assertThat(flagged.getAssociation().getField()).isEqualTo("order");
                            assertThat(flagged.getMapping())
                                    .isEqualTo("@OneToOne(mappedBy = \"billingCustomer\", fetch = FetchType.LAZY)");
                            assertThat(flagged.getProblems())
                                    .containsExactly(AssociationProblem.INEFFECTIVE_LAZY_ONE_TO_ONE);
                        });
                assertThat(entity(profile, "Order").getFlaggedAssociations())
                        .noneMatch(
                                flagged -> flagged.getAssociation().getField().equals("billingCustomer"));
            });
        }

        @Test
        void shouldDetectAssociationReadByToString() {
            jpaContextRunner.run(context -> {
                // given.
                EntityManagerFactory entityManagerFactory = context.getBean(EntityManagerFactory.class);

                // when.
                JpaEntities profile = new EntityMappingScanner(entityManagerFactory).scan();

                // then. tagSet is read by Order.toString() and has no other mapping problem.
                assertThat(entity(profile, "Order").getFlaggedAssociations())
                        .filteredOn(
                                flagged -> flagged.getAssociation().getField().equals("tagSet"))
                        .singleElement()
                        .extracting(flagged -> Set.copyOf(flagged.getProblems()))
                        .isEqualTo(Set.of(AssociationProblem.ACCESSED_IN_TO_STRING));
            });
        }
    }

    @Nested
    class RenderMapping {

        @Test
        void shouldRenderFetchTypeForEagerToOne() {
            // given / when / then.
            jpaContextRunner.run(context -> assertThat(
                            inspect(context, Order.class, "customer").renderMapping())
                    .isEqualTo("@ManyToOne(fetch = FetchType.EAGER)"));
        }

        @Test
        void shouldRenderMappedByAndCascadeAndCollectionElement() {
            // given / when / then.
            jpaContextRunner.run(
                    context -> assertThat(inspect(context, Order.class, "items").renderMapping())
                            .isEqualTo(
                                    "@OneToMany(mappedBy = \"order\", fetch = FetchType.EAGER, cascade = CascadeType.ALL) List<OrderItem>"));
        }

        @Test
        void shouldRenderListBackedManyToMany() {
            // given / when / then.
            jpaContextRunner.run(
                    context -> assertThat(inspect(context, Order.class, "tags").renderMapping())
                            .isEqualTo("@ManyToMany List<Tag>"));
        }

        @Test
        void shouldRenderJoinColumnForUnidirectionalOneToMany() {
            // given / when / then.
            jpaContextRunner.run(context -> assertThat(
                            inspect(context, Order.class, "shipments").renderMapping())
                    .isEqualTo("@OneToMany @JoinColumn(name = \"owner_id\") List<Shipment>"));
        }
    }

    @Test
    void shouldFlagOnlyPersistentLegacyDateAndTimeAttributes() {
        jpaContextRunner.run(context -> {
            // given.
            EntityManagerFactory entityManagerFactory = context.getBean(EntityManagerFactory.class);

            // when.
            JpaEntities profile = new EntityMappingScanner(entityManagerFactory).scan();

            // then.
            assertThat(entity(profile, "Order").getLegacyTemporalAttributes())
                    .containsExactly("createdAt", "deliveryDate", "pickupTime", "scheduledAt");
            assertThat(entity(profile, "Shipment").getLegacyTemporalAttributes())
                    .containsExactly("shippedAt");
            assertThat(entity(profile, "OrderEvent").getLegacyTemporalAttributes())
                    .isEmpty();
        });
    }

    @Test
    void shouldUseJpaEnumDefaultsWhenHibernateMappingsAreUnavailable() {
        jpaContextRunner.run(context -> {
            // given.
            EntityManagerFactory factory = mock(EntityManagerFactory.class);
            when(factory.getMetamodel())
                    .thenReturn(context.getBean(EntityManagerFactory.class).getMetamodel());
            when(factory.unwrap(SessionFactoryImplementor.class)).thenThrow(PersistenceException.class);

            // when.
            JpaEntities profile = new EntityMappingScanner(factory).scan();

            // then.
            assertThat(entity(profile, "Order").getOrdinalEnumAttributes())
                    .containsExactly("ordinalStatus", "status", "unannotatedStatus");
        });
    }

    @Test
    void shouldScanEveryEntityWithItsExpectedProblems() {
        jpaContextRunner.run(context -> {
            // given.
            EntityManagerFactory entityManagerFactory = context.getBean(EntityManagerFactory.class);

            // when.
            JpaEntities profile = new EntityMappingScanner(entityManagerFactory).scan();

            // then. every mapped entity is detected, ordered by name.
            assertThat(profile.getEntities())
                    .extracting(MappedEntity::getName)
                    .map(s -> s.substring("AssociationInspectorTest$".length())) // removing prefix
                    .containsExactly("Customer", "LombokOrder", "Order", "OrderEvent", "OrderItem", "Shipment", "Tag");

            // Order carries exactly the problems detected across its associations.
            MappedEntity order = entity(profile, "Order");
            assertThat(order.getTable()).isEqualTo("orders");
            assertThat(order.getOrdinalEnumAttributes())
                    .containsExactly("ordinalStatus", "status", "unannotatedStatus");
            assertThat(order.getAssociationsCount()).isEqualTo(11);
            assertThat(order.getFlaggedAssociations())
                    .extracting(
                            flagged -> flagged.getAssociation().getField(),
                            flagged -> Set.copyOf(flagged.getProblems()))
                    .containsExactlyInAnyOrder(
                            tuple(
                                    "customer",
                                    Set.of(
                                            AssociationProblem.EAGER_FETCHING,
                                            AssociationProblem.ACCESSED_IN_TO_STRING)),
                            tuple("coCustomer", Set.of(AssociationProblem.EAGER_FETCHING)),
                            tuple("defaultFetchShipment", Set.of(AssociationProblem.EAGER_FETCHING)),
                            tuple("primaryShipment", Set.of(AssociationProblem.INEFFECTIVE_LAZY_ONE_TO_ONE)),
                            tuple(
                                    "items",
                                    Set.of(
                                            AssociationProblem.CASCADE_REMOVE_OR_ALL,
                                            AssociationProblem.EAGER_FETCHING)),
                            tuple("tags", Set.of(AssociationProblem.LIST_BACKED_MANY_TO_MANY)),
                            tuple("shipments", Set.of(AssociationProblem.UNIDIRECTIONAL_ONE_TO_MANY)),
                            tuple("tagSet", Set.of(AssociationProblem.ACCESSED_IN_TO_STRING)));

            // Both warnings are reported for the association read by Lombok-generated methods.
            assertThat(entity(profile, "LombokOrder").getFlaggedAssociations())
                    .extracting(
                            flagged -> flagged.getAssociation().getField(),
                            flagged -> Set.copyOf(flagged.getProblems()))
                    .containsExactly(tuple(
                            "customer",
                            Set.of(
                                    AssociationProblem.ACCESSED_IN_TO_STRING,
                                    AssociationProblem.ACCESSED_IN_EQUALS_OR_HASH_CODE)));

            // These entities have no flagged associations.
            assertThat(entity(profile, "OrderItem").getFlaggedAssociations()).isEmpty();
            assertThat(entity(profile, "OrderEvent").getFlaggedAssociations()).isEmpty();
            MappedEntity shipment = entity(profile, "Shipment");
            assertThat(shipment.getFlaggedAssociations()).isEmpty();
            assertThat(shipment.getOrdinalEnumAttributes()).containsExactly("status");
            assertThat(entity(profile, "Tag").getFlaggedAssociations()).isEmpty();
            assertThat(entity(profile, "Tag").getOrdinalEnumAttributes()).isEmpty();
        });
    }

    private static MappedEntity entity(JpaEntities profile, String name) {
        return profile.getEntities().stream()
                .filter(mappedEntity -> mappedEntity.getName().equals("AssociationInspectorTest$" + name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No mapped entity named " + name));
    }

    private static AssociationInspector inspect(ApplicationContext context, Class<?> entityType, String attribute) {
        EntityManagerFactory entityManagerFactory = context.getBean(EntityManagerFactory.class);
        Attribute<?, ?> jpaAttribute =
                entityManagerFactory.getMetamodel().entity(entityType).getAttribute(attribute);
        return new AssociationInspector(jpaAttribute, (AnnotatedElement) jpaAttribute.getJavaMember());
    }

    @Configuration(proxyBeanMethods = false)
    @EntityScan(basePackageClasses = Order.class)
    static class JpaTestConfiguration {}

    enum Status {
        CREATED
    }

    enum Channel {
        ONLINE;

        @EnumeratedValue
        final int code = 10;
    }

    enum Priority {
        HIGH
    }

    @Converter(autoApply = true)
    public static class PriorityConverter implements AttributeConverter<Priority, Integer> {

        @Override
        public Integer convertToDatabaseColumn(Priority priority) {
            return priority == null ? null : 10;
        }

        @Override
        public Priority convertToEntityAttribute(Integer code) {
            return code == null ? null : Priority.HIGH;
        }
    }

    @Entity
    @Table(name = "orders")
    static class Order {

        @Id
        private Long id;

        @Enumerated
        private Status status;

        @Enumerated(EnumType.ORDINAL)
        private Status ordinalStatus;

        @Enumerated(EnumType.STRING)
        private Status stringStatus;

        private Status unannotatedStatus;

        @Convert(converter = PriorityConverter.class)
        private Priority priority;

        private Channel channel;

        private java.sql.Date deliveryDate;
        private Time pickupTime;
        private Date createdAt;
        private Calendar scheduledAt;

        @Transient
        private Timestamp cachedAt;

        @ManyToOne
        private Customer customer;

        @OneToOne(fetch = FetchType.EAGER)
        private Customer coCustomer;

        @OneToOne(fetch = FetchType.LAZY)
        private Customer billingCustomer;

        @OneToOne(fetch = FetchType.LAZY)
        private Shipment primaryShipment;

        @OneToOne
        private Shipment defaultFetchShipment;

        @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
        private Customer manager;

        @OneToMany(mappedBy = "order", fetch = FetchType.EAGER, cascade = CascadeType.ALL)
        private List<OrderItem> items;

        @OneToMany(mappedBy = "order")
        private List<OrderEvent> events;

        @OneToMany
        @JoinColumn(name = "owner_id")
        private List<Shipment> shipments;

        @ManyToMany
        @JoinTable(name = "orders_tags_list")
        private List<Tag> tags;

        @ManyToMany
        @JoinTable(name = "orders_tags_set")
        private Set<Tag> tagSet;

        public Status getOrdinalStatus() {
            return ordinalStatus;
        }

        @Override
        public String toString() {
            return "Order{customer=" + customer + ", tagSet=" + tagSet + "}";
        }
    }

    @Entity
    @Table(name = "customers")
    static class Customer {

        @Id
        private Long id;

        @OneToOne(mappedBy = "billingCustomer", fetch = FetchType.LAZY)
        private Order order;
    }

    @Entity
    @Table(name = "order_items")
    static class OrderItem {

        @Id
        private Long id;

        @ManyToOne(fetch = FetchType.LAZY)
        private Order order;
    }

    @Entity
    @Table(name = "order_events")
    static class OrderEvent {

        private Instant occurredAt;
        private LocalDate eventDate;
        private LocalTime eventTime;
        private LocalDateTime recordedAt;
        private Blob attachment;
        private Clob description;
        private NClob notes;

        @Id
        private Long id;

        @ManyToOne(fetch = FetchType.LAZY)
        private Order order;
    }

    @Entity
    @Table(name = "shipments")
    static class Shipment {

        private Long id;

        private Status status;

        private Timestamp shippedAt;

        public Timestamp getShippedAt() {
            return shippedAt;
        }

        public void setShippedAt(Timestamp shippedAt) {
            this.shippedAt = shippedAt;
        }

        @Id
        public final Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        @Enumerated(EnumType.ORDINAL)
        public Status getStatus() {
            return status;
        }

        public void setStatus(Status status) {
            this.status = status;
        }
    }

    @Entity
    @Table(name = "tags")
    static class Tag {

        @Id
        private Long id;

        private Priority priority;
    }

    @Entity
    @Table(name = "lombok_orders")
    @ToString
    @EqualsAndHashCode
    static class LombokOrder {

        @Id
        private Long id;

        @ManyToOne(fetch = FetchType.LAZY)
        private Customer customer;
    }
}
