# Module 6: Object-Directory Mapping (ODM)

This module maps directory entries to annotated Java classes with Spring LDAP's Object-Directory Mapping. It covers `@Entry`, `@Id`, `@Attribute`, `@DnAttribute` and `@Transient`, finds, creates, updates and deletes entities with `LdapTemplate`, manages group membership as a set of DNs, and adds a custom converter. A failure demo shows the mistakes ODM reports.

**Guide:** [Object-Directory Mapping in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-odm/) explains the concepts behind this module step by step.

## Table of Contents

- [Module 6: Object-Directory Mapping (ODM)](#module-6-object-directory-mapping-odm)
  - [Table of Contents](#table-of-contents)
  - [The Domain](#the-domain)
  - [Test helpers](#test-helpers)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 1: Entity Mapping](#section-1-entity-mapping)
    - [Section 2: Finding, Creating, Updating and Deleting](#section-2-finding-creating-updating-and-deleting)
    - [Section 3: Group Membership](#section-3-group-membership)
    - [Section 4: Converters and ODM Failures](#section-4-converters-and-odm-failures)

## The Domain

| Class | What it does |
| --- | --- |
| [`Customer`](src/main/java/com/javanibble/segments/Customer.java) | An `@Entry` for `inetOrgPerson` under `ou=customers`; the username and country come from the DN, the phone number is a `PhoneNumber` and the language a `Locale` |
| [`CustomerGroup`](src/main/java/com/javanibble/segments/CustomerGroup.java) | An `@Entry` for `groupOfNames` under `ou=groups`, whose members are a `Set<Name>` |
| [`PhoneNumber`](src/main/java/com/javanibble/segments/PhoneNumber.java) and [`PhoneNumberConverters`](src/main/java/com/javanibble/segments/PhoneNumberConverters.java) | An international phone number and the two Spring converters to and from its text form |
| [`OdmTemplates`](src/main/java/com/javanibble/segments/OdmTemplates.java) | Builds an `LdapTemplate` whose object-directory mapper knows the phone number converters |
| [`SegmentService`](src/main/java/com/javanibble/segments/SegmentService.java) | Finds customers, reads groups and adds customers to customer segments (groups) |

## Test helpers

[`TestDirectory`](src/test/java/com/javanibble/module_06/support/TestDirectory.java) starts an UnboundID in-memory directory seeded with the Example Bank data, gives a context source that binds as the service account, and restores the seed data with `reset()`.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-06` | 18 tests pass; `OdmFailuresDemoTest` is excluded |
| Run one class | `mvn test -pl module-06 -Dtest=OdmCrudTest` | 6 tests pass |
| Run the failure demo | `mvn test -pl module-06 -Dtest=OdmFailuresDemoTest -DexcludedGroups=none` | 5 tests fail, as intended |

## Sections

### Section 1: Entity Mapping

#### What You Will Learn

[`EntityMappingTest`](src/test/java/com/javanibble/module_06/section_01/EntityMappingTest.java) reads [`Customer`](src/main/java/com/javanibble/segments/Customer.java) entities with `findByDn`. You'll learn:

* `@Attribute` maps an LDAP attribute to a field. `cn` becomes `fullName`, and values are converted to the field type: `Locale` is built in, `PhoneNumber` uses our converter (lines 39-55 of `Customer`, lines 48-54 of the test).
* `@Id` holds the DN, relative to the base (lines 28-29 of `Customer`, line 61 of the test).
* `@DnAttribute` reads a field from the DN. The country comes from the `c=` RDN, and `index` gives its position (lines 31-37 of `Customer`, line 62 of the test). Because the country is also `@Transient`, it is never written as an attribute.
* A multi-valued attribute fills a `List`, and a missing one leaves the field `null` (lines 66-70 of the test).
* `@Transient` fields are not mapped. `selected` is UI state only (lines 57-58 of `Customer`, lines 75-77 of the test).
* `@Entry` becomes a filter. The mapper turns the object classes into an AND filter, and `attributeFor` translates a field name to its attribute (lines 82-86 of the test).

Overall, ODM annotations describe once how an entry and a class relate, and the mapper does the conversion both ways.

### Section 2: Finding, Creating, Updating and Deleting

#### What You Will Learn

[`OdmCrudTest`](src/test/java/com/javanibble/module_06/section_02/OdmCrudTest.java) uses `LdapTemplate`'s ODM methods and [`SegmentService`](src/main/java/com/javanibble/segments/SegmentService.java). You'll learn:

* `find` returns every entity a query matches. ODM adds the `@Entry` object classes to the filter for you (line 40 of `SegmentService`). Olivia in `ou=closed` is outside the query base (lines 60-62 of the test).
* Any query works, such as a branch or a language (lines 67-70).
* `findOne` expects exactly one entity and throws `EmptyResultDataAccessException` otherwise (line 34 of `SegmentService`, lines 75-76 of the test).
* `create` works out the DN from the `@DnAttribute` fields and fills in the `@Id` (lines 81-88 of the test).
* `update` writes the changed fields (lines 93-101).
* `delete` removes the entity's entry (lines 106-108).

Overall, with ODM a directory entry is created, read, changed and deleted as an object, much like a JPA entity.

### Section 3: Group Membership

#### What You Will Learn

[`GroupMembershipTest`](src/test/java/com/javanibble/module_06/section_03/GroupMembershipTest.java) manages [`CustomerGroup`](src/main/java/com/javanibble/segments/CustomerGroup.java) members. You'll learn:

* Members are mapped as a `Set<Name>`. The premium group holds two absolute DNs (line 36 of `CustomerGroup`, lines 53-57 of the test).
* `Name` compares by meaning, so the set refuses Emma's DN written in another case and spacing (lines 62-66).
* Adding a member is a set operation followed by `update`. `addToGroup` makes the DN absolute, adds it, and updates the group only when something changed (lines 48-54 of `SegmentService`, lines 71-75 of the test).
* Adding an existing member changes nothing (lines 80-81).
* Members are resolved back to customers by removing the base and calling `findByDn` (lines 57-61 of `SegmentService`, lines 86-87 of the test).

Overall, model group membership as a set of `Name`s so that duplicates and spelling differences are handled for you.

### Section 4: Converters and ODM Failures

#### What You Will Learn

[`ConvertersTest`](src/test/java/com/javanibble/module_06/section_04/ConvertersTest.java) uses the [`PhoneNumberConverters`](src/main/java/com/javanibble/segments/PhoneNumberConverters.java) registered by [`OdmTemplates`](src/main/java/com/javanibble/segments/OdmTemplates.java). You'll learn:

* Converters are registered on the object-directory mapper. `OdmTemplates` adds Spring LDAP's default converters and both phone number converters to a `DefaultConversionService` (lines 23-30 of `OdmTemplates`).
* Reading converts the string to a `PhoneNumber` (lines 52-55 of the test).
* Writing converts it back. The directory stores the plain string (lines 60-67).

Overall, a pair of converters lets your entities use value types while the directory keeps plain strings.

[`OdmFailuresDemoTest`](src/test/java/com/javanibble/module_06/section_04/OdmFailuresDemoTest.java) fails on purpose, so you can read ODM's error messages. You'll learn:

* An `@Entry` class without an `@Id` field is a `MetaDataException` (lines 41-45 and 61-63).
* Reading an entry with the wrong object classes is an `OdmException`. The premium group is not an `inetOrgPerson` (lines 68-71).
* A field type without a suitable converter fails. Spring tries `URI`'s String constructor, which rejects a phone number (lines 49-56 and 76-79).
* `findAll(Class)` ignores the `@Entry` base. It searches the whole tree, finds Olivia under `ou=closed`, and her two-RDN DN has no position 2 for `@DnAttribute` (lines 84-86). Use `find` with a query base, as Section 2 does.
* A plain `LdapTemplate` does not know your converters, so `PhoneNumber` cannot be mapped (lines 91-94).

Overall, most ODM errors are mapping mistakes that show up on the first read, and their messages name the class and field.
