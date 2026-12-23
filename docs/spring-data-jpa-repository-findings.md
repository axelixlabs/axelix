# Spring Data JPA repository findings

Internal design draft for the starter, Master and UI. The numbers refer to the original shortlist.
Checks 1–4 and 9 are in scope. Checks 5–8 are candidates for discussion.

## What the developer sees

Under **Spring Framework → Repositories**, list repositories with findings first. Filter by repository,
domain type, method or check. Expand a method to see the evidence, consequence and suggested change.
Link the domain type to Entities Map. Keep Transaction Control as the source of observed pagination events.

| Check | Suggested label                        | Evidence to show                                                              |
| ----- | -------------------------------------- | ----------------------------------------------------------------------------- |
| 1     | Parallel collections in entity graph   | Graph name if present, independent collection paths                           |
| 2     | Parallel collection fetch joins        | Query source, root and fetched paths                                          |
| 3     | Pagination with a collection fetch     | Collection path, limit source, Hibernate version and known fallback behavior  |
| 4     | Derived delete loads matching entities | Derived method, domain type and return type                                   |
| 9     | Caller does not use page totals        | Caller, line if available, operations on the result and suggested return type |

Example method detail for checks 1 and 3

> **UserRepository.findByStatus(Status, Pageable) → Page<User>**
>
> **Parallel collections in entity graph** · Potential performance issue
>
> The graph requests `User.orders` and `User.addresses`. If Hibernate joins both, a user with
> 10 orders and 5 addresses produces 50 SQL rows. Fetch one collection separately.
>
> **Pagination with a collection fetch** · Potential performance issue
>
> This method accepts `Pageable`. On affected Hibernate versions, a paged call that joins
> `orders` may read every matching row before selecting the page. Consider paging user IDs first.

Use the repository interface and full method signature to distinguish overloads. Include the check,
source and affected paths or caller in the finding. Send structured evidence so Master can localize
the explanation. Group repeated evidence under the method. If a method is only partially inspected,
show which checks were skipped. A skipped check cannot establish that the method is safe.

## What the starter inspects

Discover Spring Data JPA repository interfaces and their domain types from Spring Data metadata.
Resolve each against its own persistence unit. Include redeclared methods with annotations, such as
`findAll(Pageable)`. Skip unrelated Spring Data stores. Inspect declarations without executing queries.

### 1 and 2. Parallel collection fetches

Both checks answer the same question. Can one root row expand independently along two collection paths?

```java
@EntityGraph(attributePaths = {"orders", "addresses"})
List<User> findByStatus(Status status);

@Query("""
    select u from User u
    left join fetch u.orders
    left join fetch u.addresses
    where u.status = :status
    """)
List<User> findWithDetailsByStatus(@Param("status") Status status);
```

1. For **entity graphs**, resolve ad hoc paths or a named graph and its subgraphs. Use the JPA
   metamodel to identify plural attributes, including element collections. The graph requests data.
   The provider may load it in separate statements, so report a risk.
2. For **JPQL/HQL**, walk the query's fetch joins and resolve aliases to paths. A regular join
   alone does not count as a fetch. Inspect each query root separately.
3. Build a tree of resolved paths for each root. Flag a branch point when at least two different
   outgoing branches each contain a plural attribute below that point, including the outgoing edge.
   Deduplicate identical paths. Apply the same test to a combined graph and query when both are known.

| Fetched paths                      | Expected result                                   |
| ---------------------------------- | ------------------------------------------------- |
| `orders`, `addresses`              | Flag two independent collections on the user      |
| `orders.items`, `orders.payments`  | Flag two independent collections on each order    |
| `orders`, `orders.items`           | Skip for this check, one nested chain             |
| `orders.customer`, `orders.seller` | Skip when both branches after `orders` are to-one |
| `department`, `manager`            | Skip when both are to-one                         |

Suggest splitting the fetch or using batch/subselect fetching for one branch. Hibernate can also
reject simultaneous bag fetches. Only mention that risk when the bag mappings are known. A Java
`List` alone is insufficient evidence. Switching to `Set` leaves the row multiplication intact.

### 3. Pagination with a collection fetch

Reuse the resolved paths. One fetched collection is enough. Look for a `Pageable` parameter
even on `List` or `Slice` methods, a derived `First` or `Top` limit, or an explicit query limit.
Changing `Page` to `Slice` still limits results and cannot fix this problem.

- A declaration only shows that pagination is possible. The caller can pass `Pageable.unpaged()`.
- On affected configurations Hibernate may paginate in memory or fail if
  `hibernate.query.fail_on_pagination_over_collection_fetch` is enabled. Hibernate 7.4 supports
  database pagination for collection fetch joins on dialects supporting limits and offsets in
  subqueries. Suppress the in-memory warning when the safe translation is known to apply.
- Only show **Observed in memory** when a runtime event can be attributed to this invocation.
  A transaction can call several repositories. Its warning alone cannot identify the responsible one.

Recommend selecting an ordered page of root IDs, fetching the associations for those IDs and restoring
the original order. Test paged and unpaged calls, a to-one fetch, and an ordinary non-fetch join.

**Hibernate implementation notes for checks 2 and 3**

For Hibernate 6 and 7, translate resolved HQL through `QueryEngine.getHqlTranslator().translate(...)`.
Inspect the Semantic Query Model (SQM) from the select roots via `getSqmJoins()` and
`SqmAttributeJoin.isFetched()`. Read pagination supplied by Spring Data separately from the query tree.
Hibernate 5.6 needs a separate adapter for the legacy query translator and AST. Its
`containsCollectionFetches()` can help with check 3, but check 2 also needs the actual paths.
Keep Hibernate internals in the version-specific starters. Skip native SQL, unresolved templates
and unsupported query forms for this analysis. Never fail application startup over an inspection.

### 4. Derived deletes

```java
long deleteByCreatedAtBefore(Instant cutoff);
```

For a confirmed derived query, parse the method with Spring Data's `PartTree` and check `isDelete()`.
Cover `deleteBy…` and `removeBy…`. Exclude base CRUD methods, custom implementations, declared
queries and named queries. A method name alone cannot tell which implementation Spring Data selected.

Spring Data loads matching entities and removes them individually so callbacks such as `@PreRemove`
can run. Even a method returning only a count can consume substantial memory. Show an advisory
for potentially large deletes. Avoid predicting the exact number of SQL round trips because of batching.

Suggest bulk JPQL deletion only when callers can forgo returned entities, per-entity callbacks and
JPA remove cascades. Account for stale managed entities after bulk DML. Test a derived delete against
an explicit `@Modifying @Query("delete …")` with a similar method name.

### 9. Caller does not use page totals

Spring Data can skip the count when it can infer the total. A `Page` return type alone says little
about the cost or whether totals are necessary. Attach this suggestion to a specific caller.

| What the caller does                                                               | Suggestion                                              |
| ---------------------------------------------------------------------------------- | ------------------------------------------------------- |
| `repo.findByStatus(s, p).getContent()`                                             | A `List<User>` query accepting the same `Pageable`      |
| Reads content and `hasNext()`                                                      | A `Slice<User>` query, typically fetching one extra row |
| Reads `getTotalPages()` or `getTotalElements()`                                    | No finding                                              |
| Returns the page, serializes it, stores it in a field or passes it to unknown code | Usage unknown, skip                                     |

If another caller needs totals, suggest a separate query method for the identified caller. Avoid
changing a shared signature based on a single use. Start with immediate `getContent()` calls.
Support locals with several consumers only once every use can be accounted for.

## Candidates for discussion

In the HQL examples, `OrderEntity` maps the elements of `User.orders` and `OrderEntity.user` points back to the user.

### 5. Filtering the fetched collection

```hql
select u from User u
join fetch u.orders o
where o.status = 'PAID'
```

Suppose Alice has one paid order and two unpaid orders. In a fresh persistence context, Hibernate
can initialize `alice.orders` with just the paid order. Later, `alice.getOrders().size()` can return
**1** without another query. If the caller expects all three orders, the loaded object is misleading.

If the goal is **users with at least one paid order, including all their orders**, separate the
condition that selects users from the join that loads the collection.

```hql
select u from User u
join fetch u.orders
where exists (
    select 1 from OrderEntity o where o.user = u and o.status = 'PAID'
)
```

If the caller wants **paid orders only**, query orders or project the subset into a DTO.
To detect the risk, resolve predicate references to the fetched plural join in the SQM.
Skip predicates on the root or on an independent alias used only inside `exists`.

### 6. Counting joined rows instead of distinct roots

```hql
select count(u) from User u join u.orders o where o.status = 'PAID'
```

Alice has three paid orders and Bob has one. The join yields four rows, so this returns **4**.
There are **2** users. For a page of distinct users, that count can give the wrong total. Use
`count(distinct u.id)` for a simple ID or count users with a matching `exists` predicate.
Replacing `count(u)` with `count(*)` would still count four rows.

Start with explicit `@Query(countQuery = …)` where the content selects distinct roots and the count
counts a non-distinct root across a multiplying join. Skip grouped counts, counts of child rows,
already distinct counts and joins known to produce at most one match. Standalone row counts can
be intentional. The key distinction from check 5 is that an ordinary join is enough here.

### 7 and 8. Recognizing existence and count operations in callers

| Check | Caller expression                   | Candidate replacement                                 |
| ----- | ----------------------------------- | ----------------------------------------------------- |
| 7     | `repo.countByStatus(s) > 0`         | `repo.existsByStatus(s)`                              |
| 7     | `repo.countByStatus(s) == 0`        | `!repo.existsByStatus(s)`                             |
| 8     | `repo.findByEmail(e).isPresent()`   | `repo.existsByEmail(e)` if email is unique            |
| 8     | `repo.findAllByStatus(s).isEmpty()` | `!repo.existsByStatus(s)`                             |
| 8     | `repo.findAllByStatus(s).size()`    | `repo.countByStatus(s)` with compatible numeric types |

An existence query can stop at the first match. A count avoids materializing matching entities.
Preserve semantics. A single-result lookup may deliberately fail on duplicates. A limited list's
size describes the current window. A join can produce duplicate rows that Hibernate removes from
the entity result. Skip locked queries, custom queries and cases where equivalent predicates or
cardinality cannot be established. Test `countByStatus(s) > 5` and `findTop10ByStatus(s).size()` as negatives.

**Shared implementation for 7, 8 and 9**

1. Index recognized repository methods by declaring interface, method name and JVM descriptor.
   Resolve inherited methods when the receiver is known. Scan application caller bytecode with
   Spring ASM, starting with direct calls in application beans.
2. Track the returned value and its immediate consumer in the same basic block. For example,
   `javac` can compile a positive long count check to `INVOKEINTERFACE → LCONST_0 → LCMP → IFLE`
   where the branch goes to the false case. Interpret the comparison and branch direction.
   For a list, check that the repository result is the receiver of `List.size()` or `isEmpty()`.
3. Reuse the class-reading approach in `MethodBodyReadingMethodVisitor`. Its current sets of
   calls lose ordering and receiver identity, so use a separate visitor. Skip ambiguous control
   flow and escaping values. Never infer usage from two unrelated calls in the same method.
4. Report the caller class, method, optional line number and matched operation. Test both direct
   calls and a method that checks a different list while returning the repository result unchanged.

## References

- [Hibernate HQL guide on fetch joins, restrictions and pagination](https://docs.hibernate.org/orm/7.4/querylanguage/html_single/)
- [Hibernate HQL translator](https://docs.hibernate.org/orm/6.6/javadocs/org/hibernate/query/hql/HqlTranslator.html)
- [Spring Data JPA query methods, entity graphs and derived deletes](https://docs.spring.io/spring-data/jpa/reference/jpa/query-methods.html)
- [Spring Data pagination and return types](https://docs.spring.io/spring-data/jpa/reference/repositories/query-methods-details.html)
- [Spring Data count elision](https://docs.spring.io/spring-data/commons/docs/current/api/org/springframework/data/support/PageableExecutionUtils.html)
