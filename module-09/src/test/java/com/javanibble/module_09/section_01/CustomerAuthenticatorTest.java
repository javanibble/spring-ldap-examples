package com.javanibble.module_09.section_01;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapClient;

import com.javanibble.authentication.CustomerAuthenticator;
import com.javanibble.authentication.SignedInCustomer;
import com.javanibble.module_09.support.TestDirectory;

/**
 * Module 9.1 – {@link CustomerAuthenticator}: the three ways to write search-then-bind give the same answers.
 * <ul>
 *   <li>{@code checkPassword} wraps {@code authenticate().execute()} and turns both failures into {@code false}.</li>
 *   <li>{@code signIn} reads the customer's entry while bound as the customer.</li>
 *   <li>{@code checkPasswordByHand} searches, then calls {@code ContextSource.getContext(dn, password)} and closes it.</li>
 * </ul>
 * Prefer {@code authenticate()}: it closes the customer's connection for you, which is easy to forget by hand.
 */
class CustomerAuthenticatorTest {

    private static TestDirectory directory;
    private static CustomerAuthenticator authenticator;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        var contextSource = directory.contextSource();
        authenticator = new CustomerAuthenticator(LdapClient.create(contextSource), contextSource);
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void checkPasswordIsTrueOnlyForTheRightPassword() {
        assertThat(authenticator.checkPassword("sophie", "Sophie-2026")).isTrue();
        assertThat(authenticator.checkPassword("sophie", "Emma-2026")).isFalse();
        assertThat(authenticator.checkPassword("nobody", "Sophie-2026")).isFalse();  // same answer as a wrong password
    }

    @Test
    void signInReturnsTheCustomer() {
        assertThat(authenticator.signIn("finn", "Finn-2026"))
            .contains(new SignedInCustomer("finn", "Finn Schneider", "en"));
        assertThat(authenticator.signIn("finn", "wrong")).isEmpty();
    }

    @Test
    void theHandWrittenVersionAgrees() {
        assertThat(authenticator.checkPasswordByHand("mia", "Mia-2026")).isTrue();
        assertThat(authenticator.checkPasswordByHand("mia", "Lucas-2026")).isFalse();
        assertThat(authenticator.checkPasswordByHand("nobody", "Mia-2026")).isFalse();
    }
}
