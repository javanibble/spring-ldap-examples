package com.javanibble.module_14.section_01;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.ldap.DefaultSpringSecurityContextSource;
import org.springframework.security.ldap.authentication.PasswordComparisonAuthenticator;
import org.springframework.security.ldap.search.FilterBasedLdapUserSearch;

import com.javanibble.module_14.support.SecurityContextSources;
import com.javanibble.module_14.support.TestDirectory;

/**
 * Module 14.1 – {@link PasswordComparisonAuthenticator}: checking the password without binding as the customer.
 * <ul>
 *   <li>By default it encodes the typed password with its {@code PasswordEncoder} (no-op) and sends an LDAP compare:
 *       "does {@code userPassword} equal this value?".</li>
 *   <li>That cannot match a salted hash: every {@code {SSHA256}} value has its own random salt, so even the right
 *       password fails.</li>
 *   <li>{@code setUsePasswordAttrCompare(true)} reads {@code userPassword} instead and lets the encoder's
 *       {@code matches} check it in the application, which needs read access to every password hash.</li>
 * </ul>
 * Use bind authentication unless the directory team asks otherwise: it works with any password storage and keeps
 * the hashes inside the directory.
 */
class PasswordComparisonAuthenticatorTest {

    private static TestDirectory directory;
    private static DefaultSpringSecurityContextSource contextSource;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        contextSource = SecurityContextSources.serviceAccount(directory);
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    private static PasswordComparisonAuthenticator comparisonAuthenticator() {
        var authenticator = new PasswordComparisonAuthenticator(contextSource);
        authenticator.setUserSearch(new FilterBasedLdapUserSearch("ou=customers", "(uid={0})", contextSource));
        return authenticator;
    }

    private static UsernamePasswordAuthenticationToken login(String username, String password) {
        return UsernamePasswordAuthenticationToken.unauthenticated(username, password);
    }

    @Test
    void anLdapCompareCannotMatchASaltedHash() {
        assertThatThrownBy(() -> comparisonAuthenticator().authenticate(login("mia", "Mia-2026")))  // the RIGHT one
            .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void readingTheHashAndMatchingLocallyWorks() {
        var authenticator = comparisonAuthenticator();
        authenticator.setUsePasswordAttrCompare(true);
        authenticator.setPasswordEncoder(new Ssha256PasswordEncoder());

        assertThat(authenticator.authenticate(login("mia", "Mia-2026")).getDn())
            .hasToString("uid=mia,c=DE,ou=customers");
        assertThatThrownBy(() -> authenticator.authenticate(login("mia", "wrong")))
            .isInstanceOf(BadCredentialsException.class);
    }
}
