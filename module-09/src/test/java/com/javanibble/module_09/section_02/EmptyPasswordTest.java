package com.javanibble.module_09.section_02;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.Hashtable;

import javax.naming.Context;
import javax.naming.OperationNotSupportedException;
import javax.naming.directory.InitialDirContext;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ldap.AuthenticationException;
import org.springframework.ldap.core.LdapClient;

import com.javanibble.authentication.CustomerAuthenticator;
import com.javanibble.module_09.support.TestDirectory;

/**
 * Module 9.2 lab – the empty-password trap: a bind with a DN and no password is an <em>unauthenticated</em> bind.
 * <ul>
 *   <li>RFC 4513 (section 5.1.2) defines a simple bind with a name and an empty password as unauthenticated: servers
 *       that allow it answer "success" without checking anything, so a naive login lets anyone in.</li>
 *   <li>Spring LDAP 4.2's authentication strategies refuse it on the client, before any request is sent.</li>
 *   <li>Raw JNDI sends it; this server refuses it with result code 53 (unwillingToPerform). Not every server does.</li>
 *   <li>{@code CustomerAuthenticator} also rejects blank passwords itself: defence in depth.</li>
 * </ul>
 * Never rely on the server alone: check for a blank password in your own code before you authenticate.
 */
class EmptyPasswordTest {

    private static final String EMMA = "uid=emma,c=NL,ou=customers,dc=example,dc=bank";

    private static TestDirectory directory;
    private static LdapClient ldapClient;
    private static CustomerAuthenticator authenticator;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        var contextSource = directory.contextSource();
        ldapClient = LdapClient.create(contextSource);
        authenticator = new CustomerAuthenticator(ldapClient, contextSource);
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void springLdapRefusesAnEmptyPassword() {
        assertThatThrownBy(() -> ldapClient.authenticate()
            .query(query().base("ou=customers").where("uid").is("emma"))
            .password("")
            .execute())
            .isInstanceOf(AuthenticationException.class)
            .hasMessage("password must be provided when userDn is set");  // from SimpleDirContextAuthenticationStrategy
    }

    @Test
    void rawJndiSendsItAndThisServerSaysNo() {
        var environment = new Hashtable<String, Object>();
        environment.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.ldap.LdapCtxFactory");
        environment.put(Context.PROVIDER_URL, directory.url());
        environment.put(Context.SECURITY_AUTHENTICATION, "simple");
        environment.put(Context.SECURITY_PRINCIPAL, EMMA);
        environment.put(Context.SECURITY_CREDENTIALS, "");

        assertThatThrownBy(() -> new InitialDirContext(environment))
            .isInstanceOf(OperationNotSupportedException.class)
            .hasMessageContaining("error code 53")
            .hasMessageContaining("non-empty DN and an empty password is not allowed");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = { "", " ", "\t" })
    void blankPasswordsNeverReachTheDirectory(String password) {
        assertThat(authenticator.checkPassword("emma", password)).isFalse();
        assertThat(authenticator.checkPasswordByHand("emma", password)).isFalse();
        assertThat(authenticator.signIn("emma", password)).isEmpty();
    }
}
