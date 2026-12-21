# Module 9: Authenticating Customers

This module checks customer passwords against the directory. It uses `LdapClient.authenticate()`, which searches for the customer's entry and then binds as that customer. It shows what happens with wrong passwords, unknown users and empty passwords. It then builds a login service that locks an account after five failures, and a password service that changes and resets passwords.

**Guide:** [Authenticating Customers With Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-authentication/) explains the concepts behind this module step by step.

## Table of Contents

- [Module 9: Authenticating Customers](#module-9-authenticating-customers)
  - [Table of Contents](#table-of-contents)
  - [The Domain](#the-domain)
  - [Test helpers](#test-helpers)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 1: Authenticating with a Bind](#section-1-authenticating-with-a-bind)
    - [Section 2: Empty Passwords and Other Traps](#section-2-empty-passwords-and-other-traps)
    - [Section 3: A Login Service with Lockout](#section-3-a-login-service-with-lockout)
    - [Section 4: Changing and Resetting Passwords](#section-4-changing-and-resetting-passwords)

## The Domain

| Class | What it does |
| --- | --- |
| [`CustomerAuthenticator`](src/main/java/com/javanibble/authentication/CustomerAuthenticator.java) | Checks a password, signs a customer in and reads their profile as that customer, and does the same check by hand with the context source; blank passwords are refused before anything is sent |
| [`SignedInCustomer`](src/main/java/com/javanibble/authentication/SignedInCustomer.java) | The customer's username, full name and preferred language, read after a successful bind |
| [`LoginResult`](src/main/java/com/javanibble/authentication/LoginResult.java) | A sealed interface: `Success`, `Failed(attemptsLeft)` or `LockedOut` |
| [`LoginService`](src/main/java/com/javanibble/authentication/LoginService.java) | Counts failed logins per username and locks the account after `MAX_ATTEMPTS` (5); `unlock` clears the count |
| [`PasswordService`](src/main/java/com/javanibble/authentication/PasswordService.java) | Changes a password as the customer, after checking the current one, and resets it to a 16-character temporary password |

## Test helpers

[`TestDirectory`](src/test/java/com/javanibble/module_09/support/TestDirectory.java) starts an UnboundID in-memory directory seeded with the Example Bank data. It hashes passwords to `{SSHA256}` the way OpenLDAP does, so every customer can bind with `<Name>-2026` (for example `Emma-2026`). It gives a context source and an `LdapClient` that bind as the service account, and `server()` gives tests direct access to the stored entries.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-09` | 29 tests pass; `AuthenticationFailuresDemoTest` is excluded |
| Run one section | `mvn test -pl module-09 -Dtest='com.javanibble.module_09.section_01.*'` | 12 tests pass |
| Run one class | `mvn test -pl module-09 -Dtest=AuthenticateTest` | 6 tests pass |
| Run the failure demo | `mvn test -pl module-09 -Dtest=AuthenticationFailuresDemoTest -DexcludedGroups=none` | 3 tests fail, as intended |

## Sections

### Section 1: Authenticating with a Bind

#### What You Will Learn

[`AuthenticateTest`](src/test/java/com/javanibble/module_09/section_01/AuthenticateTest.java) calls `ldapClient.authenticate()` directly. You'll learn:

* Authentication is a search followed by a bind. The query finds the customer's entry, and the bind with their DN and password is the actual check (lines 61-64).
* A wrong password is `AuthenticationException` with LDAP result code 49, invalid credentials (lines 69-74).
* An unknown username is `EmptyResultDataAccessException`, not the `AuthenticationException` the Javadoc promises (lines 79-83). Section 2's demo shows this as a failure.
* The query must find exactly one entry. Two matches give `IncorrectResultSizeDataAccessException` before any bind (lines 88-92).
* An entry without a password cannot log in. Olivia's closed account has no `userPassword` (lines 97-101).
* A mapper runs on the customer's own connection. `execute(mapper)` passes the authenticated `DirContext` and both forms of the entry's DN (lines 106-115).

Overall, a bind as the user is the check: the server compares the password, so the application never needs to read the stored hash.

[`CustomerAuthenticatorTest`](src/test/java/com/javanibble/module_09/section_01/CustomerAuthenticatorTest.java) tests [`CustomerAuthenticator`](src/main/java/com/javanibble/authentication/CustomerAuthenticator.java). You'll learn:

* The query limits itself. `customerNamed` searches only `inetOrgPerson` entries under `ou=customers` and asks for at most two results, enough to detect a duplicate (lines 40-43 of `CustomerAuthenticator`).
* A wrong password and an unknown user give the same answer. `checkPassword` catches both exceptions and returns `false`, so a caller cannot discover which usernames exist (lines 47-56 of `CustomerAuthenticator`, lines 42-44 of the test).
* `signIn` reads the profile as the customer. An `AuthenticatedLdapEntryContextMapper` reads three attributes over the authenticated connection (lines 64-78 of `CustomerAuthenticator`, lines 49-51 of the test).
* The hand-written version shows what happens inside. It searches for the entry, then binds with `contextSource.getContext(dn, password)` and always closes the connection (lines 85-100 of `CustomerAuthenticator`, lines 56-58 of the test).

Overall, wrap `authenticate()` in a small service that turns every failure into the same answer.

[`LegacyAuthenticateTest`](src/test/java/com/javanibble/module_09/section_01/LegacyAuthenticateTest.java) shows the `LdapTemplate.authenticate` methods you will meet in older code. You'll learn:

* The deprecated form returns a boolean and does not say why it failed (lines 46-49).
* An `AuthenticationErrorCallback` is the only way to see the reason. The cast chooses between two overloads (lines 53-61).
* The current form takes an `LdapQuery` and throws on failure, like `LdapClient` (lines 65-69).

Overall, prefer the forms that throw, because a boolean hides the reason a login failed.

### Section 2: Empty Passwords and Other Traps

#### What You Will Learn

[`EmptyPasswordTest`](src/test/java/com/javanibble/module_09/section_02/EmptyPasswordTest.java) covers the classic LDAP login bug. A bind with a DN and an empty password is an *unauthenticated* bind, and some servers accept it as anonymous. You'll learn:

* Spring LDAP refuses an empty password before it binds, with "password must be provided when userDn is set" (lines 59-64).
* Raw JNDI sends it. This server refuses it with result code 53, but you cannot rely on every server doing so (lines 69-79).
* Check for blank passwords yourself. `null`, empty, a space and a tab never reach the directory through any `CustomerAuthenticator` method (lines 48-49 of `CustomerAuthenticator`, lines 82-88 of the test).

Overall, treat a blank password as a failed login in your own code, whatever the library or the server would do with it.

[`AuthenticationFailuresDemoTest`](src/test/java/com/javanibble/module_09/section_02/AuthenticationFailuresDemoTest.java) fails on purpose, so you can read the messages. You'll learn:

* An unknown user is not an `AuthenticationException`. The failure shows the real `EmptyResultDataAccessException` (lines 39-45).
* An empty password does not let Emma in; Spring LDAP stops it (lines 50-55).
* A closed account cannot log in. Olivia's bind fails with result code 49 (lines 60-66).

Overall, the last two failures are protections working; the first one shows a gap between the documentation and the code.

### Section 3: A Login Service with Lockout

#### What You Will Learn

[`LoginServiceTest`](src/test/java/com/javanibble/module_09/section_03/LoginServiceTest.java) tests [`LoginService`](src/main/java/com/javanibble/authentication/LoginService.java). You'll learn:

* A sealed result type makes callers handle every case. The `switch` in the test has no `default`, so a new `LoginResult` would stop it compiling (lines 51-56 of the test).
* A successful login returns the signed-in customer (lines 61-62).
* Five failures lock the account. Each failure reports the attempts left, and the fifth returns `LockedOut` (line 36 of `LoginService`, lines 67-72 of the test).
* A locked account refuses even the right password. The service does not bind at all (lines 27-29 of `LoginService`, lines 77-81 of the test).
* `unlock` and a successful login both reset the count (lines 85-102).
* Unknown usernames count as failures too, so they look exactly like wrong passwords (line 35 of `LoginService`, lines 106-107 of the test).

Overall, lockout is application logic around the bind; many production directories can also enforce it themselves with a password policy.

### Section 4: Changing and Resetting Passwords

#### What You Will Learn

[`PasswordServiceTest`](src/test/java/com/javanibble/module_09/section_04/PasswordServiceTest.java) tests [`PasswordService`](src/main/java/com/javanibble/authentication/PasswordService.java). You'll learn:

* A password change is made as the customer. The service authenticates with the current password and replaces `userPassword` over that same connection (lines 45-57 of `PasswordService`, lines 56-59 of the test).
* The server hashes the new password. The service sends clear text over the bind, and the stored value is `{SSHA256}` (lines 64-68 of the test).
* A wrong current password fails the bind, so nothing changes (lines 73-76).
* Weak passwords are refused before any bind: too short, or the same as the current one (lines 37-44 of `PasswordService`, lines 81-86 of the test).
* A reset sets a 16-character temporary password from an alphabet without look-alike characters (lines 61-76 of `PasswordService`, lines 91-95 of the test).

Overall, change passwords as the user and validate them first. In production, send them only over TLS, as Module 8 shows.
