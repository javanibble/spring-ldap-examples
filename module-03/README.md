# Module 3: Queries, Filters and Distinguished Names

This module builds search filters with `LdapQueryBuilder` and the filter classes, shows how LDAP injection works and how Spring LDAP's escaping prevents it, and builds and takes apart distinguished names with `LdapNameBuilder` and `LdapUtils`. It ends with a small helper that builds the DN of every Example Bank customer.

**Guide:** [Queries, Filters and Distinguished Names in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-queries-filters/) explains the concepts behind this module step by step.

## Table of Contents

- [Module 3: Queries, Filters and Distinguished Names](#module-3-queries-filters-and-distinguished-names)
  - [Table of Contents](#table-of-contents)
  - [The Domain](#the-domain)
  - [Test helpers](#test-helpers)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 1: The Query Builder](#section-1-the-query-builder)
    - [Section 2: Filter Classes](#section-2-filter-classes)
    - [Section 3: LDAP Injection](#section-3-ldap-injection)
    - [Section 4: Building Distinguished Names](#section-4-building-distinguished-names)

## The Domain

| Class | What it does |
| --- | --- |
| [`UnsafeLoginLookup`](src/main/java/com/javanibble/login/UnsafeLoginLookup.java) | Finds the customers that match a login name by gluing the input into a filter string. It is vulnerable on purpose |
| [`SafeLoginLookup`](src/main/java/com/javanibble/login/SafeLoginLookup.java) | The same lookup with the query builder and with a `{0}` filter template, both of which escape the input |
| [`CustomerDns`](src/main/java/com/javanibble/dn/CustomerDns.java) | Builds a customer DN from a username and a country, converts between relative and absolute DNs, and reads the username and country back |

## Test helpers

[`TestDirectory`](src/test/java/com/javanibble/module_03/support/TestDirectory.java) starts an UnboundID in-memory directory seeded with the Example Bank data, and gives an `LdapClient` that binds as the service account.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-03` | 34 tests pass; `InjectionFailuresDemoTest` is excluded |
| Run one class | `mvn test -pl module-03 -Dtest=LdapInjectionTest` | 9 tests pass |
| Run the failure demo | `mvn test -pl module-03 -Dtest=InjectionFailuresDemoTest -DexcludedGroups=none` | 3 tests fail, as intended |

## Sections

### Section 1: The Query Builder

#### What You Will Learn

[`LdapQueryBuilderTest`](src/test/java/com/javanibble/module_03/section_01/LdapQueryBuilderTest.java) builds queries with `LdapQueryBuilder.query()` and checks both the encoded filter and the customers it finds. You'll learn:

* `is` is an equality match. `where("preferredLanguage").is("de")` encodes to `(preferredLanguage=de)` and finds Lucas and Mia (lines 52-55).
* `like` keeps `*` as a wildcard. `like("*Schn*")` finds Finn Schneider (lines 60-63), so never pass raw user input to `like`; Section 3 shows why.
* `whitespaceWildcardsLike` turns every space into a wildcard. "emma vries" becomes `(cn=*emma*vries*)`, and the match ignores case because `cn` does (lines 68-71).
* `gte` and `lte` compare in the attribute's ordering. `uid` between "l" and "m" finds Lucas and Liam but not Mia, because "mia" sorts after "m" (lines 76-79).
* `isPresent` and `not` build presence filters. The four customers without a phone number are found with `(!(telephoneNumber=*))` (lines 84-89).
* A nested `query()` groups conditions. Passing one to `and(...)` mixes an AND with an OR (lines 94-100).
* A query also carries the base, scope, attributes and count limit (lines 105-116).

Overall, the query builder writes the filter for you, and the encoded filter is the easiest way to see what it did.

### Section 2: Filter Classes

#### What You Will Learn

[`FilterClassesTest`](src/test/java/com/javanibble/module_03/section_02/FilterClassesTest.java) uses the filter classes behind the query builder. You'll learn:

* `EqualsFilter` escapes its value. Brackets and `*` in "Emma (NL)*" become `\28`, `\29` and `\2a` (line 53).
* `LikeFilter` escapes everything except `*` (line 58).
* `PresentFilter` and `NotFilter` give `(mail=*)` and `(!(mail=*))` (lines 63-64).
* Filters can be built in a loop. An `OrFilter` gets one `EqualsFilter` per username and is wrapped in an `AndFilter`; "noah" matches nobody, so the search finds Emma and Mia (lines 69-81).
* `HardcodedFilter` is copied as it is. That is fine for a constant such as the group filter (lines 86-93), but it never escapes anything.
* The filter classes do not check syntax. A `HardcodedFilter` with a missing `)` encodes without complaint, and only the server will reject it (lines 98-100).

Overall, the filter classes give you full control, and the safe ones escape values for you.

### Section 3: LDAP Injection

#### What You Will Learn

[`LdapInjectionTest`](src/test/java/com/javanibble/module_03/section_03/LdapInjectionTest.java) compares [`UnsafeLoginLookup`](src/main/java/com/javanibble/login/UnsafeLoginLookup.java) with [`SafeLoginLookup`](src/main/java/com/javanibble/login/SafeLoginLookup.java). You'll learn:

* String concatenation makes the input part of the filter. The unsafe lookup glues the login name into the filter (line 29 of `UnsafeLoginLookup`), and `filter(String)` uses it as it is (line 31).
* An injected login name matches everyone. "`*)(uid=*`" turns the filter into `(&(objectClass=inetOrgPerson)(uid=*)(uid=*))`, and even a lone `*` finds all six customers (lines 54-56 of the test).
* Both safe forms treat the input as text. The parameterized test passes four attacks to `where(..).is(..)` (line 31 of `SafeLoginLookup`) and to the `{0}` template (line 39), and neither finds anyone (lines 59-63 of the test).
* Escaping is visible in the encoded filter. Every special character becomes `\xx`, the same as `LdapEncoder.filterEncode` (lines 68-71).
* Template placeholders are escaped too, including the backslash (lines 76-78).
* Since Spring LDAP 4.2 attribute names are validated. `"uid)(cn"` as an attribute name throws `IllegalArgumentException`, while valid names still work (lines 83-86).

Overall, never build a filter from strings: use the query builder or a `{0}` template and let Spring LDAP escape the input.

[`InjectionFailuresDemoTest`](src/test/java/com/javanibble/module_03/section_03/InjectionFailuresDemoTest.java) fails on purpose, so you can read the failures. You'll learn:

* The injected login name returns all six customers instead of none (lines 40-41).
* A broken filter is an exception. "`emma)(`" makes the filter invalid, and the server answers with `InvalidSearchFilterException` (lines 46-48).
* The third failure is Spring LDAP protecting you. The builder refuses the attribute name `uid)(cn` before anything reaches the server (lines 53-55).

Overall, the first two failures are what an attacker sees; the third is the guard added in Spring LDAP 4.2.

### Section 4: Building Distinguished Names

#### What You Will Learn

[`LdapNameBuilderTest`](src/test/java/com/javanibble/module_03/section_04/LdapNameBuilderTest.java) builds DNs with `LdapNameBuilder`. You'll learn:

* You add RDNs from the root towards the entry. Adding `c=NL` and then `uid=emma` to `ou=customers` gives `uid=emma,c=NL,ou=customers` (lines 27-32).
* You can start from an empty name or from any base (lines 37-41).
* Values are escaped. "Bakker, Liam" becomes `Bakker\, Liam`, the DN still has two RDNs, and `LdapUtils.getStringValue` reads the value back without the escape (lines 46-50).
* A malicious value stays one RDN. Both `,` and `=` in "eve,ou=applications" are escaped, so it cannot move the entry to another branch (lines 55-58).
* `LdapName` compares by meaning. Upper-case attribute types and extra spaces make no difference (lines 63-64).
* `LdapEncoder.nameEncode` is the escaping on its own (lines 69-70).

Overall, build DNs with `LdapNameBuilder`, not by joining strings, for the same reason you build filters with the query builder.

[`CustomerDnsTest`](src/test/java/com/javanibble/module_03/section_04/CustomerDnsTest.java) tests [`CustomerDns`](src/main/java/com/javanibble/dn/CustomerDns.java), which wraps those tools for the Example Bank. You'll learn:

* A domain helper hides the DN layout. `customer(username, country)` checks the country and builds the DN with `LdapNameBuilder` (lines 32-41 of `CustomerDns`), and the result finds Emma (lines 46-49 of the test).
* A country without customers is rejected with a clear message (lines 35-36 of `CustomerDns`, lines 54-56 of the test).
* `LdapUtils.getStringValue` reads a value back out of a DN, here the username and the country (lines 54-59 of `CustomerDns`, lines 61-64 of the test).
* `LdapUtils.prepend` and `removeFirst` convert between relative and absolute DNs (lines 45-51 of `CustomerDns`, lines 69-73 of the test).
* Group members are stored as absolute DNs (lines 78-80 of the test).
* Passing an absolute DN to the client adds the base twice. The client prepends its own base, so the lookup fails with `NameNotFoundException` (lines 85-89 of the test).

Overall, keep DN rules in one class, and be clear everywhere about whether a DN is relative or absolute.
