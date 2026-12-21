# Module 5: DirContextAdapter and Context Mappers

This module looks at `DirContextAdapter`, the object behind every `DirContextOperations` that Spring LDAP hands you. It reads entries through the adapter, lets the adapter track your changes and turn them into the smallest set of modifications, creates new entries from an adapter, and configures how multi-valued attributes are changed.

**Guide:** [DirContextAdapter and Context Mappers in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-dircontextadapter/) explains the concepts behind this module step by step.

## Table of Contents

- [Module 5: DirContextAdapter and Context Mappers](#module-5-dircontextadapter-and-context-mappers)
  - [Table of Contents](#table-of-contents)
  - [The Domain](#the-domain)
  - [Test helpers](#test-helpers)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 1: Reading with DirContextAdapter](#section-1-reading-with-dircontextadapter)
    - [Section 2: Modification Tracking](#section-2-modification-tracking)
    - [Section 3: Creating Entries with an Adapter](#section-3-creating-entries-with-an-adapter)
    - [Section 4: Remove by Value and Post-Processors](#section-4-remove-by-value-and-post-processors)

## The Domain

| Class | What it does |
| --- | --- |
| [`CustomerProfile`](src/main/java/com/javanibble/profile/CustomerProfile.java) | A record with a customer's username, full name, e-mail addresses, phone number and preferred language |
| [`CustomerProfileMapper`](src/main/java/com/javanibble/profile/CustomerProfileMapper.java) | An `AbstractContextMapper` that turns an entry into a `CustomerProfile` |
| [`ProfileChanges`](src/main/java/com/javanibble/profile/ProfileChanges.java) | The profile form a customer submits; a `null` field means "not on the form", a blank phone number means "remove it" |
| [`ProfileService`](src/main/java/com/javanibble/profile/ProfileService.java) | Reads a profile, applies a form by letting the adapter work out the modifications, and creates entries from an adapter |

## Test helpers

- [`TestDirectory`](src/test/java/com/javanibble/module_05/support/TestDirectory.java) starts an UnboundID in-memory directory seeded with the Example Bank data, gives an `LdapClient` that binds as the service account, and restores the seed data with `reset()`.
- [`Modifications`](src/test/java/com/javanibble/module_05/support/Modifications.java) describes `ModificationItem`s as readable strings such as `REPLACE mail [emma@example.nl]`, so tests can assert exactly what would be sent.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-05` | 27 tests pass |
| Run one section | `mvn test -pl module-05 -Dtest='com.javanibble.module_05.section_02.*'` | 10 tests pass |
| Run one class | `mvn test -pl module-05 -Dtest=ModificationTrackingTest` | 6 tests pass |

## Sections

### Section 1: Reading with DirContextAdapter

#### What You Will Learn

[`DirContextAdapterReadingTest`](src/test/java/com/javanibble/module_05/section_01/DirContextAdapterReadingTest.java) reads entries through `DirContextOperations`. You'll learn:

* There are getters for one value and for all values. `getStringAttribute` returns the first value, `getStringAttributes` returns them all, and `getAttributeSortedStringSet` returns them sorted (lines 44-48).
* A missing attribute is `null`, not an empty array. Check with `attributeExists` first (lines 53-57).
* Binary values are byte arrays. `userPassword` comes back as `byte[]` from `getObjectAttribute` (lines 62-65).
* The entry knows its relative DN and its absolute name (lines 72-73).
* An entry from a search is a `DirContextAdapter` in update mode, which is what makes Section 2 possible (lines 74-75).

Overall, `DirContextOperations` is a typed view of an entry, and you can find out whether an attribute is there before you read it.

[`CustomerProfileMapperTest`](src/test/java/com/javanibble/module_05/section_01/CustomerProfileMapperTest.java) tests [`CustomerProfileMapper`](src/main/java/com/javanibble/profile/CustomerProfileMapper.java). You'll learn:

* `AbstractContextMapper` does the cast for you. `doMapFromContext` receives a `DirContextOperations` directly (line 18 of the mapper).
* A lookup with a mapper returns a full profile for Emma (lines 44-46 of the test).
* Missing attributes map to `null` or an empty list. Olivia has no phone and no language (line 23 of the mapper, lines 51-55 of the test).
* The same mapper works for searches (lines 60-65).

Overall, a mapper built on `AbstractContextMapper` is the shortest way to turn entries into records.

### Section 2: Modification Tracking

#### What You Will Learn

[`ModificationTrackingTest`](src/test/java/com/javanibble/module_05/section_02/ModificationTrackingTest.java) changes an entry through its adapter and checks which modifications it would send. You'll learn:

* Setting a value the entry already has is no change at all (lines 54-58).
* A changed single value becomes a `REPLACE`, and `getNamesOfModifiedAttributes` lists what changed (lines 63-69).
* A new attribute becomes an `ADD`, and setting a value to `null` becomes a `REMOVE` (lines 74-80).
* A changed multi-valued attribute becomes a remove and an add of only the values that differ. Liam keeps his first address, so it is not sent at all (lines 85-90).
* `addAttributeValue` and `removeAttributeValue` change one value at a time (lines 95-101).
* Nothing is written until you call `modify`. The directory still has the old language until the modification items are sent (lines 106-113).

Overall, an adapter in update mode records what you changed, and `getModificationItems()` turns that into the smallest correct modify request.

[`ProfileServiceTest`](src/test/java/com/javanibble/module_05/section_02/ProfileServiceTest.java) tests [`ProfileService.update`](src/main/java/com/javanibble/profile/ProfileService.java), which applies a profile form this way. You'll learn:

* The service reads the entry, sets every field on the form, and sends only the resulting modifications (lines 36-55 of `ProfileService`).
* A form with no changes sends nothing; the service skips the `modify` call (lines 52-54 of `ProfileService`, lines 54-56 of the test).
* Changing one field sends one `REPLACE` (lines 61-66 of the test).
* An extra e-mail address is an `ADD` of just that address (lines 71-76).
* A blank phone number removes the attribute, because the service sets it to `null` (line 45 of `ProfileService`, lines 81-86 of the test).

Overall, the adapter lets a service apply a whole form without working out by hand which attributes changed.

### Section 3: Creating Entries with an Adapter

#### What You Will Learn

[`CreateWithAdapterTest`](src/test/java/com/javanibble/module_05/section_03/CreateWithAdapterTest.java) builds a new entry in a `DirContextAdapter` before binding it. You'll learn:

* A new adapter is not in update mode. It tracks no modifications; its attributes are simply the new entry (lines 48-53).
* `ProfileService.create` sets the object classes and attributes on a new adapter (lines 60-66 of `ProfileService`).
* `bind(dn).object(adapter)` writes the adapter's attributes, and Noah exists afterwards (line 67 of `ProfileService`, lines 58-63 of the test). Module 16 shows a Spring LDAP 4.2.1 bug in this call when observation is switched on.

Overall, the same adapter type serves for reading, changing and creating entries.

### Section 4: Remove by Value and Post-Processors

#### What You Will Learn

[`RemoveByValueTest`](src/test/java/com/javanibble/module_05/section_04/RemoveByValueTest.java) shows when the adapter changes single values and when it replaces the whole attribute. You'll learn:

* `mail` is changed value by value by default: one `REMOVE` and one `ADD` (lines 68-73).
* An attribute without an equality rule is replaced. The schema gives `facsimileTelephoneNumber` no equality matching rule, so the server could not remove a single value, and the adapter sends a `REPLACE` instead (lines 78-83).
* `setMayRemoveByValue` decides it yourself. A predicate that returns `false` for `mail` turns its change into a `REPLACE` (lines 88-94).
* The server accepts the replace, and Liam has exactly the two new addresses (lines 99-105).

Overall, the adapter changes multi-valued attributes value by value only when the server can match those values.

[`DirContextPostProcessorTest`](src/test/java/com/javanibble/module_05/section_04/DirContextPostProcessorTest.java) configures every adapter a client creates. You'll learn:

* A `dirContextPostProcessor` runs on every adapter. Set it on a copy of the client with `mutate()`; it sees all three German customers (lines 56-64).
* It can set remove-by-value for the whole client, so every multi-valued change becomes a `REPLACE` (lines 69-77).
* An `AttributesMapper` never creates an adapter, so the post-processor never runs (lines 82-92).
* `mutate()` copies the client. The original still sends a remove and an add (lines 97-102).

Overall, a post-processor is the place for adapter settings that every query of a client should share.
