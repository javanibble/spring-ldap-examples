# Module 4: Creating, Updating and Deleting Entries

This module writes to the directory with `LdapClient`: registering a new customer with `bind`, hashing their password, changing attributes with `modify` and the three modification operations, renaming and moving entries, and deleting single entries and whole branches. It ends by doing the same writes with `LdapTemplate`.

**Guide:** [Creating, Updating and Deleting Entries in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-writing-entries/) explains the concepts behind this module step by step.

## Table of Contents

- [Module 4: Creating, Updating and Deleting Entries](#module-4-creating-updating-and-deleting-entries)
  - [Table of Contents](#table-of-contents)
  - [The Domain](#the-domain)
  - [Test helpers](#test-helpers)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 1: Registering a Customer](#section-1-registering-a-customer)
    - [Section 2: Modifying Attributes](#section-2-modifying-attributes)
    - [Section 3: Renaming and Moving Entries](#section-3-renaming-and-moving-entries)
    - [Section 4: Deleting and Rebinding](#section-4-deleting-and-rebinding)
    - [Section 5: Writes with LdapTemplate](#section-5-writes-with-ldaptemplate)

## The Domain

| Class | What it does |
| --- | --- |
| [`Registration`](src/main/java/com/javanibble/accounts/Registration.java) | A record for a new customer. It checks the username pattern and a minimum password length of 8, and hides the password in `toString()` |
| [`SshaPasswordHasher`](src/main/java/com/javanibble/accounts/SshaPasswordHasher.java) | Hashes passwords as `{SSHA256}` (SHA-256 with an 8-byte salt) and checks a password against a stored hash |
| [`CustomerAccounts`](src/main/java/com/javanibble/accounts/CustomerAccounts.java) | Registers, changes, renames, closes and deletes customer entries with `LdapClient` |

## Test helpers

- [`TestDirectory`](src/test/java/com/javanibble/module_04/support/TestDirectory.java) starts an UnboundID in-memory directory seeded with the Example Bank data. Every write test calls `reset()` before it runs, so each test starts from the seed data, and `count(base, filter)` checks the directory without going through the code under test.
- [`SampleRegistrations`](src/test/java/com/javanibble/module_04/support/SampleRegistrations.java) gives ready-made registrations: `noah()`, `noahAs(username)` and `secondEmma()`, whose username is already taken.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-04` | 30 tests pass |
| Run one section | `mvn test -pl module-04 -Dtest='com.javanibble.module_04.section_02.*'` | 8 tests pass |
| Run one class | `mvn test -pl module-04 -Dtest=RegisterCustomerTest` | 6 tests pass |

## Sections

### Section 1: Registering a Customer

#### What You Will Learn

[`RegisterCustomerTest`](src/test/java/com/javanibble/module_04/section_01/RegisterCustomerTest.java) adds customers with `CustomerAccounts.register`. You'll learn:

* `bind` creates an entry from a DN and its attributes. `register` builds the DN, fills a `BasicAttributes` with four object classes and the customer's data, and calls `ldapClient.bind(dn).attributes(..).execute()` (lines 46-64 of `CustomerAccounts`). After that, Noah is the seventh customer (lines 59-65 of the test).
* Use `new BasicAttributes(true)`. The `true` makes attribute names case-insensitive, as they are in LDAP (line 49 of `CustomerAccounts`).
* The password is stored hashed. The directory holds `{SSHA256}...`, never the clear text (line 61 of `CustomerAccounts`, lines 70-73 of the test).
* A taken username is `NameAlreadyBoundException`, LDAP result code 68. The existing Emma is left untouched (lines 78-83).
* The parent entry must exist. There is no `c=FR` branch, so the bind fails with `NameNotFoundException` (lines 88-96).
* The server checks the schema. An `inetOrgPerson` without `sn` is a `SchemaViolationException`, and nothing is added (lines 101-111).
* Bad input is stopped before the directory. `Registration` rejects a username with a space (line 27 of `Registration`, lines 116-118 of the test).

Overall, a bind needs the right DN, a parent that exists and attributes that satisfy the schema, and the server tells you exactly which one is wrong.

[`SshaPasswordHasherTest`](src/test/java/com/javanibble/module_04/section_01/SshaPasswordHasherTest.java) tests [`SshaPasswordHasher`](src/main/java/com/javanibble/accounts/SshaPasswordHasher.java). You'll learn:

* A random salt makes equal passwords hash differently. Both hashes still match the password (lines 27-31 of the hasher, lines 50-55 of the test).
* The stored value is digest plus salt, Base64-encoded after a `{SSHA256}` prefix. `matches` splits them again and compares in constant time with `MessageDigest.isEqual` (lines 40-46 of the hasher).
* A wrong password does not match, and neither does a hash in another scheme (lines 60-63 of the test).
* The directory understands the hash. After registering Noah, a bind with his password succeeds and a bind with a wrong one throws `AuthenticationException` (lines 68-76). A bind DN is always absolute (line 70).

Overall, store only salted hashes in a format your directory understands; Module 9 uses them to authenticate customers.

### Section 2: Modifying Attributes

#### What You Will Learn

[`ModifyAttributesTest`](src/test/java/com/javanibble/module_04/section_02/ModifyAttributesTest.java) changes attributes with `ldapClient.modify(dn).attributes(..)` and the three `ModificationItem` operations. You'll learn:

* `REPLACE_ATTRIBUTE` sets new values. Lucas gets a new e-mail address (lines 68-71 of `CustomerAccounts`, lines 65-67 of the test).
* Replace drops every old value. Liam had two addresses, and after the replace he has only the new one (lines 72-74).
* `ADD_ATTRIBUTE` keeps the existing values (lines 75-78 of `CustomerAccounts`, lines 79-81 of the test). Adding a value that is already there is `AttributeInUseException`, result code 20 (lines 86-87).
* `REMOVE_ATTRIBUTE` with a value removes only that value (lines 92-94). Without a value it removes the whole attribute (lines 89-92 of `CustomerAccounts`, lines 99-101 of the test).
* Removing a value that is not there is `NoSuchAttributeException`, result code 16 (lines 106-107).
* The items of one modify are applied together or not at all. A valid replace and a failing remove are sent together, and the replace is rolled back with the remove (lines 112-119).

Overall, choose the operation that says what you mean: replace for one value, add and remove for multi-valued attributes.

### Section 3: Renaming and Moving Entries

#### What You Will Learn

[`RenameAndMoveTest`](src/test/java/com/javanibble/module_04/section_03/RenameAndMoveTest.java) renames and moves entries with `ldapClient.modify(dn).name(newDn)`. You'll learn:

* A rename changes the RDN. `changeUsername` gives Sophie a new DN (line 98 of `CustomerAccounts`). The old `uid` value is removed, everything else moves along, and the old DN no longer exists (lines 53-59 of the test).
* A move is a rename to another parent. Closing Liam's account moves him to `ou=closed` with all his attributes, leaving five customers (lines 103-106 of `CustomerAccounts`, lines 64-68 of the test).
* Renaming onto an existing DN fails with `NameAlreadyBoundException`, and Sophie stays as she was (lines 73-77).
* References are not updated. The `beta-testers` group still lists Sophie's old DN, which now points at nothing (lines 82-85). Module 12 does this kind of multi-step change inside a transaction.

Overall, a rename is cheap for the entry itself, but every DN that points at it must be updated by you.

### Section 4: Deleting and Rebinding

#### What You Will Learn

[`DeleteAndRebindTest`](src/test/java/com/javanibble/module_04/section_04/DeleteAndRebindTest.java) removes entries with `unbind` and replaces them with a rebind. You'll learn:

* `unbind` deletes a leaf entry (line 111 of `CustomerAccounts`, lines 58-60 of the test).
* Deleting a missing entry succeeds silently. JNDI's `Context.unbind` is idempotent by contract (lines 65-66).
* An entry with children cannot be deleted in one step. Deleting `c=DE` throws `ContextNotEmptyException`, and the three German customers are still there (lines 71-75).
* `recursive(true)` deletes the whole branch (line 116 of `CustomerAccounts`, lines 80-83 of the test).
* A rebind replaces every attribute. `replaceExisting(true)` swaps Lucas's entry for one without `telephoneNumber` and `userPassword`, so he can no longer log in (lines 88-102). Use `modify` to change only some attributes.

Overall, delete leaves first or use a recursive delete, and use rebind only when you really mean to replace the whole entry.

### Section 5: Writes with LdapTemplate

#### What You Will Learn

[`LdapTemplateWritesTest`](src/test/java/com/javanibble/module_04/section_05/LdapTemplateWritesTest.java) does the same writes with `LdapTemplate`. You'll learn:

* `bind(dn, null, attributes)` adds an entry. The `null` is the Java object to store, which an LDAP entry does not need (lines 52-60).
* `modifyAttributes` takes an array of `ModificationItem`s (lines 65-71).
* `rename` moves an entry, here Mia to `ou=closed` (lines 76-78).
* `unbind(dn, true)` deletes recursively, removing every Dutch customer (lines 83-85).

Overall, `LdapTemplate` has the same writes as `LdapClient` as single method calls, so code written with it is easy to move to the newer API.
