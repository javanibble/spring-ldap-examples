# Module 10: Testing LDAP Code

This module tests one small `LdapTemplate` service against five kinds of test directory: Spring LDAP's `EmbeddedLdapServer`, the `TestContextSourceFactoryBean` from `spring-ldap-test`, an UnboundID server that is reset between tests, Spring Boot's `@DataLdapTest` slice, and a real OpenLDAP server in a Testcontainers container.

**Guide:** [Testing Spring LDAP Code](https://www.javanibble.com/spring-ldap-guides/ldap-testing/) explains the concepts behind this module step by step.

## Table of Contents

- [Module 10: Testing LDAP Code](#module-10-testing-ldap-code)
  - [Table of Contents](#table-of-contents)
  - [The Domain](#the-domain)
  - [Test helpers](#test-helpers)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 1: EmbeddedLdapServer](#section-1-embeddedldapserver)
    - [Section 2: TestContextSourceFactoryBean](#section-2-testcontextsourcefactorybean)
    - [Section 3: Resetting the Directory Between Tests](#section-3-resetting-the-directory-between-tests)
    - [Section 4: The @DataLdapTest Slice](#section-4-the-dataldaptest-slice)
    - [Section 5: OpenLDAP in a Container](#section-5-openldap-in-a-container)

## The Domain

| Class | What it does |
| --- | --- |
| [`Customer`](src/main/java/com/javanibble/directory/Customer.java) | A record with username, full name and country |
| [`CustomerService`](src/main/java/com/javanibble/directory/CustomerService.java) | Finds a customer, lists the usernames in a country, registers and closes customers, and checks passwords, all with `LdapTemplate` |
| [`DirectoryApplication`](src/main/java/com/javanibble/directory/DirectoryApplication.java) | A Spring Boot application that declares the `CustomerService` bean |

## Test helpers

- [`TestDirectory`](src/test/java/com/javanibble/module_10/support/TestDirectory.java) starts an UnboundID in-memory directory seeded with the Example Bank data, and restores the seed data with `reset()`.
- [`FreePort`](src/test/java/com/javanibble/module_10/support/FreePort.java) finds a free port on the loopback address, for servers that need a fixed port.
- [`example-bank-content.ldif`](src/test/resources/example-bank-content.ldif) is the seed data without the root entry, because the Spring LDAP test servers create the root entry themselves. [`customers-branch.ldif`](src/test/resources/customers-branch.ldif) holds only the `ou=customers` branch.

## Running the Module

Run these commands from the repository root. Section 5 needs a running Docker daemon; without one, its two tests are skipped.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-10` | 14 tests: 12 pass, 2 are skipped when Docker is not running |
| Run without Docker tests | `mvn test -pl module-10 -Pno-docker` | 12 tests pass |
| Run only the OpenLDAP tests | `mvn test -pl module-10 -Popenldap` | 2 tests; they need Docker |
| Run one class | `mvn test -pl module-10 -Dtest=ResetStrategiesTest` | 5 tests pass |

## Sections

### Section 1: EmbeddedLdapServer

#### What You Will Learn

[`EmbeddedLdapServerTest`](src/test/java/com/javanibble/module_10/section_01/EmbeddedLdapServerTest.java) starts Spring LDAP's `EmbeddedLdapServer` and loads data with `LdifPopulator`. You'll learn:

* The server is built with a partition suffix and a port. `configurationCustomizer` gives you UnboundID's configuration; here it switches schema checking off (lines 39-44).
* The server has a built-in administrator, `uid=admin,ou=system` with the password `secret` (lines 46-51).
* `LdifPopulator` loads an LDIF file into the running server. `setClean(true)` empties it first (lines 53-59).
* The service works against the seed data (lines 70-72).
* Passwords are stored in clear text, because no password encoder is configured. Binds still work (lines 76-78).
* A server can be started only once (lines 83-85).

Overall, `EmbeddedLdapServer` is a quick in-process directory for tests, but its data and settings are yours to set up.

### Section 2: TestContextSourceFactoryBean

#### What You Will Learn

[`TestContextSourceFactoryBeanTest`](src/test/java/com/javanibble/module_10/section_02/TestContextSourceFactoryBeanTest.java) lets a Spring factory bean start the server. You'll learn:

* `TestContextSourceFactoryBean` starts an embedded server, loads an LDIF file and returns a `ContextSource`, all from one bean definition (lines 36-47).
* `setBaseOnTarget(true)` makes DNs relative to the partition suffix, like a normal context source (line 44).
* The LDIF must not contain the root entry, because the factory creates it (line 45).
* The rest of the application is wired as usual, and the service runs against the embedded server (lines 49-66).

Overall, the factory bean is the shortest way to give a plain Spring test context a seeded directory.

### Section 3: Resetting the Directory Between Tests

#### What You Will Learn

[`ResetStrategiesTest`](src/test/java/com/javanibble/module_10/section_03/ResetStrategiesTest.java) compares three ways of dealing with test data that changes. You'll learn:

* Without a reset, changes leak from one test into the next. Noah, registered by the first test, is still there in the second (lines 44-62).
* A snapshot reset after each test is cheap and complete. [`ResetDirectoryExtension`](src/test/java/com/javanibble/module_10/section_03/ResetDirectoryExtension.java) calls `directory.reset()` after every test, so Emma's closed account is restored (lines 65-85).
* `LdapTestUtils.cleanAndSetup` reloads a single branch. It deletes everything below `ou=customers` and loads `customers-branch.ldif`, leaving the groups untouched (lines 95-102).
* `@Nested` classes and `@Order` make the order of the leaking tests explicit (lines 44-46 and 49-58).

Overall, choose a reset strategy on purpose: tests that write to a shared directory must start from a known state.

### Section 4: The @DataLdapTest Slice

#### What You Will Learn

[`DataLdapTestSliceTest`](src/test/java/com/javanibble/module_10/section_04/DataLdapTestSliceTest.java) uses Spring Boot's LDAP test slice. You'll learn:

* `@DataLdapTest` starts Boot's embedded UnboundID server and configures `LdapTemplate`. The properties pass the base DN and the LDIF file (lines 32-37).
* Boot 4.2.1 creates an `LdapTemplate` but no `LdapClient` bean; build one with `LdapClient.create(ldapTemplate)` (lines 50-52).
* Boot's embedded server stores passwords as given, without hashing (lines 56-60).
* Writes are not rolled back. LDAP has no transactions, so `@DirtiesContext` throws the context away, together with the server and its changes (lines 64-68). Module 12 covers compensating transactions.

Overall, the slice gives you a real directory with almost no setup, but cleaning up after a write is still your job.

### Section 5: OpenLDAP in a Container

#### What You Will Learn

[`OpenLdapContainerTest`](src/test/java/com/javanibble/module_10/section_05/OpenLdapContainerTest.java) runs the service against a real OpenLDAP server in Docker. It is tagged `openldap`, and `@Testcontainers(disabledWithoutDocker = true)` skips it when Docker is not running (lines 37-38). You'll learn:

* A `GenericContainer` starts the `osixia/openldap` image, configured with environment variables, and waits for the "slapd starting" log line (lines 41-48).
* The mapped port is random, so the URL is built from the container's host and port (lines 55-60).
* The same `LdifPopulator` loads the seed data (lines 62-67).
* The service behaves the same against OpenLDAP (lines 74-77).
* OpenLDAP enforces the schema. An `inetOrgPerson` without `sn` is a `SchemaViolationException` (lines 81-88).

Overall, test against the real server when behaviour differs between servers. Keep those tests tagged, so the rest of the suite still runs without Docker.
