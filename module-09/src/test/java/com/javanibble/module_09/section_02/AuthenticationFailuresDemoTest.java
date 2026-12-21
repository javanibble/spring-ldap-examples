package com.javanibble.module_09.section_02;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.AuthenticationException;
import org.springframework.ldap.core.LdapClient;

import com.javanibble.module_09.support.TestDirectory;

/**
 * Module 9.2 – every test here FAILS on purpose. Read each failure message.
 * <pre>mvn test -pl module-09 -Dtest=AuthenticationFailuresDemoTest -DexcludedGroups=none</pre>
 */
@Tag("expected-failure-tests")
class AuthenticationFailuresDemoTest {

    private static TestDirectory directory;
    private static LdapClient ldapClient;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        ldapClient = directory.ldapClient();
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void anUnknownUserIsAnAuthenticationException() {
        // Expecting actual throwable to be an instance of: org.springframework.ldap.AuthenticationException
        // but was: org.springframework.dao.EmptyResultDataAccessException: Incorrect result size: expected 1, actual 0
        assertThatThrownBy(() -> ldapClient.authenticate()
            .query(query().base("ou=customers").where("uid").is("nobody"))
            .password("whatever")
            .execute())
            .isInstanceOf(AuthenticationException.class);
    }

    @Test
    void anEmptyPasswordLetsEmmaIn() {
        // Expecting code not to raise a throwable but caught
        // org.springframework.ldap.AuthenticationException: password must be provided when userDn is set
        assertThatNoException().isThrownBy(() -> ldapClient.authenticate()
            .query(query().base("ou=customers").where("uid").is("emma"))
            .password("")
            .execute());
    }

    @Test
    void aClosedAccountCanStillLogIn() {
        // Expecting code not to raise a throwable but caught
        // org.springframework.ldap.AuthenticationException: [LDAP: error code 49 - Unable to bind as user
        // 'uid=olivia,ou=closed,dc=example,dc=bank' because the provided password was incorrect.]
        assertThatNoException().isThrownBy(() -> ldapClient.authenticate()
            .query(query().base("ou=closed").where("uid").is("olivia"))
            .password("Olivia-2026")
            .execute());
    }
}
