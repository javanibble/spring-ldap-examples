package com.javanibble.module_01.section_03;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import javax.naming.directory.Attributes;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapClient;

import com.javanibble.directory.CustomerCounter;
import com.javanibble.module_01.support.TestDirectory;

/**
 * Module 1.3 – every test here FAILS on purpose. Read each failure message.
 * <pre>mvn test -pl module-01 -Dtest=LdapFailuresDemoTest -DexcludedGroups=none</pre>
 * Each message names the LDAP result code and, where there is one, the DN the server could not find. Learn to read
 * them: they are the same messages you will meet in production logs.
 */
@Tag("expected-failure-tests")
class LdapFailuresDemoTest {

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
    void lookingUpAnEntryThatDoesNotExist() {
        // org.springframework.ldap.NameNotFoundException: [LDAP: error code 32 - Unable to perform the search because
        // base entry 'uid=noah,c=NL,ou=customers,dc=example,dc=bank' does not exist in the server.]
        ldapClient.search().name("uid=noah,c=NL,ou=customers").single();
    }

    @Test
    void searchingFromABaseThatDoesNotExist() {
        // org.springframework.ldap.NameNotFoundException: [LDAP: error code 32 - ... base entry 'ou=customer,...'
        // does not exist ...] – one missing letter in the base is a failure, not an empty result
        ldapClient.search()
            .query(query().base("ou=customer").where("uid").is("emma"))
            .map((Attributes attributes) -> attributes.get("cn").get()).list();
    }

    @Test
    void expectingOneResultWhenThereAreSix() {
        // org.springframework.dao.IncorrectResultSizeDataAccessException: Incorrect result size: expected 1
        ldapClient.search()
            .query(query().base("ou=customers").where("objectClass").is("inetOrgPerson"))
            .map((Attributes attributes) -> attributes.get("cn").get()).single();
    }

    @Test
    void countingTheClosedAccountAsACustomer() {
        // org.opentest4j.AssertionFailedError: expected: 7 but was: 6 – Olivia lives under ou=closed, not ou=customers
        assertThat(new CustomerCounter(ldapClient).countCustomers()).isEqualTo(7);
    }
}
