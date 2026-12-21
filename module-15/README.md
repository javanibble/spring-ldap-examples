# Module 15: Low-Level APIs, Observability and Production

This module goes below `LdapClient` and towards production. It runs JNDI code directly with `ContextExecutor` and `SearchExecutor`, sends an LDAP extended operation, walks through Spring LDAP's exception hierarchy, observes directory operations with Micrometer, reports directory health, and sets connect and read timeouts.

**Guide:** [Low-Level APIs, Observability and Production in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-production/) explains the concepts behind this module step by step.

## Table of Contents

- [Module 15: Low-Level APIs, Observability and Production](#module-15-low-level-apis-observability-and-production)
  - [Table of Contents](#table-of-contents)
  - [The Domain](#the-domain)
  - [Test helpers](#test-helpers)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 1: Executors and Extended Operations](#section-1-executors-and-extended-operations)
    - [Section 2: The Exception Hierarchy](#section-2-the-exception-hierarchy)
    - [Section 3: Observability](#section-3-observability)
    - [Section 4: Health and Timeouts](#section-4-health-and-timeouts)

## The Domain

| Class | What it does |
| --- | --- |
| [`WhoAmIRequest`](src/main/java/com/javanibble/operations/WhoAmIRequest.java) | The "Who am I?" extended operation (RFC 4532), which asks the server whom the connection is bound as; its `Response` record holds the identity |
| [`DirectoryOperations`](src/main/java/com/javanibble/operations/DirectoryOperations.java) | Sends the extended operation with a `ContextExecutor`, and counts customers by language with a `SearchExecutor` and a `CountNameClassPairCallbackHandler` |

## Test helpers

[`TestDirectory`](src/test/java/com/javanibble/module_15/support/TestDirectory.java) starts an UnboundID in-memory directory seeded with the Example Bank data. `startWithSlowSearches(delay)` adds an `InMemoryOperationInterceptor` that delays every search, while binds stay fast.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-15` | 18 tests pass |
| Run one class | `mvn test -pl module-15 -Dtest=ExceptionHierarchyTest` | 7 tests pass |

## Sections

### Section 1: Executors and Extended Operations

#### What You Will Learn

[`ExecutorsTest`](src/test/java/com/javanibble/module_15/section_01/ExecutorsTest.java) tests [`DirectoryOperations`](src/main/java/com/javanibble/operations/DirectoryOperations.java). You'll learn:

* A server lists its extended operations in the root DSE (lines 43-45 of the test).
* An extended operation is an `ExtendedRequest` with an OID, a value and a factory for the response. "Who am I?" has no request value (lines 15-32 of `WhoAmIRequest`).
* A `ContextExecutor` runs your own JNDI code on a managed connection. `executeReadOnly` opens and closes the connection and translates exceptions (lines 32-37 of `DirectoryOperations`). The answer is the service account's DN (line 50 of the test).
* A `SearchExecutor` runs a JNDI search, and a callback handler processes the results. `CountNameClassPairCallbackHandler` only counts them, and no attributes are returned (lines 41-50 of `DirectoryOperations`, lines 54-56 of the test).
* JNDI's `{0}` filter arguments are escaped, so a `*` is matched literally (line 46 of `DirectoryOperations`, lines 60-61 of the test).

Overall, the executors let you use any JNDI feature while Spring LDAP still manages connections and exceptions.

### Section 2: The Exception Hierarchy

#### What You Will Learn

[`ExceptionHierarchyTest`](src/test/java/com/javanibble/module_15/section_02/ExceptionHierarchyTest.java) triggers the common LDAP errors and checks the Spring LDAP exception for each. You'll learn:

* A missing entry is `NameNotFoundException`, result code 32 (lines 74-77).
* An entry that already exists is `NameAlreadyBoundException`, result code 68 (lines 81-84).
* An entry without its required attributes is `SchemaViolationException`, result code 65 (lines 88-94).
* A branch that still has children is `ContextNotEmptyException`, result code 66 (lines 98-101).
* Adding an existing value is `AttributeInUseException`, and removing a missing one is `NoSuchAttributeException` (lines 105-112).
* A wrong password is `AuthenticationException`, result code 49 (lines 116-120).
* All of them are unchecked, share one root, and keep the JNDI exception as their cause. `LdapUtils.convertLdapException` does the translation (lines 124-129).

Overall, catch the specific Spring LDAP exception for the error you can handle, and read the result code in the message for the rest.

### Section 3: Observability

#### What You Will Learn

[`ObservationTest`](src/test/java/com/javanibble/module_15/section_03/ObservationTest.java) records directory operations with Micrometer's Observation API. You'll learn:

* `ObservationContextSource` wraps a context source and observes every operation. A search becomes a `spring.ldap.dir.context.operations` observation with the operation and base as tags (lines 52-65).
* Failures are observed too. The observation records the error before the exception reaches you (lines 69-82).
* `ContextSourceObservationPostProcessor` wraps every `ContextSource` bean for you. Declare it `static`, because it is a bean post-processor (lines 85-108).
* Spring Boot 4.2.1 does not register this post-processor, so declare it yourself, as Module 16 does.

Overall, wrap the context source once and every LDAP operation gets timings and error tracking.

### Section 4: Health and Timeouts

#### What You Will Learn

[`HealthAndTimeoutsTest`](src/test/java/com/javanibble/module_15/section_04/HealthAndTimeoutsTest.java) checks what happens when the directory is slow or gone. You'll learn:

* `LdapHealthIndicator` reports UP with the LDAP version while the directory answers (lines 39-44). It lives in `spring-boot-ldap` but needs `spring-boot-health` on the classpath.
* When the directory stops, health is DOWN, with the `CommunicationException` as the error detail (lines 49-57).
* Timeouts are JNDI environment properties (lines 60-70).
* The read timeout stops a slow search. The search fails after 500 ms instead of waiting 3 seconds for the slow server (lines 74-82).
* While waiting for the bind, JNDI uses the connect timeout, not the read timeout. Against a server that accepts the connection but never answers, the error reports the 700 ms connect timeout, although the read timeout is 5 seconds (lines 87-100).

Overall, set both timeouts and expose health, so a slow or missing directory fails fast and visibly instead of blocking your application.
