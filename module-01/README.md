# Module 1: Foundations

This module runs a first directory search three ways: with raw JNDI, with Spring LDAP's `LdapClient`, and inside a Spring Boot application. Along the way it covers how an LDAP directory is organized (DNs, RDNs, object classes, search scopes) and how Spring LDAP turns JNDI's checked exceptions into unchecked ones.

**Guide:** [Getting Started With Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-getting-started/) explains the concepts behind this module step by step.

## Table of Contents

- [Module 1: Foundations](#module-1-foundations)
  - [Table of Contents](#table-of-contents)
  - [The Domain](#the-domain)
  - [Test helpers](#test-helpers)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 1: Your First Search](#section-1-your-first-search)
    - [Section 2: Directory Concepts](#section-2-directory-concepts)
    - [Section 3: Exception Translation](#section-3-exception-translation)
    - [Section 4: Spring Boot and Plain Spring Configuration](#section-4-spring-boot-and-plain-spring-configuration)

## The Domain

Every module works on the Example Bank customer directory in [`example-bank.ldif`](src/main/resources/example-bank.ldif): base `dc=example,dc=bank`, customers under `ou=customers` in a `c=NL` and a `c=DE` branch, the `cn=online-banking` service account under `ou=applications`, two groups under `ou=groups`, and one closed account under `ou=closed`.

| Class | What it does |
| --- | --- |
| [`JndiCustomerSearch`](src/main/java/com/javanibble/directory/JndiCustomerSearch.java) | Lists customer names with plain JNDI: environment, `InitialDirContext`, search, and closing everything by hand |
| [`CustomerCounter`](src/main/java/com/javanibble/directory/CustomerCounter.java) | The same search with `LdapClient`, in three lines |
| [`DirectoryApplication`](src/main/java/com/javanibble/directory/DirectoryApplication.java) | A Spring Boot application on Boot's embedded LDAP server; it declares the `LdapClient` bean and logs the customer count at startup |
| [`PlainSpringLdapConfiguration`](src/main/java/com/javanibble/plainspring/PlainSpringLdapConfiguration.java) | The same beans without Spring Boot, from four `ldap.*` properties |

## Test helpers

[`TestDirectory`](src/test/java/com/javanibble/module_01/support/TestDirectory.java) starts an UnboundID in-memory directory on a free port, seeded from `example-bank.ldif`. It hashes passwords to `{SSHA256}` like OpenLDAP, gives a context source and an `LdapClient` that bind as the service account, and restores the seed data with `reset()`. Every module has its own copy.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-01` | 23 tests pass; `LdapFailuresDemoTest` is excluded |
| Run one class | `mvn test -pl module-01 -Dtest=DirectoryConceptsTest` | 7 tests pass |
| Run the failure demo | `mvn test -pl module-01 -Dtest=LdapFailuresDemoTest -DexcludedGroups=none` | 4 tests fail, as intended |

## Sections

### Section 1: Your First Search

#### What You Will Learn

[`RawJndiSearchTest`](src/test/java/com/javanibble/module_01/section_01/RawJndiSearchTest.java) runs [`JndiCustomerSearch`](src/main/java/com/javanibble/directory/JndiCustomerSearch.java), the plain-JNDI version of a search, so you can see what Spring LDAP saves you. You'll learn:

* JNDI is configured with a `Hashtable` of string keys. The context factory, the server URL and the bind DN and password all go into the environment (lines 38-43 of `JndiCustomerSearch`) before `new InitialDirContext(env)` connects and binds (line 52).
* JNDI has no base DN. Every search names its base in full, as in `ou=customers,dc=example,dc=bank` (line 41 of the test).
* You close everything yourself. The search results and the context each need a `close()` in a `finally` block, and both can throw again (lines 60-72 of `JndiCustomerSearch`).
* Errors are checked exceptions. A wrong password is a `javax.naming.AuthenticationException` with "error code 49" in its message, which the test catches by hand (lines 57-68).

Overall, raw JNDI works but surrounds one search with configuration, cleanup and checked exceptions.

[`FirstLdapClientSearchTest`](src/test/java/com/javanibble/module_01/section_01/FirstLdapClientSearchTest.java) runs the same search with [`CustomerCounter`](src/main/java/com/javanibble/directory/CustomerCounter.java). You'll learn:

* `LdapClient` is a fluent API. `search().query(..).map(..).list()` does in one statement what `JndiCustomerSearch` needs forty lines for (lines 31-33 of `CustomerCounter`).
* The context source holds the connection settings. URL, base and service account are set once (lines 54-58 of the test), and `afterPropertiesSet()` must be called when Spring does not manage the object (line 59).
* With a base on the context source, names are relative. The test searches `ou=customers`, not the full DN (line 63).
* The lambda parameter needs a type. `(Attributes attributes) -> ...` tells the compiler that the lambda is an `AttributesMapper`, not a `ContextMapper` (line 64).
* The base decides what you find. Searching `ou=closed` finds only Olivia, the closed account (lines 74-77).

Overall, `LdapClient` handles connections, cleanup and exceptions, so the code only says what to search for and what to return.

### Section 2: Directory Concepts

#### What You Will Learn

[`DirectoryConceptsTest`](src/test/java/com/javanibble/module_01/section_02/DirectoryConceptsTest.java) explores the Example Bank tree with `LdapName` and `LdapClient`. You'll learn:

* A DN is read from the entry up to the root, but indexed from the root. In `LdapName`, index 0 is the rightmost RDN, `dc=bank`, and the entry's own RDN is last (lines 47-52).
* An RDN is a type and a value. Attribute types compare without regard to case, so `UID=emma` equals `uid=emma` (lines 56-61).
* An entry has object classes and attributes. Attribute names ignore case too, and `mail` can hold several values, as Liam's entry shows (lines 65-72).
* The scope decides how far a search reaches. `OBJECT` reads only the base (lines 76-81), `ONELEVEL` only its children (lines 85-90), and `SUBTREE` everything below it, nine entries here (lines 94-99).
* The filter decides what matches inside the scope. `(objectClass=inetOrgPerson)` under `c=NL` gives the three Dutch customers (lines 103-108).

Overall, base, scope and filter together define every LDAP search, and the DN is the address that ties an entry to its place in the tree.

### Section 3: Exception Translation

#### What You Will Learn

[`ExceptionTranslationTest`](src/test/java/com/javanibble/module_01/section_03/ExceptionTranslationTest.java) provokes three common failures and checks how Spring LDAP reports them. You'll learn:

* A missing entry is a `NameNotFoundException`. It is a subclass of Spring LDAP's `NamingException`, which is a `RuntimeException`, and it keeps the JNDI exception as its cause (lines 46-51).
* The LDAP result code is in the message. Code 32 is noSuchObject and code 49 is invalidCredentials (lines 51 and 66).
* A wrong service account password fails at the first operation. The context source is built without error, and the search then throws `AuthenticationException` (lines 56-66).
* No server is a `CommunicationException`. Nothing listens on port 1, so the connection is refused (lines 71-79).

Overall, Spring LDAP keeps JNDI's information but makes every failure an unchecked exception that you can catch by type.

[`LdapFailuresDemoTest`](src/test/java/com/javanibble/module_01/section_03/LdapFailuresDemoTest.java) fails on purpose, so you can read the messages. You'll learn:

* Looking up a missing entry throws instead of returning nothing, with the full DN in the message (lines 41-44).
* A typo in the search base is an error, not an empty result (lines 48-53).
* `single()` insists on exactly one result. Six customers give `IncorrectResultSizeDataAccessException` (lines 57-61).
* The tree layout matters. Olivia is not counted as a customer, because she lives under `ou=closed` (lines 65-67).

Overall, each failure message names what went wrong, and reading them is the fastest way to recognize the errors in your own code.

### Section 4: Spring Boot and Plain Spring Configuration

#### What You Will Learn

[`BootAutoConfigurationTest`](src/test/java/com/javanibble/module_01/section_04/BootAutoConfigurationTest.java) starts [`DirectoryApplication`](src/main/java/com/javanibble/directory/DirectoryApplication.java) on Boot's embedded LDAP server. You'll learn:

* Spring Boot creates three LDAP beans: `ldapContextSource`, `ldapTemplate` and `objectDirectoryMapper` (lines 48-51).
* Spring Boot 4.2 does not create an `LdapClient`. The application declares it from the `LdapTemplate` (lines 31-33 of `DirectoryApplication`), and the test checks where the bean comes from (lines 55-58).
* `spring.ldap.embedded.*` starts an UnboundID server on a random port and seeds it from the LDIF file. The context source points at it (lines 62-65), and it holds the six customers (lines 69-70).
* An `ApplicationRunner` runs at startup. The test runs the same bean again to capture its log line with `OutputCaptureExtension` (lines 74-79).

Overall, Spring Boot turns a few properties into a working directory connection, but you still declare the `LdapClient` yourself.

[`PlainSpringConfigurationTest`](src/test/java/com/javanibble/module_01/section_04/PlainSpringConfigurationTest.java) loads [`PlainSpringLdapConfiguration`](src/main/java/com/javanibble/plainspring/PlainSpringLdapConfiguration.java), the same setup without Spring Boot. You'll learn:

* Without Boot you declare the context source yourself, from your own properties (lines 23-31 of `PlainSpringLdapConfiguration`). As a bean, Spring calls `afterPropertiesSet()` for you (line 31).
* `@DynamicPropertySource` supplies properties that are only known at runtime. It starts the test directory and passes its URL to the context before it starts (lines 39-45).
* `LdapTemplate` is the older API over the same context source. `list("ou=customers")` returns the RDNs of the direct children (lines 59-62).

Overall, Spring Boot only automates bean definitions you can write yourself, which helps when an application cannot use Boot.
