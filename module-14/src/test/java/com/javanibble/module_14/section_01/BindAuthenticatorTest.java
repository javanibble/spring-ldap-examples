package com.javanibble.module_14.section_01;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.ldap.DefaultSpringSecurityContextSource;
import org.springframework.security.ldap.authentication.BindAuthenticator;
import org.springframework.security.ldap.authentication.LdapAuthenticationProvider;
import org.springframework.security.ldap.search.FilterBasedLdapUserSearch;

import com.javanibble.module_14.support.SecurityContextSources;
import com.javanibble.module_14.support.TestDirectory;

/**
 * Module 14.1 lab – {@link BindAuthenticator}: Spring Security's search-then-bind.
 * <ul>
 *   <li>{@link FilterBasedLdapUserSearch} finds the customer's DN with the service account: base {@code ou=customers},
 *       filter {@code (uid={0})}, subtree scope by default.</li>
 *   <li>{@code BindAuthenticator} then binds as that DN with the password typed; the result is the customer's entry.</li>
 *   <li>{@code userDnPatterns} skip the search when the DN can be built from the username; one pattern per
 *       country branch, tried in order.</li>
 *   <li>The authenticator alone reports an unknown user as {@code UsernameNotFoundException}; the
 *       {@code LdapAuthenticationProvider} around it turns that into {@code BadCredentialsException}, so a login page
 *       cannot tell unknown users from wrong passwords.</li>
 * </ul>
 * Prefer the search: patterns break the day the tree changes, and every failed pattern costs a bind.
 */
class BindAuthenticatorTest {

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

    private static UsernamePasswordAuthenticationToken login(String username, String password) {
        return UsernamePasswordAuthenticationToken.unauthenticated(username, password);
    }

    private static BindAuthenticator searchThenBind() {
        var authenticator = new BindAuthenticator(contextSource);
        authenticator.setUserSearch(new FilterBasedLdapUserSearch("ou=customers", "(uid={0})", contextSource));
        return authenticator;
    }

    @Test
    void theRightPasswordReturnsTheEntry() {
        var entry = searchThenBind().authenticate(login("emma", "Emma-2026"));

        assertThat(entry.getDn()).hasToString("uid=emma,c=NL,ou=customers");
        assertThat(entry.getStringAttribute("cn")).isEqualTo("Emma de Vries");
    }

    @Test
    void theAuthenticatorTellsWhyItFailed() {
        assertThatThrownBy(() -> searchThenBind().authenticate(login("emma", "wrong")))
            .isInstanceOf(BadCredentialsException.class)
            .hasMessage("Bad credentials");
        assertThatThrownBy(() -> searchThenBind().authenticate(login("nobody", "Emma-2026")))
            .isInstanceOf(UsernameNotFoundException.class)
            .hasMessage("user not found");
    }

    @Test
    void theProviderHidesUnknownUsers() {
        var provider = new LdapAuthenticationProvider(searchThenBind());

        assertThatThrownBy(() -> provider.authenticate(login("nobody", "Emma-2026")))
            .isInstanceOf(BadCredentialsException.class)
            .hasMessage("Bad credentials");  // hideUserNotFoundExceptions is true by default
    }

    @Test
    void anEmptyPasswordIsRefusedBeforeAnyBind() {
        assertThatThrownBy(() -> searchThenBind().authenticate(login("emma", "")))
            .isInstanceOf(BadCredentialsException.class)
            .hasMessage("Empty Password");
    }

    @Test
    void dnPatternsSkipTheSearch() {
        var authenticator = new BindAuthenticator(contextSource);
        authenticator.setUserDnPatterns(new String[] { "uid={0},c=NL,ou=customers", "uid={0},c=DE,ou=customers" });

        assertThat(authenticator.authenticate(login("lucas", "Lucas-2026")).getDn())
            .hasToString("uid=lucas,c=DE,ou=customers");  // the NL pattern was tried first, and failed
    }
}
