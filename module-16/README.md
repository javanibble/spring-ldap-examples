# Module 16: Capstone – Example Bank Customer Directory

This module brings the course together in one Spring Boot application: a REST API for the Example Bank customer directory. Customers are registered, read, searched, updated and closed. Logins are checked with a lockout, passwords are reset, customer segments are managed, and customers are imported from LDIF and exported page by page. Closing an account is a compensating transaction, every directory call is observed, and the directory's health is exposed through Actuator.

**Guide:** [Building a Customer Directory With Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-capstone/) explains the concepts behind this module step by step.

## Table of Contents

- [Module 16: Capstone – Example Bank Customer Directory](#module-16-capstone--example-bank-customer-directory)
  - [Table of Contents](#table-of-contents)
  - [The Domain](#the-domain)
  - [Test helpers](#test-helpers)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 1: The Customer Lifecycle](#section-1-the-customer-lifecycle)
    - [Section 2: Login, Lockout and Password Reset](#section-2-login-lockout-and-password-reset)
    - [Section 3: Search, Import and Export](#section-3-search-import-and-export)
    - [Section 4: Customer Segments](#section-4-customer-segments)
    - [Section 5: Operations](#section-5-operations)

## The Domain

| Class | What it does |
| --- | --- |
| [`CustomerDirectoryApplication`](src/main/java/com/javanibble/customerdirectory/CustomerDirectoryApplication.java) | The Spring Boot application. [`application.properties`](src/main/resources/application.properties) starts Boot's embedded LDAP server and sets the service account, the JNDI timeouts and the health details |
| [`DirectoryConfiguration`](src/main/java/com/javanibble/customerdirectory/DirectoryConfiguration.java) | The observation post-processor, an `LdapClient` over a transaction-aware proxy, and the transaction manager |
| [`RegisterCustomer`](src/main/java/com/javanibble/customerdirectory/RegisterCustomer.java) and [`ProfileUpdate`](src/main/java/com/javanibble/customerdirectory/ProfileUpdate.java) | The request bodies; `RegisterCustomer` validates every field before anything reaches the directory |
| [`Customer`](src/main/java/com/javanibble/customerdirectory/Customer.java) | The response: username, country, full name, e-mail address, language and segments |
| [`CustomerService`](src/main/java/com/javanibble/customerdirectory/CustomerService.java) | Registers, finds, searches, updates and closes customers, manages segments, resets passwords and exports a country |
| [`LoginService`](src/main/java/com/javanibble/customerdirectory/LoginService.java) | Checks a password with a bind and locks the account after five failures |
| [`ImportService`](src/main/java/com/javanibble/customerdirectory/ImportService.java) | Imports customers from LDIF and rejects anything outside `ou=customers` |
| [`CustomerController`](src/main/java/com/javanibble/customerdirectory/CustomerController.java) | The REST API below, with 404, 409 and 400 for missing entries, existing entries and invalid input |

| Endpoint | What it does | Success |
| --- | --- | --- |
| `POST /api/customers` | Register a customer | 201 with the customer |
| `GET /api/customers/{username}` | Read a customer | 200 |
| `GET /api/customers?surname=...` | Search by surname prefix | 200 with a list |
| `PATCH /api/customers/{username}` | Change e-mail address or language | 200 with the customer |
| `DELETE /api/customers/{username}` | Close the account: leave every segment and move to `ou=closed` | 204 |
| `POST /api/login` | Check a password | 200, or 401 when it fails, or 423 when locked out |
| `POST /api/customers/{username}/password-reset` | Set a temporary password and unlock the account | 200 with the password |
| `PUT /api/segments/{segment}/members/{username}` | Add a customer to a segment | 204 |
| `DELETE /api/segments/{segment}/members/{username}` | Remove a customer from a segment | 204 |
| `POST /api/import` | Import customers from an LDIF body (`text/plain`) | 200 with a report |
| `GET /api/export/{country}?pageSize=500` | Export a country's usernames page by page | 200 with the page count and usernames |
| `GET /actuator/health` | Application health, including the directory | 200 |

## Test helpers

[`SeedDataExtension`](src/test/java/com/javanibble/module_16/support/SeedDataExtension.java) takes a snapshot of Boot's embedded `InMemoryDirectoryServer` before the first test and restores it after every test. The tests share one Spring context, and each still starts from the seed data.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-16` | 16 tests pass |
| Run one class | `mvn test -pl module-16 -Dtest=CustomerLifecycleApiTest` | 6 tests pass |

## Sections

### Section 1: The Customer Lifecycle

#### What You Will Learn

[`CustomerLifecycleApiTest`](src/test/java/com/javanibble/module_16/section_01/CustomerLifecycleApiTest.java) registers, reads, updates and closes customers through the API. You'll learn:

* Registration builds the entry in a `DirContextAdapter` and binds it. A new customer has no segments (lines 58-72 of `CustomerService`, lines 51-59 of the test).
* The service works around a Spring LDAP 4.2.1 bug. With observation switched on, `bind(dn).object(adapter)` throws a `NullPointerException`, so the service passes `.attributes(entry.getAttributes())` instead (lines 69-71 of `CustomerService`).
* Directory exceptions become HTTP status codes. A taken username is `NameAlreadyBoundException` and 409 (lines 141-145 of the controller, lines 63-67 of the test).
* Invalid input never reaches the directory. `RegisterCustomer` checks every field, and `IllegalArgumentException` becomes 400 with the message (lines 15-31 of `RegisterCustomer`, lines 71-76 of the test).
* A profile update sends only what changed. The adapter works out the modification items (lines 91-100 of `CustomerService`, lines 80-86 of the test).
* Closing an account is one compensating transaction. `close` removes every segment membership and moves the entry to `ou=closed`, and `@Transactional` undoes both if a step fails (lines 104-111 of `CustomerService`, lines 90-104 of the test). The `LdapClient` and the transaction manager share the transaction-aware proxy (lines 36-43 of `DirectoryConfiguration`).

Overall, the lifecycle reuses Modules 4, 5 and 12: build entries with adapters, change only what changed, and keep multi-step changes all-or-nothing.

### Section 2: Login, Lockout and Password Reset

#### What You Will Learn

[`LoginApiTest`](src/test/java/com/javanibble/module_16/section_02/LoginApiTest.java) signs in through `POST /api/login`. You'll learn:

* The right password is a bind that succeeds (lines 48-57 of `LoginService`, lines 43-45 of the test).
* A wrong password, an unknown user and an empty password all give the same 401. Blank passwords are never sent (line 36 of `LoginService`, lines 49-52 of the test).
* Five failures lock the account with 423 Locked, even for the right password (lines 33-41 of `LoginService`, lines 57-61 of the test).
* A password reset sets a temporary password and unlocks the account. The old password stops working (lines 104-108 of the controller, lines 63-67 of the test).

Overall, the login endpoint combines Module 9's bind check, blank-password guard and lockout behind one HTTP status per outcome.

### Section 3: Search, Import and Export

#### What You Will Learn

[`SearchImportExportApiTest`](src/test/java/com/javanibble/module_16/section_03/SearchImportExportApiTest.java) searches, imports and exports customers. You'll learn:

* The surname search refuses `*`. `like()` keeps `*` as a wildcard, so `?surname=*` would otherwise list every customer; it gets 400 (lines 79-88 of `CustomerService`, lines 52-55 of the test).
* An LDIF import binds each record from `ou=customers` (lines 33-48 of `ImportService`). 1,200 generated customers are imported (lines 59-62 of the test).
* The export pages over one connection. `SingleContextSource` keeps the paging cookie valid, and 1,203 customers arrive in 3 pages of up to 500 (lines 135-150 of `CustomerService`, lines 64-67 of the test).
* An import accepts only customers. A record outside `ou=customers`, such as a new application account, is rejected and reported (line 39 of `ImportService`, lines 72-83 of the test).

Overall, treat anything a user sends to the directory, a search term or an LDIF file, as input to be restricted, and page every export.

### Section 4: Customer Segments

#### What You Will Learn

[`SegmentsApiTest`](src/test/java/com/javanibble/module_16/section_04/SegmentsApiTest.java) adds customers to segments and removes them. You'll learn:

* A segment is a `groupOfNames`. Joining adds the customer's absolute DN to `member`, and leaving removes it (lines 114-120 and 170-174 of `CustomerService`).
* A customer's segments are found by searching the groups for their DN (lines 162-168 of `CustomerService`). Sophie's segments change from the beta testers to premium (lines 33-40 of the test).
* An unknown customer is 404. `entryOf` throws `NameNotFoundException`, and the controller maps it (lines 153-160 of `CustomerService`, lines 135-139 of the controller, lines 44-45 of the test).

Overall, segments are plain group membership, kept as absolute DNs like every group in the course.

### Section 5: Operations

#### What You Will Learn

[`OperationsTest`](src/test/java/com/javanibble/module_16/section_05/OperationsTest.java) checks what an operator sees. You'll learn:

* The health endpoint includes the directory, with its LDAP version (lines 55-59 of the test). `application.properties` shows the components and details (lines 19-20).
* Every directory call is observed. Boot 4.2.1 does not register `ContextSourceObservationPostProcessor`, so `DirectoryConfiguration` declares it, as a `static` bean (lines 30-34 of `DirectoryConfiguration`). The context source is then an `ObservationContextSource`, and an API call is recorded as a search (lines 63-71 of the test).
* `@Import` adds the test's observation registry. With `@SpringBootTest(classes = ...)`, nested configuration classes are not detected (line 33).
* The JNDI timeouts are set in `application.properties` through `spring.ldap.base-environment` (lines 15-16), as Module 15.4 recommends.

Overall, a production directory client exposes health, observes every call and never waits without a timeout.

This capstone runs against Boot's embedded server without TLS or a connection pool. Module 8 shows how to add both.
