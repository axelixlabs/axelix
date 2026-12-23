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
package com.axelixlabs.axelix.sbs.spring.autoconfiguration.repositories;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.NamedAttributeNode;
import jakarta.persistence.NamedEntityGraph;
import jakarta.persistence.NamedQuery;
import jakarta.persistence.NamedSubgraph;
import jakarta.persistence.OneToMany;

import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.data.repository.NoRepositoryBean;

import com.axelixlabs.axelix.common.contract.metadata.JpaRepositoryCheck;
import com.axelixlabs.axelix.common.contract.metadata.JpaRepositoryFinding;
import com.axelixlabs.axelix.common.contract.metadata.JpaRepositoryProfile;
import com.axelixlabs.axelix.sbs.spring.autoconfiguration.AxelixInfoPropertiesAutoConfiguration;
import com.axelixlabs.axelix.sbs.spring.autoconfiguration.AxelixMasterProtocolAutoConfiguration;
import com.axelixlabs.axelix.sbs.spring.autoconfiguration.JpaRepositoryInspectionAutoConfiguration;
import com.axelixlabs.axelix.sbs.spring.autoconfiguration.LibraryInformationProviderAutoConfiguration;
import com.axelixlabs.axelix.sbs.spring.core.master.BasicRegistrationMetadataAssembler;
import com.axelixlabs.axelix.sbs.spring.core.persistence.repositories.Finding;
import com.axelixlabs.axelix.sbs.spring.core.persistence.repositories.Finding.Check;
import com.axelixlabs.axelix.sbs.spring.core.persistence.repositories.JpaRepositoryScanner;
import com.axelixlabs.axelix.sbs.spring.core.persistence.repositories.MethodProfile;
import com.axelixlabs.axelix.sbs.spring.core.persistence.repositories.MethodProfile.Source;
import com.axelixlabs.axelix.sbs.spring.core.persistence.repositories.RepositoryProfile;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link JpaRepositoryScanner}.
 *
 * @author Mikhail Polivakha
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class JpaRepositoryScannerTest {

    @Autowired
    private JpaRepositoryScanner scanner;

    @Autowired
    private EntityManagerFactory factory;

    @Test
    void includesInspectedRepositoriesInRegistration(@Autowired BasicRegistrationMetadataAssembler assembler) {
        // when.
        List<JpaRepositoryProfile> repositories = assembler
                .assemble()
                .getInsights()
                .getPersistenceInsights()
                .getJpaRepositories()
                .getRepositories();

        // then.
        assertThat(repositories)
                .extracting(JpaRepositoryProfile::getRepositoryInterface)
                .containsExactly(CustomerRepository.class.getName(), PurchaseRepository.class.getName());
        assertThat(repositories.get(0).getMethods())
                .filteredOn(method -> method.getName().equals("details"))
                .singleElement()
                .satisfies(method -> assertThat(method.getFindings())
                        .extracting(JpaRepositoryFinding::getCheck)
                        .containsExactly(
                                JpaRepositoryCheck.PARALLEL_FETCH_JOINS,
                                JpaRepositoryCheck.PAGINATION_WITH_COLLECTION_FETCH));
    }

    @Test
    void discoversRepositoryInterfacesAndOverloadsWithoutExecutingSql() {
        // given.
        var statistics = factory.unwrap(SessionFactory.class).getStatistics();
        long statements = statistics.getPrepareStatementCount();
        long sessions = statistics.getSessionOpenCount();

        // when.
        List<RepositoryProfile> profiles = scanner.scan();

        // then.
        assertThat(statistics.isStatisticsEnabled()).isTrue();
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(statements);
        assertThat(statistics.getSessionOpenCount()).isEqualTo(sessions);
        assertThat(profiles)
                .extracting(RepositoryProfile::repositoryInterface)
                .containsExactly(CustomerRepository.class.getName(), PurchaseRepository.class.getName());
        assertThat(profiles.get(0).domainType()).isEqualTo(Customer.class.getName());
        assertThat(profiles.get(0).methods())
                .filteredOn(m -> m.name().equals("findByRegion"))
                .extracting(MethodProfile::parameterTypes)
                .containsExactlyInAnyOrder(
                        List.of("java.lang.String"), List.of("java.lang.String", Pageable.class.getName()));
        assertThat(profiles.get(1).methods()).extracting(MethodProfile::name).containsExactly("findByIdIn");
    }

    @Test
    void resolvesGenericReturnTypesAgainstConcreteRepositories() {
        // when.
        RepositoryProfile repository = scanner.scan().stream()
                .filter(r -> r.repositoryInterface().equals(PurchaseRepository.class.getName()))
                .findFirst()
                .orElseThrow();

        // then.
        assertThat(repository.methods()).singleElement().satisfies(m -> {
            assertThat(m.source()).isEqualTo(Source.DERIVED);
            assertThat(m.returnType()).isEqualTo("java.util.List<" + Purchase.class.getName() + ">");
        });
    }

    @ParameterizedTest
    @MethodSource("querySources")
    void identifiesQuerySources(String name, Source expected) {
        // when.
        MethodProfile method = method(name);

        // then.
        assertThat(method.source()).isEqualTo(expected);
    }

    static Stream<Arguments> querySources() {
        return Stream.of(
                Arguments.of("nativeQuery", Source.NATIVE),
                Arguments.of("deleteByStatus", Source.CUSTOM),
                Arguments.of("deleteByIdIn", Source.NAMED),
                Arguments.of("deleteByName", Source.JPQL));
    }

    @Test
    void reportsBothParallelCollectionsAndPaginationOnRedeclaredCrudMethod() {
        // when.
        MethodProfile method = method("findAll");

        // then.
        assertThat(method.source()).isEqualTo(Source.BUILT_IN);
        assertThat(method.returnType()).isEqualTo(Page.class.getName() + "<" + Customer.class.getName() + ">");
        assertThat(method.findings())
                .extracting(Finding::check)
                .containsExactly(Check.PARALLEL_ENTITY_GRAPH_COLLECTIONS, Check.PAGINATION_WITH_COLLECTION_FETCH);
        assertThat(method.findings()).allSatisfy(f -> assertThat(f.paths()).containsExactly("orders", "tags"));
    }

    @Test
    void combinesAnEntityGraphWithAFetchJoin() {
        // when.
        MethodProfile method = method("combined");

        // then.
        assertThat(method.findings())
                .containsExactly(new Finding(Check.PARALLEL_FETCH_JOINS, List.of("orders", "tags")));
    }

    @Test
    void resolvesNamedQueriesThroughHibernate() {
        // when.
        MethodProfile method = method("history");

        // then.
        assertThat(method.source()).isEqualTo(Source.NAMED);
        assertThat(method.findings())
                .containsExactly(new Finding(Check.PARALLEL_FETCH_JOINS, List.of("orders", "tags")));
    }

    @Test
    void resolvesBranchesInsideANamedSubgraph() {
        // when.
        MethodProfile method = method("findByName");

        // then.
        assertThat(method.findings())
                .containsExactly(new Finding(
                        Check.PARALLEL_ENTITY_GRAPH_COLLECTIONS, List.of("orders.items", "orders.payments")));
    }

    @Test
    void resolvesFetchJoinAliasesAndCollectionPaginationEvenForLists() {
        // when.
        MethodProfile method = method("details");

        // then.
        assertThat(method.source()).isEqualTo(Source.JPQL);
        assertThat(method.findings())
                .extracting(Finding::check)
                .containsExactly(Check.PARALLEL_FETCH_JOINS, Check.PAGINATION_WITH_COLLECTION_FETCH);
        assertThat(method.findings().get(0).paths()).containsExactly("orders.items", "orders.payments");
    }

    @ParameterizedTest
    @ValueSource(strings = {"findFirstByRegion", "findTop10ByName", "limited"})
    void detectsLimitsOnFetchedCollections(String name) {
        // when.
        MethodProfile method = method(name);

        // then.
        assertThat(method.findings())
                .extracting(Finding::check)
                .containsExactly(Check.PAGINATION_WITH_COLLECTION_FETCH);
    }

    @ParameterizedTest
    @ValueSource(strings = {"deleteByRegion", "removeByName"})
    void reportsOnlyDerivedDeletes(String name) {
        // when.
        MethodProfile method = method(name);

        // then.
        assertThat(method.source()).isEqualTo(Source.DERIVED);
        assertThat(method.findings()).extracting(Finding::check).containsExactly(Check.DERIVED_DELETE);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "nested",
                "ordinary",
                "deleteByStatus",
                "toOneFetch",
                "multipleRoots",
                "nativeQuery",
                "deleteByName",
                "deleteByIdIn",
                "findByIdNotNull",
                "findByRegion"
            })
    void avoidsUnrelatedFindings(String name) {
        // when.
        List<MethodProfile> methods =
                customerMethods().stream().filter(m -> m.name().equals(name)).toList();

        // then.
        assertThat(methods)
                .isNotEmpty()
                .allSatisfy(m -> assertThat(m.findings()).isEmpty());
    }

    private MethodProfile method(String name) {
        return customerMethods().stream()
                .filter(m -> m.name().equals(name))
                .findFirst()
                .orElseThrow();
    }

    private List<MethodProfile> customerMethods() {
        return scanner.scan().stream()
                .filter(r -> r.repositoryInterface().equals(CustomerRepository.class.getName()))
                .findFirst()
                .orElseThrow()
                .methods();
    }

    @Configuration(proxyBeanMethods = false)
    @ImportAutoConfiguration({
        DataSourceAutoConfiguration.class,
        HibernateJpaAutoConfiguration.class,
        JpaRepositoryInspectionAutoConfiguration.class,
        AxelixInfoPropertiesAutoConfiguration.class,
        LibraryInformationProviderAutoConfiguration.class,
        AxelixMasterProtocolAutoConfiguration.class
    })
    @EnableJpaRepositories(considerNestedRepositories = true)
    @EntityScan(basePackageClasses = Customer.class)
    static class InternalTestConfig {}

    @Entity(name = "Customer")
    @NamedQuery(name = "Customer.deleteByIdIn", query = "select c from Customer c where c.id in :ids")
    @NamedQuery(name = "Customer.history", query = "select c from Customer c join fetch c.orders join fetch c.tags")
    @NamedEntityGraph(
            name = "history",
            attributeNodes = @NamedAttributeNode(value = "orders", subgraph = "details"),
            subgraphs =
                    @NamedSubgraph(
                            name = "details",
                            attributeNodes = {@NamedAttributeNode("items"), @NamedAttributeNode("payments")}))
    static class Customer {
        @Id
        Long id;

        String region;
        String name;

        @OneToMany
        Set<Purchase> orders;

        @ElementCollection
        Set<String> tags;

        @ManyToOne
        Customer parent;
    }

    @Entity(name = "Purchase")
    static class Purchase {
        @Id
        Long id;

        @ElementCollection
        Set<String> items;

        @ElementCollection
        Set<String> payments;
    }

    @NoRepositoryBean
    interface BaseRepository<T> extends JpaRepository<T, Long> {
        List<T> findByIdIn(List<Long> ids);
    }

    interface PurchaseRepository extends BaseRepository<Purchase> {}

    interface CustomerRepository extends JpaRepository<Customer, Long> {
        @Override
        @EntityGraph(attributePaths = {"tags", "orders"})
        Page<Customer> findAll(Pageable pageable);

        @EntityGraph("history")
        List<Customer> findByName(String name);

        @EntityGraph(attributePaths = "orders.items")
        Customer findFirstByRegion(String region);

        @EntityGraph(attributePaths = {"parent", "parent.parent"})
        List<Customer> findByIdNotNull(Pageable pageable);

        @Query("select c from Customer c join fetch c.orders o join fetch o.items left outer join fetch o.payments")
        List<Customer> details(Pageable pageable);

        @Query("select c from Customer c join fetch c.orders o join fetch o.items")
        List<Customer> nested();

        @Query("select c from Customer c join c.orders o join c.tags t")
        List<Customer> ordinary(Pageable pageable);

        @EntityGraph(attributePaths = "orders")
        List<Customer> findTop10ByName(String name);

        @Query("select c from Customer c join fetch c.orders order by c.id limit 10")
        List<Customer> limited();

        @Query("select c from Customer c join fetch c.parent p join fetch p.parent")
        List<Customer> toOneFetch(Pageable pageable);

        @Query("select c from Customer c join fetch c.orders, Purchase p where p.id = c.id")
        List<Customer> multipleRoots(Pageable pageable);

        @Query(value = "select * from customer", nativeQuery = true)
        List<Customer> nativeQuery(Pageable pageable);

        default void deleteByStatus(String status) {
            throw new UnsupportedOperationException();
        }

        long deleteByRegion(String region);

        void removeByName(String name);

        @Modifying
        @Query("delete from Customer c where c.name = :name")
        int deleteByName(String name);

        @EntityGraph(attributePaths = "tags")
        @Query("select c from Customer c join fetch c.orders")
        List<Customer> combined();

        List<Customer> history();

        List<Customer> deleteByIdIn(List<Long> ids);

        List<Customer> findByRegion(String region);

        Page<Customer> findByRegion(String region, Pageable page);
    }
}
