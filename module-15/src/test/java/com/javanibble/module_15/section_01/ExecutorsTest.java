package com.javanibble.module_15.section_01;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapTemplate;

import com.javanibble.module_15.support.TestDirectory;
import com.javanibble.operations.DirectoryOperations;
import com.javanibble.operations.WhoAmIRequest;

/**
 * Module 15.1 lab – {@code ContextExecutor} and {@code SearchExecutor}: JNDI calls of your own, managed by Spring.
 * <ul>
 *   <li>{@code executeReadOnly(ContextExecutor)} hands you a {@code DirContext}; whatever you call on it, Spring LDAP
 *       closes the connection afterwards and translates {@code NamingException}.</li>
 *   <li>The "Who am I?" extended operation has no Spring LDAP method, so it is a natural fit.</li>
 *   <li>{@code search(SearchExecutor, NameClassPairCallbackHandler)} runs any form of JNDI {@code search}; the
 *       callback sees each result, here only to count it.</li>
 *   <li>JNDI's filter arguments ({@code {0}}) are escaped by JNDI itself, so they are injection-safe too.</li>
 * </ul>
 * Reach for these only when no {@code LdapClient} or {@code LdapTemplate} method fits: you give up the mapping.
 */
class ExecutorsTest {

    private static TestDirectory directory;
    private static DirectoryOperations operations;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        operations = new DirectoryOperations(new LdapTemplate(directory.contextSource()));
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void theServerSupportsWhoAmI() throws Exception {
        assertThat(directory.server().getRootDSE().getAttributeValues("supportedExtension"))
            .contains(WhoAmIRequest.OID);
    }

    @Test
    void whoAmIReturnsTheServiceAccount() {
        assertThat(operations.whoAmI()).isEqualTo("dn:" + TestDirectory.SERVICE_ACCOUNT);
    }

    @Test
    void aSearchExecutorCounts() {
        assertThat(operations.countCustomersSpeaking("en")).isEqualTo(2);  // liam and finn
        assertThat(operations.countCustomersSpeaking("nl")).isEqualTo(2);  // emma and sophie
    }

    @Test
    void filterArgumentsAreEscaped() {
        assertThat(operations.countCustomersSpeaking("*")).isZero();  // a literal "*", not "any value"
    }
}
