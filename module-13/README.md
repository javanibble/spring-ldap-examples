# Module 13: LDIF Parsing and Bulk Loading

This module reads and writes LDIF, the text format for directory entries. It parses files with `StrictLdifParser` from `spring-ldap-ldif-core`, writes them with a small `LdifWriter` (Spring LDAP has no LDIF writer), generates and bulk-imports 10,000 customers, and reads a group with 2,500 members with `DefaultIncrementalAttributesMapper`.

**Guide:** [LDIF Parsing and Bulk Loading in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-ldif/) explains the concepts behind this module step by step.

## Table of Contents

- [Module 13: LDIF Parsing and Bulk Loading](#module-13-ldif-parsing-and-bulk-loading)
  - [Table of Contents](#table-of-contents)
  - [The Domain](#the-domain)
  - [Test helpers](#test-helpers)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 1: Parsing LDIF](#section-1-parsing-ldif)
    - [Section 2: Writing LDIF](#section-2-writing-ldif)
    - [Section 3: Bulk Import](#section-3-bulk-import)
    - [Section 4: Very Large Attributes](#section-4-very-large-attributes)

## The Domain

| Class | What it does |
| --- | --- |
| [`LdifWriter`](src/main/java/com/javanibble/ldif/LdifWriter.java) | Writes one entry as an LDIF record; values that are not safe as plain text are written in base64, and a blank line ends each record |
| [`CustomerGenerator`](src/main/java/com/javanibble/ldif/CustomerGenerator.java) | Writes any number of generated customers for a country, with Dutch or German surnames (including `ü`, `ä` and `ß`) |
| [`LdifImporter`](src/main/java/com/javanibble/ldif/LdifImporter.java) | Parses an LDIF stream with `StrictLdifParser`, checks each record against a `Specification` (by default `BasicSchemaSpecification`) and binds the valid ones |
| [`ImportReport`](src/main/java/com/javanibble/ldif/ImportReport.java) | How many records were imported and the DNs of the rejected ones |

## Test helpers

[`TestDirectory`](src/test/java/com/javanibble/module_13/support/TestDirectory.java) starts an UnboundID in-memory directory seeded with [`example-bank.ldif`](src/test/resources/example-bank.ldif) (17 records), restores the seed data with `reset()`, and counts entries straight in the server with `count(base, filter)`.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-13` | 13 tests pass |
| Run one section | `mvn test -pl module-13 -Dtest='com.javanibble.module_13.section_01.*'` | 7 tests pass |
| Run one class | `mvn test -pl module-13 -Dtest=StrictLdifParserTest` | 6 tests pass |

## Sections

### Section 1: Parsing LDIF

#### What You Will Learn

[`StrictLdifParserTest`](src/test/java/com/javanibble/module_13/section_01/StrictLdifParserTest.java) reads LDIF with `StrictLdifParser`. You'll learn:

* The parser is built from a stream and is `Iterable`. Use it in a for-each loop inside try-with-resources (lines 37-44).
* Each record is an `LdapAttributes` with its DN. The seed file has 17 records, starting with the root entry (lines 48-52).
* Repeated lines become one multi-valued attribute. Liam's two `mail` lines are one attribute with two values (lines 56-62).
* Base64 values come back as `byte[]`, because base64 can hold text or binary and the parser cannot tell which. Decode them yourself (lines 66-77).
* The parser is strict. A value ending in a space is rejected with the line number (lines 81-84), and change records such as `changetype: delete` are not supported (lines 88-94).
* A `recordValidator` checks every record. A record without `objectClass` stops the parse, and the message gives the line where it starts (lines 98-116).

Overall, `StrictLdifParser` turns an LDIF file into records you can bind, and it stops at the first malformed line.

[`LegacyLdifParserTest`](src/test/java/com/javanibble/module_13/section_01/LegacyLdifParserTest.java) reads the same file with the older `LdifParser`, deprecated since Spring LDAP 4.0.8. You'll learn:

* The old parser is configured with policies and opened, read and closed by hand (lines 31-43).
* It reads the same 17 records (lines 45-46).

Overall, you will meet `LdifParser` in existing code; use `StrictLdifParser` in new code.

### Section 2: Writing LDIF

#### What You Will Learn

[`LdifGenerationTest`](src/test/java/com/javanibble/module_13/section_02/LdifGenerationTest.java) writes LDIF with [`LdifWriter`](src/main/java/com/javanibble/ldif/LdifWriter.java). Spring LDAP has no LDIF writer, and `LdapAttributes.toString()` is deprecated. You'll learn:

* Only plain ASCII is written as plain text. A value with non-ASCII characters or a leading space is written as `name:: base64` (lines 58-76 of `LdifWriter`, lines 45-59 of the test).
* A blank line ends each record, so output written in several parts can be joined (line 50 of `LdifWriter`, line 56 of the test).
* What is written can be read back. Plain values return as `String`, encoded ones as `byte[]` (lines 64-73 of the test).
* The generator writes 10,000 customers into one file, and they all parse (lines 78-82).

Overall, writing LDIF is mostly about deciding which values must be base64-encoded.

### Section 3: Bulk Import

#### What You Will Learn

[`BulkImportTest`](src/test/java/com/javanibble/module_13/section_03/BulkImportTest.java) loads generated customers with [`LdifImporter`](src/main/java/com/javanibble/ldif/LdifImporter.java). You'll learn:

* An import is parse, check, bind. Each record is checked against the specification, made relative to the base, and bound with its own attributes (lines 43-57 of `LdifImporter`).
* The DNs in an LDIF file are absolute, and the context source adds the base itself, so the importer removes it first (line 52 of `LdifImporter`).
* 10,000 customers in two countries are imported, with their non-ASCII surnames intact (lines 57-65 of the test).
* Invalid records are reported, not fatal. `BasicSchemaSpecification` rejects a record without an `objectClass`, and the import goes on (lines 60-66 of `LdifImporter`, lines 70-82 of the test).

Overall, a bulk import is a loop over parsed records; decide up front whether a bad record stops the import or is only reported. The `spring-ldap-ldif-batch` module for Spring Batch has no 4.x release.

### Section 4: Very Large Attributes

#### What You Will Learn

[`IncrementalAttributesTest`](src/test/java/com/javanibble/module_13/section_04/IncrementalAttributesTest.java) reads a `newsletter` group with 2,500 members. You'll learn:

* Active Directory returns at most 1,500 values of an attribute per request. A plain lookup there silently gets only the first 1,500, and the rest must be fetched with range options such as `member;range=1500-*`.
* `DefaultIncrementalAttributesMapper.lookupAttributeValues` repeats the lookup with the next range until the last one, and returns every value in one list (lines 54-57).
* The same code works against a server without range retrieval. UnboundID returns all 2,500 values at once, so the mapper needs one lookup (lines 35-42 and 57).

Overall, read large group memberships with the incremental mapper whenever the code may run against Active Directory.
