# Module 11: Request Controls and Paged Results

This module exports a large branch of customers past the server's size limit. It shows how a server-side limit silently cuts a search short, pages through results with the paged results control, has the server sort with the sort control, and writes a request control of its own: the LDAP assertion control.

**Guide:** [Request Controls and Paged Results in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-paged-results/) explains the concepts behind this module step by step.

## Table of Contents

- [Module 11: Request Controls and Paged Results](#module-11-request-controls-and-paged-results)
  - [Table of Contents](#table-of-contents)
  - [The Domain](#the-domain)
  - [Test helpers](#test-helpers)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 1: The Server Size Limit](#section-1-the-server-size-limit)
    - [Section 2: Paged Results](#section-2-paged-results)
    - [Section 3: Server-Side Sorting](#section-3-server-side-sorting)
    - [Section 4: A Custom Request Control](#section-4-a-custom-request-control)

## The Domain

| Class | What it does |
| --- | --- |
| [`CustomerExport`](src/main/java/com/javanibble/export/CustomerExport.java) | Lists the usernames in a country with one search, exports them page by page over one connection, and sorts them by surname on the server |
| [`ExportResult`](src/main/java/com/javanibble/export/ExportResult.java) | The number of pages and customers an export delivered |
| [`AssertionControlDirContextProcessor`](src/main/java/com/javanibble/export/AssertionControlDirContextProcessor.java) | Sends the LDAP assertion control (RFC 4528, OID `1.3.6.1.1.12`): the operation runs only if the entry matches an equality filter |

All of them use `LdapTemplate`, because `LdapClient` cannot take a `DirContextProcessor`. Spring LDAP 4 deprecates `PagedResultsDirContextProcessor` and `SortControlDirContextProcessor`; this module uses their replacements, `PagedResultsControlExchangeDirContextProcessor` and `ControlExchangeDirContextProcessor` with a `SortControlExchange`.

## Test helpers

[`TestDirectory`](src/test/java/com/javanibble/module_11/support/TestDirectory.java) starts an UnboundID in-memory directory seeded with the Example Bank data. Like most production servers, it answers at most `MAX_SIZE_LIMIT` (1,000) entries per search. `addGeneratedCustomers(country, n)` adds `n` generated customers to a country branch.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-11` | 14 tests pass |
| Run one class | `mvn test -pl module-11 -Dtest=PagedResultsTest` | 4 tests pass |

## Sections

### Section 1: The Server Size Limit

#### What You Will Learn

[`ServerSizeLimitTest`](src/test/java/com/javanibble/module_11/section_01/ServerSizeLimitTest.java) searches a branch of 10,003 customers on a server that returns at most 1,000. You'll learn:

* The data really is there. Counting inside the server, past the protocol and its limit, gives 10,003 entries (lines 48-51).
* One search is cut short without a word. `usernamesIn` gets exactly 1,000 usernames and no error (line 57 of `CustomerExport`, lines 56-58 of the test).
* The truncation can be made visible. With `setIgnoreSizeLimitExceededException(false)`, the same search throws `SizeLimitExceededException` (lines 63-67).
* Asking for more does not help. A client count limit of 20,000 cannot raise the server's limit (lines 72-77).

Overall, a server size limit makes large searches return partial results that look complete, and paging is the way past it.

### Section 2: Paged Results

#### What You Will Learn

[`PagedResultsTest`](src/test/java/com/javanibble/module_11/section_02/PagedResultsTest.java) exports the large branch with [`CustomerExport.export`](src/main/java/com/javanibble/export/CustomerExport.java). You'll learn:

* The paged results control fetches a page at a time. `PagedResultsControlExchangeDirContextProcessor` sends the page size and keeps the server's cookie between searches (line 62 of `CustomerExport`).
* The loop ends when the cookie is empty. `hasMore()` is false after the last page (lines 89-94 of `CustomerExport`).
* Every page stays under the server limit. Pages of 500 deliver all 10,003 customers in 21 pages (lines 55-61 of the test).
* Each customer arrives exactly once (lines 66-70).
* All pages must use one connection. `SingleContextSource.doWithSingleContext` keeps one connection open for the whole export, because OpenLDAP and Active Directory tie the cookie to the connection (lines 85-86 of `CustomerExport`).
* An embedded server can hide that bug. UnboundID's cookie holds the position itself, so paging with a new connection per page still works here (lines 75-90 of the test); Module 10.5 shows how to test against the real server.
* A small branch is a single page (lines 94-95).

Overall, page every search that can grow, and keep all pages on one connection.

### Section 3: Server-Side Sorting

#### What You Will Learn

[`SortControlTest`](src/test/java/com/javanibble/module_11/section_03/SortControlTest.java) has the server sort the results. You'll learn:

* The sort control names the sort keys. `SortControlExchange("sn", "uid")` sorts by surname, then by username (lines 66-68 of `CustomerExport`). The German customers come back as Schmidt, Schneider, Weber (lines 44-45 of the test).
* Paging and sorting combine. An `AggregateDirContextProcessor` sends both controls with every page (lines 72-84 of `CustomerExport`).
* The order holds across pages. Over 21 pages, Bakker is first and the last Visser is last (lines 50-56 of the test).

Overall, let the server sort when results are paged, because the client sees only one page at a time.

### Section 4: A Custom Request Control

#### What You Will Learn

[`AssertionControlTest`](src/test/java/com/javanibble/module_11/section_04/AssertionControlTest.java) tests [`AssertionControlDirContextProcessor`](src/main/java/com/javanibble/export/AssertionControlDirContextProcessor.java), a request control Spring LDAP does not ship. You'll learn:

* A server lists the controls it supports in the root DSE. This one supports the assertion, paging and sort controls (lines 55-57 of the test).
* A request control is a `DirContextProcessor`. Extend `AbstractRequestControlDirContextProcessor` and return the control from `createRequestControl` (lines 34-37 of the processor). It is critical, so a server that does not support it must refuse the operation instead of ignoring the control.
* The control value is BER-encoded. The equality filter is built by hand: tag `0xA3`, then two octet strings (lines 45-63 of the processor, lines 82-85 of the test).
* A matching assertion lets the operation run (lines 62-66 of the test).
* A failed assertion is an error result. Spring LDAP has no class for result code 122, so it is an `UncategorizedLdapException` (lines 71-77).

Overall, any control a server supports can be sent with a small `DirContextProcessor`, even when Spring LDAP has no class for it.
