# Module 2: Searching and Lookups with LdapClient

This module reads the directory with `LdapClient`: mapping entries to Java objects with `AttributesMapper` and `ContextMapper`, choosing the right result method (`single`, `optional`, `list`, `set`, `stream`), looking up entries by DN, and controlling scope and limits. It ends with a small customer directory service, written with `LdapClient` and again with `LdapTemplate`.

**Guide:** [Searching and Lookups in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-searching/) explains the concepts behind this module step by step.

## Table of Contents

- [Module 2: Searching and Lookups with LdapClient](#module-2-searching-and-lookups-with-ldapclient)
  - [Table of Contents](#table-of-contents)
  - [The Domain](#the-domain)
  - [Test helpers](#test-helpers)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 1: Attributes Mappers and Context Mappers](#section-1-attributes-mappers-and-context-mappers)
    - [Section 2: Search Result Methods](#section-2-search-result-methods)
    - [Section 3: Lookups by DN](#section-3-lookups-by-dn)
    - [Section 4: Scope and Limits](#section-4-scope-and-limits)
    - [Section 5: A Customer Directory Service](#section-5-a-customer-directory-service)

## The Domain

| Class | What it is |
| --- | --- |
| [`Customer`](src/main/java/com/javanibble/customers/Customer.java) | A record with username, full name, all e-mail addresses and the country; `primaryEmail()` is the first address |
| [`CustomerSummary`](src/main/java/com/javanibble/customers/CustomerSummary.java) | A smaller record: username, full name and one e-mail address |
| [`CustomerAttributesMapper`](src/main/java/com/javanibble/customers/CustomerAttributesMapper.java) | Maps the attributes of a search result to a `CustomerSummary` |
| [`CustomerContextMapper`](src/main/java/com/javanibble/customers/CustomerContextMapper.java) | Maps the whole entry, DN included, to a `Customer`; the country comes from the `c=` RDN |
| [`CustomerDirectory`](src/main/java/com/javanibble/customers/CustomerDirectory.java) | Finds customers by username, e-mail address, surname prefix or DN, lists the premium customers and streams all of them |
| [`TemplateCustomerDirectory`](src/main/java/com/javanibble/customers/TemplateCustomerDirectory.java) | Part of the same service written with `LdapTemplate` |

## Test helpers

[`TestDirectory`](src/test/java/com/javanibble/module_02/support/TestDirectory.java) starts an UnboundID in-memory directory seeded with the Example Bank data, and gives an `LdapClient` and a context source that bind as the service account.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-02` | 39 tests pass |
| Run one section | `mvn test -pl module-02 -Dtest='com.javanibble.module_02.section_02.*'` | 8 tests pass |
| Run one class | `mvn test -pl module-02 -Dtest=CustomerDirectoryTest` | 8 tests pass |

## Sections

### Section 1: Attributes Mappers and Context Mappers

#### What You Will Learn

[`AttributesMapperTest`](src/test/java/com/javanibble/module_02/section_01/AttributesMapperTest.java) maps search results with [`CustomerAttributesMapper`](src/main/java/com/javanibble/customers/CustomerAttributesMapper.java). You'll learn:

* An `AttributesMapper` sees only the attributes. It turns them into a `CustomerSummary` (lines 21-24 of the mapper), and the test gets Emma's summary back (lines 49-53).
* `Attribute.get()` returns the first value only. Liam has two `mail` values, and the summary keeps just one (lines 57-62).
* `getAll()` reads every value. It returns a `NamingEnumeration`, which `Collections.list` turns into a list (lines 66-72).
* An attribute you did not ask for is missing, not empty. With `attributes("uid", "cn")` the server leaves out `mail`, and the mapper sees `null` (lines 76-81).
* A lambda needs a typed parameter. `(Attributes attributes) -> ...` makes it an `AttributesMapper`; without the type, `map` is ambiguous (lines 85-91).

Overall, an `AttributesMapper` is the quickest way to turn attributes into a value, but it never sees the entry's DN.

[`ContextMapperTest`](src/test/java/com/javanibble/module_02/section_01/ContextMapperTest.java) uses [`CustomerContextMapper`](src/main/java/com/javanibble/customers/CustomerContextMapper.java), which receives the whole entry. You'll learn:

* A `ContextMapper` receives a `DirContextOperations`. The mapper casts the `Object` it gets (line 22 of the mapper).
* The DN carries data too. The country is the value of the `c=` RDN, read with `LdapUtils.getStringValue` (line 29 of the mapper), so Lucas maps to `DE` (lines 46-51 of the test).
* `getStringAttributes` returns every value. Liam's two addresses both arrive, and `primaryEmail()` picks the first (lines 55-61).
* `getDn()` is relative to the base, and `getNameInNamespace()` is absolute (lines 65-70 and 74-79).

Overall, use a `ContextMapper` when the mapping needs the DN or several values; use an `AttributesMapper` for simple projections.

### Section 2: Search Result Methods

#### What You Will Learn

[`SearchResultMethodsTest`](src/test/java/com/javanibble/module_02/section_02/SearchResultMethodsTest.java) compares the methods that end a search. You'll learn:

* `single()` returns exactly one result (lines 65-68). It throws `EmptyResultDataAccessException` when nothing matches (lines 95-97) and `IncorrectResultSizeDataAccessException` when several do (lines 101-103).
* `optional()` is empty when nothing matches, but it still throws when several entries match (lines 88-91 and 104-105).
* `list()` and `set()` return every result (lines 72-76).
* `stream()` reads results lazily over an open connection. Close it with try-with-resources (lines 80-84).
* Without a mapper you get the entries. `list()` and `single()` then return `DirContextOperations` (lines 109-115).
* `toObject`, `toList` and `toEntry` are deprecated in Spring LDAP 4.2. They give the same answers as `map(..).single()`, `map(..).list()` and `single()` (lines 118-127).

Overall, pick the result method that states how many results you expect, and let it fail when the directory disagrees.

### Section 3: Lookups by DN

#### What You Will Learn

[`LookupTest`](src/test/java/com/javanibble/module_02/section_03/LookupTest.java) reads single entries by their DN. You'll learn:

* `search().name(dn)` is a lookup. It searches with object scope at that DN, so it returns exactly that entry (lines 47-54).
* `name` accepts a `String` or a `javax.naming.Name`, such as an `LdapName` from `LdapUtils.newLdapName` (lines 58-63).
* Without a mapper, `single()` returns the entry. The premium group's `member` attribute has two values (lines 67-70).
* A DN in the wrong branch is `NameNotFoundException`. Lucas lives under `c=DE`, and the message shows the full DN that was tried (lines 74-78).

Overall, a lookup is the fastest read when you know the DN, and it fails loudly when the DN is wrong.

### Section 4: Scope and Limits

#### What You Will Learn

[`ScopeAndLimitsTest`](src/test/java/com/javanibble/module_02/section_04/ScopeAndLimitsTest.java) shows how far a search reaches and how many results it may return. You'll learn:

* Subtree is the default scope. All six customers are found two levels below `ou=customers` (lines 48-53).
* One-level scope sees only the direct children. Those are the country entries, not the customers, so the search finds nothing (lines 57-62).
* A count limit truncates silently by default. Two results come back with no hint that four more exist (lines 66-71).
* A strict client reports the truncation. `mutate().ignoreSizeLimitExceededException(false)` makes the same search throw `SizeLimitExceededException` (lines 75-81).
* `defaultSearchControls` apply to every query of a client, such as a count limit of three and a two-second time limit (lines 85-100).
* A query can also set its own time limit, which is sent to the server (lines 104-109).

Overall, scope controls where a search looks and limits control how much it returns, and a silent truncation is easy to miss.

### Section 5: A Customer Directory Service

#### What You Will Learn

[`CustomerDirectoryTest`](src/test/java/com/javanibble/module_02/section_05/CustomerDirectoryTest.java) tests [`CustomerDirectory`](src/main/java/com/javanibble/customers/CustomerDirectory.java), which combines the earlier sections into a service. You'll learn:

* One base query is reused. `customers()` limits every search to `inetOrgPerson` entries under `ou=customers` (lines 87-88 of the service).
* `optional()` suits "find by" methods. An unknown username gives an empty `Optional` (lines 46-50 of the service, lines 49-50 of the test).
* A search on a multi-valued attribute matches any value. Liam is found by his second address (lines 54-56 of the test).
* `like(prefix + "*")` makes a prefix search, which finds Schmidt and Schneider for "Sch" (line 63 of the service, lines 65-68 of the test). The `*` stays a wildcard, so a `*` in the input matches everyone; Module 3 shows the safe forms.
* Group members are absolute DNs. `listPremiumCustomers` removes the base with `LdapUtils.removeFirst` before it looks each member up (lines 73-79 of the service).
* A stream of all customers must be closed (lines 90-91 of the test).

Overall, a directory service is a set of small queries that share one base query and one mapper.

[`LdapTemplateEquivalentsTest`](src/test/java/com/javanibble/module_02/section_05/LdapTemplateEquivalentsTest.java) tests [`TemplateCustomerDirectory`](src/main/java/com/javanibble/customers/TemplateCustomerDirectory.java), the `LdapTemplate` version. You'll learn:

* Both APIs give the same answers. The test compares the two services for Sophie (lines 47-50).
* `LdapTemplate.search` always returns a list, so you pick the first result yourself (lines 31-34 of the template service).
* `searchForObject` expects exactly one result, like `single()`, and throws `EmptyResultDataAccessException` otherwise (lines 54-57 of the test).
* `lookup(dn, mapper)` and an `AttributesMapper` work the same way as with `LdapClient` (lines 61-69 of the test).
* An `LdapClient` can be built from an existing `LdapTemplate` with `LdapClient.create(ldapTemplate)` (line 48 of the test).

Overall, `LdapTemplate` is the older API you will meet in existing code; the mappers and queries carry over unchanged.
