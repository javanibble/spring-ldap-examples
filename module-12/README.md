# Module 12: Compensating Transactions

This module closes a customer account in several directory steps and makes them all-or-nothing. LDAP itself has no transactions, so Spring LDAP records every change and undoes it when a later step fails. The module configures this with `ContextSourceTransactionManager` and `@Transactional`, looks at how deletes are made reversible with temporary entries, and shows what a compensating transaction cannot do.

**Guide:** [Compensating Transactions in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-transactions/) explains the concepts behind this module step by step.

## Table of Contents

- [Module 12: Compensating Transactions](#module-12-compensating-transactions)
  - [Table of Contents](#table-of-contents)
  - [The Domain](#the-domain)
  - [Test helpers](#test-helpers)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 1: All-or-Nothing Account Closure](#section-1-all-or-nothing-account-closure)
    - [Section 2: Temporary Entries for Deletes](#section-2-temporary-entries-for-deletes)
    - [Section 3: The Limits of Compensation](#section-3-the-limits-of-compensation)

## The Domain

| Class | What it does |
| --- | --- |
| [`AccountClosure`](src/main/java/com/javanibble/closure/AccountClosure.java) | `@Transactional close`: removes the customer from every group, moves the entry to `ou=closed`, and records the closure in the audit trail |
| [`AuditTrail`](src/main/java/com/javanibble/closure/AuditTrail.java) | The outside system that records closures; when it fails, the closure must be undone |
| [`ClosureConfiguration`](src/main/java/com/javanibble/closure/ClosureConfiguration.java) | Wraps the context source in a `TransactionAwareContextSourceProxy`, and declares the `LdapClient`, the `ContextSourceTransactionManager` and `@EnableTransactionManagement` |

## Test helpers

- [`TestDirectory`](src/test/java/com/javanibble/module_12/support/TestDirectory.java) starts an UnboundID in-memory directory seeded with the Example Bank data, restores the seed data with `reset()`, and counts entries straight in the server with `count(base, filter)`.
- [`SwitchableAuditTrail`](src/test/java/com/javanibble/module_12/section_01/SwitchableAuditTrail.java) records closures and can be told to fail from now on with "Audit system unavailable".

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-12` | 10 tests pass |
| Run one class | `mvn test -pl module-12 -Dtest=CompensatingTransactionTest` | 4 tests pass |

## Sections

### Section 1: All-or-Nothing Account Closure

#### What You Will Learn

[`CompensatingTransactionTest`](src/test/java/com/javanibble/module_12/section_01/CompensatingTransactionTest.java) closes Lucas's account with [`AccountClosure`](src/main/java/com/javanibble/closure/AccountClosure.java), configured by [`ClosureConfiguration`](src/main/java/com/javanibble/closure/ClosureConfiguration.java). You'll learn:

* Three pieces make it work. The proxy gives every operation in a transaction the same connection and records the changes, the client uses the proxy, and the transaction manager undoes the changes on rollback (lines 25-38 of `ClosureConfiguration`).
* `@Transactional` marks the unit of work. Removing the group memberships, moving the entry and writing the audit record form one transaction (lines 42-53 of `AccountClosure`).
* A successful closure commits every step (lines 78-83 of the test).
* A failed step rolls back the others. When the audit trail throws, the entry moves back to `ou=customers` and Lucas is in both groups again (lines 88-95).
* Without a transaction the account is half closed: moved and removed from the groups, but never audited (lines 100-107).
* The transaction comes from a Spring proxy, which is why `AccountClosure` is not `final` (lines 111-112 of the test).

Overall, a compensating transaction makes several directory changes look atomic by undoing the completed ones when a later step fails.

### Section 2: Temporary Entries for Deletes

#### What You Will Learn

[`TempEntryRenamingTest`](src/test/java/com/javanibble/module_12/section_02/TempEntryRenamingTest.java) shows how a delete is made reversible. You'll learn:

* Inside a transaction, a delete is a rename. The default strategy renames Mia to `uid=mia_temp`, and only the commit deletes the temporary entry (lines 67-78).
* `DifferentSubtreeTempEntryRenamingStrategy` moves the entry to another branch instead, so searches below `ou=customers` no longer find it (lines 83-97).
* A rollback renames the entry back (lines 102-111).

Overall, Spring LDAP can undo a delete only because it never deletes before the commit.

### Section 3: The Limits of Compensation

#### What You Will Learn

[`TransactionLimitsTest`](src/test/java/com/javanibble/module_12/section_03/TransactionLimitsTest.java) shows what compensating transactions do not give you. You'll learn:

* There is no isolation. A client outside the transaction sees Finn in `ou=closed` straight away, before the rollback moves him back (lines 51-64).
* The transaction manager refuses an anonymous read-only context source, with a clear message (lines 69-77).
* The JDBC integration is gone. `ContextSourceAndDataSourceTransactionManager` no longer exists in Spring LDAP 4 (lines 82-84).

Overall, a compensating transaction is only an undo log: other clients can see the changes in between, and the compensation itself can fail.
