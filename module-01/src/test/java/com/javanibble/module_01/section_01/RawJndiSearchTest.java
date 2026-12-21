package com.javanibble.module_01.section_01;

import static org.assertj.core.api.Assertions.assertThat;

import javax.naming.NamingException;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.javanibble.directory.JndiCustomerSearch;
import com.javanibble.module_01.support.TestDirectory;

/**
 * Module 1.1 – searching the directory with raw JNDI, the API Spring LDAP is built on.
 * <ul>
 *   <li>JNDI needs the full DN of the search base: it knows nothing about a "base" for the application.</li>
 *   <li>Every JNDI method declares the checked {@link NamingException}, so even a test must declare it.</li>
 *   <li>The results are the same as the {@code LdapClient} version in {@code FirstLdapClientSearchTest}.</li>
 * </ul>
 * Read {@code JndiCustomerSearch} before {@code CustomerCounter}: the difference in size is the point.
 */
class RawJndiSearchTest {

    private static TestDirectory directory;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void findsEveryCustomer() throws NamingException {
        var search = new JndiCustomerSearch(directory.url(), TestDirectory.SERVICE_ACCOUNT, TestDirectory.SERVICE_PASSWORD);

        var names = search.customerNames("ou=customers,dc=example,dc=bank");  // a full DN: JNDI has no base

        assertThat(names).containsExactlyInAnyOrder(
            "Emma de Vries", "Sophie Jansen", "Liam Bakker", "Lucas Schmidt", "Mia Weber", "Finn Schneider");
    }

    @Test
    void closedAccountsLiveInADifferentBranch() throws NamingException {
        var search = new JndiCustomerSearch(directory.url(), TestDirectory.SERVICE_ACCOUNT, TestDirectory.SERVICE_PASSWORD);

        var names = search.customerNames("ou=closed,dc=example,dc=bank");

        assertThat(names).containsExactly("Olivia Visser");
    }

    @Test
    void aWrongPasswordIsACheckedException() {
        var search = new JndiCustomerSearch(directory.url(), TestDirectory.SERVICE_ACCOUNT, "wrong");

        try {
            search.customerNames("ou=customers,dc=example,dc=bank");
        } catch (NamingException e) {
            // javax.naming.AuthenticationException: [LDAP: error code 49 - ...]
            assertThat(e).isInstanceOf(javax.naming.AuthenticationException.class);
            assertThat(e.getMessage()).contains("error code 49");
            return;
        }
        throw new AssertionError("expected an AuthenticationException");  // the old way; Module 1.3 uses assertThatThrownBy
    }
}
