# Module 8: Configuration and Connection Pooling

This module configures how Spring LDAP connects: several server URLs with failover, JNDI environment properties such as timeouts, anonymous reads, injecting the base DN, StartTLS and LDAPS with your own trust store, the `LdapTemplate` options you will meet in existing code, and a connection pool built on Commons Pool 2.

**Guide:** [Configuration and Connection Pooling in Spring LDAP](https://www.javanibble.com/spring-ldap-guides/ldap-configuration-pooling/) explains the concepts behind this module step by step.

## Table of Contents

- [Module 8: Configuration and Connection Pooling](#module-8-configuration-and-connection-pooling)
  - [Table of Contents](#table-of-contents)
  - [The Domain](#the-domain)
  - [Test helpers](#test-helpers)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 1: Context Source Configuration](#section-1-context-source-configuration)
    - [Section 2: StartTLS and LDAPS](#section-2-starttls-and-ldaps)
    - [Section 3: LdapTemplate Options](#section-3-ldaptemplate-options)
    - [Section 4: Connection Pooling](#section-4-connection-pooling)

## The Domain

| Class | What it does |
| --- | --- |
| [`DirectoryConnections`](src/main/java/com/javanibble/connectivity/DirectoryConnections.java) | Factory methods for the four ways this module connects: a service account with failover and timeouts, StartTLS, LDAPS, and a pool |
| [`TrustStores`](src/main/java/com/javanibble/connectivity/TrustStores.java) | Loads a PKCS12 trust store into an `SSLSocketFactory` |
| [`LdapsSocketFactory`](src/main/java/com/javanibble/connectivity/LdapsSocketFactory.java) | The socket factory class JNDI needs for LDAPS: JNDI accepts only a class name, so this class delegates to a factory set at runtime |
| [`GroupDirectory`](src/main/java/com/javanibble/connectivity/GroupDirectory.java) | Lists the usernames in a group; it implements `BaseLdapNameAware` so Spring gives it the base DN |

## Test helpers

[`TestDirectory`](src/test/java/com/javanibble/module_08/support/TestDirectory.java) starts an UnboundID in-memory directory with two listeners: plain LDAP, which also accepts StartTLS, and LDAPS. Both use the self-signed test certificate in [`tls/directory-keystore.p12`](src/test/resources/tls/directory-keystore.p12); the matching [`tls/client-truststore.p12`](src/test/resources/tls/client-truststore.p12) trusts it (password `changeit`). It keeps an access log, so `connectionsOpened()` counts real connections, and `dropAllConnections()` simulates a network failure.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-08` | 17 tests pass |
| Run one section | `mvn test -pl module-08 -Dtest='com.javanibble.module_08.section_01.*'` | 6 tests pass |
| Run one class | `mvn test -pl module-08 -Dtest=PooledContextSourceTest` | 5 tests pass |

## Sections

### Section 1: Context Source Configuration

#### What You Will Learn

[`ContextSourceConfigurationTest`](src/test/java/com/javanibble/module_08/section_01/ContextSourceConfigurationTest.java) configures `LdapContextSource` through [`DirectoryConnections.serviceAccount`](src/main/java/com/javanibble/connectivity/DirectoryConnections.java). You'll learn:

* Several URLs give failover. JNDI tries them in order, so a dead first server is skipped (lines 35-46 of `DirectoryConnections`, lines 56-63 of the test).
* When no URL answers, you get `CommunicationException` (lines 68-72).
* Base environment properties are passed straight to JNDI. The connect and read timeouts are JNDI property names, and they show up in the connection's environment next to the bind DN (lines 42-44 of `DirectoryConnections`, lines 77-87 of the test). Module 15 shows which timeout applies when.
* `afterPropertiesSet()` must be called when you build a context source by hand; Spring calls it for beans (line 45 of `DirectoryConnections`).
* `setAnonymousReadOnly(true)` reads without credentials. Read-only connections bind anonymously, while read-write connections still use the service account (lines 93-108). Many directories, including the one in Module 1, refuse anonymous reads.

Overall, `LdapContextSource` is the single place where URLs, credentials and JNDI settings are configured, and every operation gets its connections from it.

[`BaseLdapPathAwareTest`](src/test/java/com/javanibble/module_08/section_01/BaseLdapPathAwareTest.java) gives [`GroupDirectory`](src/main/java/com/javanibble/connectivity/GroupDirectory.java) the base DN. You'll learn:

* `BaseLdapPathBeanPostProcessor` injects the base DN into every bean that implements `BaseLdapNameAware`. Declare it `static`, because post-processors are created early (lines 39-42 of the test, lines 29-31 of `GroupDirectory`).
* The base turns absolute member DNs into relative ones (lines 41-44 of `GroupDirectory`, lines 64-65 of the test).

Overall, let Spring inject the base DN instead of repeating it in every class that handles absolute DNs.

### Section 2: StartTLS and LDAPS

#### What You Will Learn

[`TlsConnectionTest`](src/test/java/com/javanibble/module_08/section_02/TlsConnectionTest.java) encrypts the connection in both standard ways, using a trust store loaded by [`TrustStores`](src/main/java/com/javanibble/connectivity/TrustStores.java) (lines 39-40 of the test). You'll learn:

* StartTLS upgrades a plain connection. `DefaultTlsDirContextAuthenticationStrategy` sends the StartTLS request before it binds (lines 52-61 of `DirectoryConnections`). The test's `CountingSslSocketFactory` shows the plain socket was wrapped in TLS once (lines 50-57 of the test).
* JNDI cannot pool StartTLS connections, so the factory switches JNDI pooling off (line 62 of `DirectoryConnections`, line 58 of the test).
* LDAPS is TLS from the first byte, on its own port and `ldaps://` URL (lines 62-69 of the test).
* JNDI takes the LDAPS socket factory as a class name. `LdapsSocketFactory` is that class, and it hands the work to the trusted factory (line 70 and line 76 of `DirectoryConnections`).
* An untrusted certificate fails the handshake. With the JDK's default trust store, the result is `UncategorizedLdapException` "Failed to negotiate TLS session", caused by a `CertPathBuilderException` (lines 74-81 of the test).

Overall, both StartTLS and LDAPS need a trust store that knows the server's certificate, and only the way the connection starts differs.

### Section 3: LdapTemplate Options

#### What You Will Learn

[`LdapTemplateOptionsTest`](src/test/java/com/javanibble/module_08/section_03/LdapTemplateOptionsTest.java) sets the `LdapTemplate` options you will see in existing code. You'll learn:

* A search below a base that does not exist fails with `NameNotFoundException` by default (lines 46-49).
* `setIgnoreNameNotFoundException(true)` turns that into an empty result (lines 54-57).
* Default count and time limits apply to every search (lines 62-67).
* `setIgnorePartialResultException(true)` matters for Active Directory, which returns referrals that JNDI reports as `PartialResultException`. It is harmless here (line 65).

Overall, these options change how errors and limits behave for every search, so set them once and on purpose.

### Section 4: Connection Pooling

#### What You Will Learn

[`PooledContextSourceTest`](src/test/java/com/javanibble/module_08/section_04/PooledContextSourceTest.java) pools connections with `PooledContextSource` from the `pool2` package, built by [`DirectoryConnections.pooled`](src/main/java/com/javanibble/connectivity/DirectoryConnections.java). You'll learn:

* Without a pool, every operation opens a new connection: 50 lookups make 50 connections (lines 64-67 of the test).
* With a pool, one connection is reused. It goes back to the pool after each operation and waits as an idle read connection (lines 71-76).
* A borrowed connection is active until you close it, and closing returns it to the pool (lines 81-89).
* Validation replaces dead connections. With `testOnBorrow` and `DefaultDirContextValidator`, a dropped connection is noticed and replaced (lines 87 and 93 of `DirectoryConnections`, lines 94-100 of the test).
* Read-only and read-write connections are pooled under separate keys, so the per-key limits matter (line 85 of `DirectoryConnections`).
* A pool cannot authenticate users. `getContext(user, password)` throws `UnsupportedOperationException`, so login checks need the target context source (lines 105-106 of the test); Module 9 covers authentication.

Overall, a pool removes the connect-and-bind cost from every operation, as long as connections are validated and returned.
