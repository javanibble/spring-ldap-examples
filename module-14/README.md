# Module 14: Spring Security LDAP Login

This module signs customers in to an online-banking web application with Spring Security's LDAP support. It compares the bind and password-comparison authenticators, turns directory groups into roles, maps the customer's entry to `UserDetails`, and wires everything into a Spring Boot application with form login and role-based access.

**Guide:** [Spring Security LDAP Login](https://www.javanibble.com/spring-ldap-guides/ldap-spring-security/) explains the concepts behind this module step by step.

## Table of Contents

- [Module 14: Spring Security LDAP Login](#module-14-spring-security-ldap-login)
  - [Table of Contents](#table-of-contents)
  - [The Domain](#the-domain)
  - [Test helpers](#test-helpers)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 1: Bind and Password-Comparison Authenticators](#section-1-bind-and-password-comparison-authenticators)
    - [Section 2: Authorities and User Details](#section-2-authorities-and-user-details)
    - [Section 3: Form Login in Spring Boot](#section-3-form-login-in-spring-boot)
    - [Section 4: Authorization on the Dashboard](#section-4-authorization-on-the-dashboard)

## The Domain

| Class | What it does |
| --- | --- |
| [`BankingApplication`](src/main/java/com/javanibble/banking/BankingApplication.java) | The Spring Boot application; [`application.properties`](src/main/resources/application.properties) starts Boot's embedded LDAP server and sets the service account |
| [`SecurityConfiguration`](src/main/java/com/javanibble/banking/SecurityConfiguration.java) | Form login, URL rules, and an LDAP bind `AuthenticationManager` that finds customers under `ou=customers` and their roles under `ou=groups` |
| [`DashboardController`](src/main/java/com/javanibble/banking/DashboardController.java) | The endpoints below |

| Endpoint | Access | Returns |
| --- | --- | --- |
| `GET /` | Everyone | A welcome text |
| `GET /dashboard` | Signed-in customers | A greeting with the customer's full name and the sections they may see: premium and beta-tester customers get an extra section each |
| `GET /premium/offers` | `ROLE_PREMIUM` | The premium offers |

## Test helpers

- [`TestDirectory`](src/test/java/com/javanibble/module_14/support/TestDirectory.java) starts an UnboundID in-memory directory seeded with the Example Bank data, with passwords hashed to `{SSHA256}`. Sections 1 and 2 use it; Sections 3 and 4 use Boot's embedded server.
- [`SecurityContextSources`](src/test/java/com/javanibble/module_14/support/SecurityContextSources.java) gives a `DefaultSpringSecurityContextSource` that binds as the service account.
- [`Ssha256PasswordEncoder`](src/test/java/com/javanibble/module_14/section_01/Ssha256PasswordEncoder.java) is a `PasswordEncoder` for the directory's `{SSHA256}` hashes.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-14` | 20 tests pass |
| Run one section | `mvn test -pl module-14 -Dtest='com.javanibble.module_14.section_01.*'` | 7 tests pass |
| Run one class | `mvn test -pl module-14 -Dtest=OnlineBankingLoginTest` | 4 tests pass |

## Sections

### Section 1: Bind and Password-Comparison Authenticators

#### What You Will Learn

[`BindAuthenticatorTest`](src/test/java/com/javanibble/module_14/section_01/BindAuthenticatorTest.java) uses Spring Security's `BindAuthenticator`. You'll learn:

* The authenticator searches for the user, then binds as the user. `FilterBasedLdapUserSearch` finds the entry with the service account (lines 54-57).
* A successful bind returns the customer's entry (lines 61-65).
* The authenticator says why it failed: "Bad credentials" for a wrong password, `UsernameNotFoundException` "user not found" for an unknown user (lines 69-75).
* The provider hides unknown users. `LdapAuthenticationProvider` turns "user not found" into "Bad credentials", so a login form cannot be used to find usernames (lines 79-84).
* An empty password is refused before any bind, with "Empty Password" (lines 88-91). Module 9 explains why that matters.
* DN patterns skip the search. Each pattern is tried in turn until a bind succeeds (lines 95-100).

Overall, `BindAuthenticator` lets the directory check the password, and `LdapAuthenticationProvider` makes every failure look the same to the user.

[`PasswordComparisonAuthenticatorTest`](src/test/java/com/javanibble/module_14/section_01/PasswordComparisonAuthenticatorTest.java) checks passwords without binding as the user. You'll learn:

* An LDAP compare cannot match a salted hash. By default, the authenticator encodes the typed password and asks the server to compare it, which fails even for the right password (lines 58-60).
* Reading the hash and matching it locally works. With `setUsePasswordAttrCompare(true)` and an encoder that understands `{SSHA256}`, the encoder's `matches` does the check (lines 64-72).
* The service account must be allowed to read `userPassword` for this, which a bind never needs.

Overall, prefer the bind authenticator; password comparison needs read access to hashes and an encoder that matches the directory's scheme.

### Section 2: Authorities and User Details

#### What You Will Learn

[`AuthoritiesAndUserDetailsTest`](src/test/java/com/javanibble/module_14/section_02/AuthoritiesAndUserDetailsTest.java) turns groups into roles and the entry into a principal. You'll learn:

* `DefaultLdapAuthoritiesPopulator` turns groups into roles. It searches `ou=groups` for groups with the user as a member and makes each `cn` a role: `ROLE_PREMIUM` and `ROLE_BETA-TESTERS` for Lucas (lines 60-66).
* The prefix and upper-casing can be changed, and a customer without groups gets no roles (lines 70-77).
* The default principal keeps the DN and also the password hash. Spring Security 7 also adds a `FACTOR_PASSWORD` authority that records how the user signed in (lines 81-92).
* `ProviderManager` erases credentials after a login. The principal's hash and the typed password are both gone (lines 96-103).
* `InetOrgPersonContextMapper` keeps the profile: full name, first e-mail address and username (lines 107-117).

Overall, the authorities populator and the context mapper decide what the application knows about a signed-in customer.

### Section 3: Form Login in Spring Boot

#### What You Will Learn

[`OnlineBankingLoginTest`](src/test/java/com/javanibble/module_14/section_03/OnlineBankingLoginTest.java) signs in to the running application through [`SecurityConfiguration`](src/main/java/com/javanibble/banking/SecurityConfiguration.java). You'll learn:

* `LdapBindAuthenticationManagerFactory` puts it all together: user search base and filter, the authorities populator and the context mapper (lines 50-58 of `SecurityConfiguration`).
* Groups are matched by `member` and named by `cn` (lines 42-48 of `SecurityConfiguration`).
* The right password signs in with the customer's roles and redirects to `/` (lines 36-39 of the test).
* A wrong password and an unknown user both redirect to `/login?error` (lines 43-49).
* Protected pages redirect to the login page (line 54).
* After login, the dashboard greets Lucas by his full name from the directory and shows both extra sections (lines 43-46 of `DashboardController`, lines 58-69 of the test).

Overall, in Spring Boot an LDAP login is a few lines of configuration, and the directory supplies identity, password check and roles.

### Section 4: Authorization on the Dashboard

#### What You Will Learn

[`DashboardAuthorizationTest`](src/test/java/com/javanibble/module_14/section_04/DashboardAuthorizationTest.java) checks the URL rules of [`SecurityConfiguration`](src/main/java/com/javanibble/banking/SecurityConfiguration.java). You'll learn:

* `@WithMockUser` tests authorization without the directory. The controller then greets the user by username, because there is no `InetOrgPerson` (lines 43-45 of `DashboardController`, lines 33-39 of the test).
* `hasRole("PREMIUM")` lets premium customers open the offers (line 36 of `SecurityConfiguration`, lines 43-45 of the test).
* Other customers get 403 Forbidden (lines 49-51).
* The welcome page is public (line 35 of `SecurityConfiguration`, lines 55-56 of the test).

Overall, test authorization rules with mock users and test the LDAP login separately, as Section 3 does.
