# Module 7: Spring Data LDAP Repositories

This module replaces hand-written queries with a Spring Data LDAP repository. It declares a `CustomerRepository`, uses it in Spring Boot through `@DataLdapTest` and in plain Spring through `@EnableLdapRepositories`, derives queries from method names and `@Query`, and serves customers over a small REST API.

**Guide:** [Spring Data LDAP Repositories](https://www.javanibble.com/spring-ldap-guides/ldap-repositories/) explains the concepts behind this module step by step.

## Table of Contents

- [Module 7: Spring Data LDAP Repositories](#module-7-spring-data-ldap-repositories)
  - [Table of Contents](#table-of-contents)
  - [The Domain](#the-domain)
  - [Test helpers](#test-helpers)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 1: Repositories](#section-1-repositories)
    - [Section 2: Derived Queries and @Query](#section-2-derived-queries-and-query)
    - [Section 3: A REST API on a Repository](#section-3-a-rest-api-on-a-repository)

## The Domain

| Class | What it does |
| --- | --- |
| [`Customer`](src/main/java/com/javanibble/directory/Customer.java) | An ODM `@Entry` that implements `Persistable<Name>`, so `save` can tell a new customer from an existing one; the country is read from the DN |
| [`CustomerRepository`](src/main/java/com/javanibble/directory/CustomerRepository.java) | An `LdapRepository<Customer>` with derived query methods and one `@Query` |
| [`CustomerController`](src/main/java/com/javanibble/directory/CustomerController.java) | `GET /api/customers/{username}` and `GET /api/customers?surname=...`, returning a `CustomerView` without the DN |
| [`CustomersApplication`](src/main/java/com/javanibble/directory/CustomersApplication.java) | The Spring Boot application; [`application.properties`](src/main/resources/application.properties) starts Boot's embedded LDAP server with the Example Bank data on a random port |

## Test helpers

[`TestDirectory`](src/test/java/com/javanibble/module_07/support/TestDirectory.java) starts an UnboundID in-memory directory for the one test that runs without Spring Boot. The other tests use Boot's embedded server.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-07` | 15 tests pass |
| Run one section | `mvn test -pl module-07 -Dtest='com.javanibble.module_07.section_01.*'` | 5 tests pass |
| Run one class | `mvn test -pl module-07 -Dtest=DerivedQueriesTest` | 6 tests pass |

## Sections

### Section 1: Repositories

#### What You Will Learn

[`CustomerRepositoryTest`](src/test/java/com/javanibble/module_07/section_01/CustomerRepositoryTest.java) uses [`CustomerRepository`](src/main/java/com/javanibble/directory/CustomerRepository.java) in a `@DataLdapTest` slice. You'll learn:

* `@DataLdapTest` starts only the LDAP part of the application: the embedded server, `LdapTemplate` and the repositories. `@ContextConfiguration` points it at the application class, which lives in another package (lines 29-31 of the test).
* The id is the DN. `findById` takes the relative DN (lines 38-40).
* `findAll()` searches the whole tree. It ignores the `@Entry` base and returns Olivia from `ou=closed` as well, so there are seven customers (lines 44-48).
* `save` creates or updates, depending on `isNew()`. `Customer` implements `Persistable` and sets `isNew` only in its factory method (lines 54-61 and 70-73 of `Customer`). The test saves Noah and then changes his e-mail address (lines 54-63). `@DirtiesContext` gives the next test a fresh directory (line 52).
* There is no paging or sorting. `LdapRepository` does not extend `PagingAndSortingRepository` (lines 67-68); Module 11 pages with request controls instead.

Overall, a repository gives you finding and saving for free, but `findAll()` and `count()` cover the whole tree, not just the `@Entry` base.

[`PlainSpringRepositoriesTest`](src/test/java/com/javanibble/module_07/section_01/PlainSpringRepositoriesTest.java) uses the same repository without Spring Boot. You'll learn:

* `@EnableLdapRepositories` scans for repository interfaces. It needs only an `LdapTemplate` bean (lines 30-37).
* The repository behaves the same as under Boot (lines 49-50).

Overall, Spring Data LDAP is plain Spring; Boot only adds the configuration.

### Section 2: Derived Queries and @Query

#### What You Will Learn

[`DerivedQueriesTest`](src/test/java/com/javanibble/module_07/section_02/DerivedQueriesTest.java) runs the query methods of [`CustomerRepository`](src/main/java/com/javanibble/directory/CustomerRepository.java). You'll learn:

* A method name becomes a filter. `findByUsername` matches `uid`, the attribute behind the field, and returns an `Optional` (line 20 of the repository, lines 38-39 of the test). Derived queries do use the `@Entry` base, so Olivia is not found.
* A multi-valued attribute matches any value, but a `String` field holds only the first. Liam is found by his work address, and his `email` is still his first address (lines 44-47).
* `StartingWith` and `Like` build wildcard filters. `Like` passes your `*` through (lines 24-26 of the repository, lines 52-55 of the test).
* `Not` negates a condition (line 28 of the repository, lines 60-61 of the test).
* `@Query` takes a filter with placeholders. `findByLogin` matches a username or an e-mail address, and the placeholder is escaped, so `*` finds nobody (lines 31-32 of the repository, lines 66-68 of the test).
* `findAll(LdapQuery)` runs any query built with the query builder (lines 73-75).

Overall, derived queries cover the simple cases; use `@Query` or an `LdapQuery` for anything else. Not every Spring Data keyword is supported: `In`, for example, is not.

### Section 3: A REST API on a Repository

#### What You Will Learn

[`CustomerControllerTest`](src/test/java/com/javanibble/module_07/section_03/CustomerControllerTest.java) calls [`CustomerController`](src/main/java/com/javanibble/directory/CustomerController.java) through `MockMvcTester` in a full `@SpringBootTest`. You'll learn:

* An `Optional` from the repository maps straight to a response. `ResponseEntity.of` returns 200 with the customer or 404 when it is empty (line 36 of the controller, lines 33-43 of the test).
* The search endpoint returns a JSON array of matching customers (line 41 of the controller, lines 48-51 of the test).
* The controller returns a view, not the entity. `CustomerView` has no DN, so the directory structure is not exposed (lines 45-49 of the controller, lines 56-57 of the test).

Overall, a repository makes a small read-only directory API only a few lines of code.
