package com.javanibble.module_08.section_04;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.pool2.factory.PooledContextSource;
import org.springframework.ldap.support.LdapUtils;

import com.javanibble.connectivity.DirectoryConnections;
import com.javanibble.module_08.support.TestDirectory;

/**
 * Module 8.4 lab – {@link PooledContextSource}: reusing connections instead of opening one per operation.
 * <ul>
 *   <li>Without a pool, each operation opens, binds and closes a connection: 50 lookups are 50 connections.</li>
 *   <li>With a pool, connections are borrowed and returned: 50 sequential lookups need one.</li>
 *   <li>{@code getNumActive()} and {@code getNumIdle()} show the pool at work.</li>
 *   <li>{@code testOnBorrow} with {@code DefaultDirContextValidator} replaces connections the server has dropped.</li>
 *   <li>A pool must not be used to authenticate users: {@code getContext(dn, password)} is not supported.</li>
 * </ul>
 * In Spring LDAP 4 the pool is {@code org.springframework.ldap.pool2.factory.PooledContextSource}, built on Apache
 * Commons Pool 2; the older {@code PoolingContextSource} belonged to Commons Pool 1 and is gone.
 */
class PooledContextSourceTest {

    private static TestDirectory directory;

    private PooledContextSource pool;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @BeforeEach
    void createPool() {
        directory.clearAccessLog();
        pool = DirectoryConnections.pooled(directory.contextSource(), 4);
    }

    @AfterEach
    void destroyPool() throws Exception {
        pool.destroy();
    }

    private static void lookUpEmma(LdapClient ldapClient, int times) {
        for (int i = 0; i < times; i++) {
            ldapClient.search().name("uid=emma,c=NL,ou=customers").single();
        }
    }

    @Test
    void withoutAPoolEveryOperationConnects() {
        lookUpEmma(LdapClient.create(directory.contextSource()), 50);

        assertThat(directory.connectionsOpened()).isEqualTo(50);
    }

    @Test
    void withAPoolOneConnectionIsReused() {
        lookUpEmma(LdapClient.create(pool), 50);

        assertThat(directory.connectionsOpened()).isEqualTo(1);
        assertThat(pool.getNumActive()).isZero();       // every connection was returned
        assertThat(pool.getNumIdleRead()).isEqualTo(1); // and waits for the next read
    }

    @Test
    void borrowedConnectionsAreActiveUntilClosed() {
        var first = pool.getReadOnlyContext();
        var second = pool.getReadOnlyContext();

        assertThat(pool.getNumActive()).isEqualTo(2);

        LdapUtils.closeContext(first);   // close() returns it to the pool
        LdapUtils.closeContext(second);
        assertThat(pool.getNumActive()).isZero();
        assertThat(pool.getNumIdle()).isEqualTo(2);
    }

    @Test
    void validationReplacesDroppedConnections() {
        var ldapClient = LdapClient.create(pool);
        lookUpEmma(ldapClient, 1);

        directory.dropAllConnections();  // the idle pooled connection is now dead
        lookUpEmma(ldapClient, 1);       // testOnBorrow notices and opens a new one

        assertThat(directory.connectionsOpened()).isEqualTo(2);
    }

    @Test
    void aPoolCannotAuthenticateUsers() {
        assertThatThrownBy(() -> pool.getContext("uid=emma,c=NL,ou=customers,dc=example,dc=bank", "Emma-2026"))
            .isInstanceOf(UnsupportedOperationException.class);
    }
}
