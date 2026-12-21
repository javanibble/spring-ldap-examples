package com.javanibble.module_09.section_01;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.AuthenticationException;
import org.springframework.ldap.core.AuthenticationErrorCallback;
import org.springframework.ldap.core.LdapTemplate;

import com.javanibble.module_09.support.TestDirectory;

/**
 * Module 9.1 – the obsolete {@code LdapTemplate.authenticate(base, filter, password)} overloads, and their replacement.
 * <ul>
 *   <li>The old overloads return {@code boolean}: a wrong password is {@code false} and the reason is only logged,
 *       unless you pass an {@code AuthenticationErrorCallback}.</li>
 *   <li>They take the filter as a {@code String}, an open door for the LDAP injection of Module 3.3.</li>
 *   <li>All of them are {@code @Deprecated}; {@code authenticate(LdapQuery, password)} throws instead.</li>
 * </ul>
 * When you meet the boolean form in old code, replace it with the {@code LdapQuery} form during the next change.
 */
class LegacyAuthenticateTest {

    private static TestDirectory directory;
    private static LdapTemplate ldapTemplate;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        ldapTemplate = new LdapTemplate(directory.contextSource());
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    @SuppressWarnings("deprecation")
    void theOldFormAnswersWithABoolean() {
        assertThat(ldapTemplate.authenticate("ou=customers", "(uid=emma)", "Emma-2026")).isTrue();
        assertThat(ldapTemplate.authenticate("ou=customers", "(uid=emma)", "wrong")).isFalse();  // why? not said
    }

    @Test
    @SuppressWarnings("deprecation")
    void anErrorCallbackIsTheOnlyWayToSeeWhy() {
        List<Exception> errors = new ArrayList<>();

        boolean authenticated = ldapTemplate.authenticate("ou=customers", "(uid=emma)", "wrong",
            (AuthenticationErrorCallback) errors::add);  // the cast picks the overload

        assertThat(authenticated).isFalse();
        assertThat(errors).singleElement().isInstanceOf(AuthenticationException.class);
    }

    @Test
    void theCurrentFormThrows() {
        ldapTemplate.authenticate(query().base("ou=customers").where("uid").is("emma"), "Emma-2026");

        assertThatThrownBy(() -> ldapTemplate.authenticate(query().base("ou=customers").where("uid").is("emma"), "x"))
            .isInstanceOf(AuthenticationException.class);
    }
}
