# Directory Programming with Spring LDAP

![Java](https://img.shields.io/badge/Java-26-orange)
![Spring LDAP](https://img.shields.io/badge/Spring%20LDAP-4.2.1-brightgreen)
![Maven](https://img.shields.io/badge/Maven-3.9-blue)
![License: MIT](https://img.shields.io/badge/License-MIT-yellow)

A hands-on course in Spring LDAP, made of runnable examples. Each module is a Maven module, and each section is a test package. Every concept is a test you can run, read and change. The course starts with a first directory search in plain JNDI and ends with a complete customer directory REST API. On the way it covers queries, writes, object-directory mapping, Spring Data repositories, authentication, testing, paging, transactions, LDIF and Spring Security.

All examples work on one directory: the Example Bank, with customers in the Netherlands and Germany, a service account for online banking, customer segments as groups, and one closed account. Every module runs against an in-memory UnboundID directory started by the tests, so there is nothing to install apart from a JDK and Maven. The only exception is the OpenLDAP container test in Module 10, which is skipped when Docker is not running. Each module has a step-by-step guide in the [Spring LDAP Guides](https://www.javanibble.com/spring-ldap-guides/) on javanibble.com.

## Table of Contents

- [Directory Programming with Spring LDAP](#directory-programming-with-spring-ldap)
  - [Table of Contents](#table-of-contents)
  - [Getting Started](#getting-started)
  - [Course Modules](#course-modules)
  - [Running Tests](#running-tests)
  - [Deliberately Failing Tests](#deliberately-failing-tests)
  - [Technology Stack](#technology-stack)
  - [Resources](#resources)
  - [License](#license)

## Getting Started

Prerequisites: JDK 26 and Maven 3.9 or later. Docker is optional; it is used by two tests in Module 10.

```bash
git clone https://github.com/javanibble/spring-ldap-examples.git
cd spring-ldap-examples
mvn test
```

The build ends with `BUILD SUCCESS`: 337 tests run, 335 pass, and the 2 Docker tests are skipped when Docker is not running. Tests that fail on purpose are excluded; see [Deliberately Failing Tests](#deliberately-failing-tests).

## Course Modules

| Module | Level | Topics | Domain under test | Guide |
| --- | --- | --- | --- | --- |
| [Module 1: Foundations](module-01) | Beginner | A first search with JNDI, `LdapClient` and Spring Boot; DNs, RDNs, object classes and scopes; exception translation; plain Spring configuration | Counting and listing customers (`com.javanibble.directory`) | [Getting Started With Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-getting-started/) |
| [Module 2: Searching and Lookups with LdapClient](module-02) | Beginner | `AttributesMapper` and `ContextMapper`; `single`, `optional`, `list`, `stream`; lookups by DN; scope, count and time limits; `LdapTemplate` equivalents | A customer directory service (`com.javanibble.customers`) | [Searching and Lookups in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-searching/) |
| [Module 3: Queries, Filters and Distinguished Names](module-03) | Beginner | `LdapQueryBuilder`; filter classes; LDAP injection and escaping; attribute name validation; `LdapNameBuilder` and `LdapUtils` | Login lookups and customer DNs (`com.javanibble.login`, `com.javanibble.dn`) | [Queries, Filters and Distinguished Names in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-queries-filters/) |
| [Module 4: Creating, Updating and Deleting Entries](module-04) | Beginner | `bind`, `modify` with add, replace and remove, rename and move, `unbind` and recursive delete, rebind; salted password hashes; `LdapTemplate` writes | Customer accounts (`com.javanibble.accounts`) | [Creating, Updating and Deleting Entries in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-writing-entries/) |
| [Module 5: DirContextAdapter and Context Mappers](module-05) | Intermediate | Reading with `DirContextOperations`; modification tracking; creating entries with an adapter; remove-by-value; `dirContextPostProcessor` | Customer profiles (`com.javanibble.profile`) | [DirContextAdapter and Context Mappers in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-dircontextadapter/) |
| [Module 6: Object-Directory Mapping (ODM)](module-06) | Intermediate | `@Entry`, `@Id`, `@Attribute`, `@DnAttribute`, `@Transient`; `find`, `create`, `update`, `delete`; group membership as `Set<Name>`; converters | Customer segments (`com.javanibble.segments`) | [Object-Directory Mapping in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-odm/) |
| [Module 7: Spring Data LDAP Repositories](module-07) | Intermediate | `LdapRepository`; `@DataLdapTest` and `@EnableLdapRepositories`; derived queries and `@Query`; a REST API on a repository | A customer API (`com.javanibble.directory`) | [Spring Data LDAP Repositories](https://www.javanibble.com/spring-ldap-guides/ldap-repositories/) |
| [Module 8: Configuration and Connection Pooling](module-08) | Intermediate | Failover URLs, JNDI environment and timeouts, anonymous reads, base DN injection; StartTLS and LDAPS; `LdapTemplate` options; `PooledContextSource` | Directory connections (`com.javanibble.connectivity`) | [Configuration and Connection Pooling in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-configuration-pooling/) |
| [Module 9: Authenticating Customers](module-09) | Intermediate | `ldapClient.authenticate()`; authenticated mappers; empty passwords; lockout; changing and resetting passwords | Customer login (`com.javanibble.authentication`) | [Authenticating Customers With Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-authentication/) |
| [Module 10: Testing LDAP Code](module-10) | Intermediate | `EmbeddedLdapServer`, `LdifPopulator`, `TestContextSourceFactoryBean`; resetting test data; `@DataLdapTest`; OpenLDAP with Testcontainers | A customer service (`com.javanibble.directory`) | [Testing Spring LDAP Code](https://www.javanibble.com/spring-ldap-guides/ldap-testing/) |
| [Module 11: Request Controls and Paged Results](module-11) | Advanced | Server size limits; paged results over one connection; server-side sorting; a custom request control | Customer export (`com.javanibble.export`) | [Request Controls and Paged Results in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-paged-results/) |
| [Module 12: Compensating Transactions](module-12) | Advanced | `ContextSourceTransactionManager`, `TransactionAwareContextSourceProxy`, `@Transactional`; temporary entries for deletes; the limits of compensation | Account closure (`com.javanibble.closure`) | [Compensating Transactions in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-transactions/) |
| [Module 13: LDIF Parsing and Bulk Loading](module-13) | Advanced | `StrictLdifParser` and the legacy `LdifParser`; writing LDIF; bulk import with schema checks; `DefaultIncrementalAttributesMapper` | LDIF import and export (`com.javanibble.ldif`) | [LDIF Parsing and Bulk Loading in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-ldif/) |
| [Module 14: Spring Security LDAP Login](module-14) | Advanced | `BindAuthenticator` and `PasswordComparisonAuthenticator`; groups as roles; `InetOrgPersonContextMapper`; form login and role-based access in Spring Boot | Online banking (`com.javanibble.banking`) | [Spring Security LDAP Login](https://www.javanibble.com/spring-ldap-guides/ldap-spring-security/) |
| [Module 15: Low-Level APIs, Observability and Production](module-15) | Advanced | `ContextExecutor`, `SearchExecutor`, extended operations; the exception hierarchy; Micrometer observation; health indicator; connect and read timeouts | Directory operations (`com.javanibble.operations`) | [Low-Level APIs, Observability and Production in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-production/) |
| [Module 16: Capstone – Example Bank Customer Directory](module-16) | Advanced | All of the above in one REST API: lifecycle, login and lockout, search, LDIF import, paged export, segments, transactions, observation and health | The Example Bank customer directory (`com.javanibble.customerdirectory`) | [Building a Customer Directory With Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-capstone/) |

## Running Tests

Run these commands from the repository root.

| Goal | Command |
| --- | --- |
| All modules | `mvn test` |
| One module | `mvn test -pl module-02` |
| One class | `mvn test -pl module-02 -Dtest=SearchResultMethodsTest` |
| One method | `mvn test -pl module-02 -Dtest=SearchResultMethodsTest#singleReturnsExactlyOneResult` |

Module 10 has two tag profiles for its OpenLDAP container tests:

| Profile | Command | Runs |
| --- | --- | --- |
| `no-docker` | `mvn test -pl module-10 -Pno-docker` | Everything except the tests tagged `openldap` |
| `openldap` | `mvn test -pl module-10 -Popenldap` | Only the tests tagged `openldap`; needs Docker |

## Deliberately Failing Tests

Some tests fail on purpose, so you can read the error messages the libraries produce. They are tagged `expected-failure-tests` and excluded by default. Each method has a comment with the failure it produces. Run one class with `-DexcludedGroups=none`:

```bash
mvn test -pl module-01 -Dtest=LdapFailuresDemoTest -DexcludedGroups=none
```

| Module | Class | Failing tests | What fails |
| --- | --- | --- | --- |
| 1 | [`LdapFailuresDemoTest`](module-01/src/test/java/com/javanibble/module_01/section_03/LdapFailuresDemoTest.java) | 4 | First mistakes: a lookup of a missing entry, a misspelled search base, `single()` on six results, and a count that forgets `ou=closed` |
| 3 | [`InjectionFailuresDemoTest`](module-03/src/test/java/com/javanibble/module_03/section_03/InjectionFailuresDemoTest.java) | 3 | LDAP injection through a concatenated filter, and the attribute-name guard added in Spring LDAP 4.2 |
| 6 | [`OdmFailuresDemoTest`](module-06/src/test/java/com/javanibble/module_06/section_04/OdmFailuresDemoTest.java) | 5 | ODM mapping mistakes: no `@Id`, wrong object classes, missing converters, `findAll` and the `@Entry` base |
| 9 | [`AuthenticationFailuresDemoTest`](module-09/src/test/java/com/javanibble/module_09/section_02/AuthenticationFailuresDemoTest.java) | 3 | An unknown user, an empty password, a closed account |

## Technology Stack

| Tool | Version | Used for | Scope |
| --- | --- | --- | --- |
| Java | 26 | Language and runtime | All modules |
| Maven | 3.9 | Build | All modules |
| Spring LDAP | 4.2.1 | `LdapClient`, `LdapTemplate`, ODM, transactions, LDIF, test support | All modules |
| Spring Boot | 4.2.1 | Auto-configuration, embedded LDAP server, test slices, Actuator; its BOM manages the versions below | All modules |
| Spring Framework | 7.1.1 | Dependency injection, transactions, MVC | All modules |
| Spring Data LDAP | 4.2.1 | Repositories | Module 7, Module 10 |
| Spring Security | 7.2.1 | LDAP authentication and authorization | Module 14 |
| UnboundID LDAP SDK | 7.0.7 | In-memory directory server for tests and Boot's embedded server | All modules |
| Micrometer | 1.18.1 | Observation of directory operations | Module 15, Module 16 |
| Testcontainers | 2.0.5 | OpenLDAP in Docker | Module 10 |
| JUnit | 6.1.3 | Test framework | All modules |
| AssertJ | 3.27.7 | Assertions | All modules |

## Resources

- [Spring LDAP Guides on javanibble.com](https://www.javanibble.com/spring-ldap-guides/)
- [Spring LDAP Reference](https://docs.spring.io/spring-ldap/reference/)
- [Spring LDAP on GitHub](https://github.com/spring-projects/spring-ldap)
- [Spring Data LDAP Reference](https://docs.spring.io/spring-data/ldap/reference/)
- [Spring Security LDAP Authentication](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/ldap.html)
- [Spring Boot: Working with LDAP](https://docs.spring.io/spring-boot/reference/data/nosql.html#data.nosql.ldap)
- [UnboundID LDAP SDK for Java](https://docs.ldap.com/ldap-sdk/)
- [Testcontainers for Java](https://java.testcontainers.org/)
- [RFC 4511: LDAP – The Protocol](https://www.rfc-editor.org/rfc/rfc4511)

## License

This project is licensed under the MIT License; see [LICENSE](LICENSE).
