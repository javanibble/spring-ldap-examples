package com.javanibble.module_14.section_02;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.DirContextOperations;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.ldap.DefaultSpringSecurityContextSource;
import org.springframework.security.ldap.authentication.BindAuthenticator;
import org.springframework.security.ldap.authentication.LdapAuthenticationProvider;
import org.springframework.security.ldap.userdetails.DefaultLdapAuthoritiesPopulator;
import org.springframework.security.ldap.userdetails.InetOrgPerson;
import org.springframework.security.ldap.userdetails.InetOrgPersonContextMapper;
import org.springframework.security.ldap.userdetails.LdapUserDetails;

import com.javanibble.module_14.support.SecurityContextSources;
import com.javanibble.module_14.support.TestDirectory;

/**
 * Module 14.2 lab – roles from directory groups, and the principal built from the customer's entry.
 * <ul>
 *   <li>{@link DefaultLdapAuthoritiesPopulator} searches the group base for {@code (member={0})}, with the customer's
 *       full DN as {0}, and makes a role of each group's {@code cn}: prefix {@code ROLE_}, upper case.</li>
 *   <li>Prefix and case are configurable; a customer in no group gets no roles.</li>
 *   <li>{@link LdapAuthenticationProvider} joins authenticator, populator and a {@code UserDetailsContextMapper}; in
 *       Spring Security 7 it also adds the {@code FACTOR_PASSWORD} authority, for multi-factor rules.</li>
 *   <li>The default {@code LdapUserDetailsMapper} keeps the DN; {@link InetOrgPersonContextMapper} also keeps
 *       {@code cn}, {@code mail} and the other inetOrgPerson attributes.</li>
 * </ul>
 * The mappers copy {@code userPassword} into the principal when the service account can read it: let
 * {@code ProviderManager} erase it, and give the service account no read access to passwords in production.
 */
class AuthoritiesAndUserDetailsTest {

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

    private static DirContextOperations entryOf(String username, String password) {
        var authenticator = new BindAuthenticator(contextSource);
        authenticator.setUserDnPatterns(new String[] { "uid={0},c=NL,ou=customers", "uid={0},c=DE,ou=customers" });
        return authenticator.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(username, password));
    }

    @Test
    void groupsBecomeRoles() {
        var populator = new DefaultLdapAuthoritiesPopulator(contextSource, "ou=groups");

        var authorities = populator.getGrantedAuthorities(entryOf("lucas", "Lucas-2026"), "lucas");

        assertThat(authorities).extracting(GrantedAuthority::getAuthority)
            .containsExactlyInAnyOrder("ROLE_PREMIUM", "ROLE_BETA-TESTERS");
    }

    @Test
    void prefixAndCaseCanChange() {
        var populator = new DefaultLdapAuthoritiesPopulator(contextSource, "ou=groups");
        populator.setRolePrefix("SEGMENT_");
        populator.setConvertToUpperCase(false);

        assertThat(populator.getGrantedAuthorities(entryOf("emma", "Emma-2026"), "emma"))
            .extracting(GrantedAuthority::getAuthority).containsExactly("SEGMENT_premium");
        assertThat(populator.getGrantedAuthorities(entryOf("finn", "Finn-2026"), "finn")).isEmpty();
    }

    @Test
    void theDefaultPrincipalKeepsTheDn() {
        var provider = new LdapAuthenticationProvider(bindAuthenticator(),
            new DefaultLdapAuthoritiesPopulator(contextSource, "ou=groups"));

        var authentication = provider.authenticate(UsernamePasswordAuthenticationToken.unauthenticated("sophie",
            "Sophie-2026"));

        var principal = (LdapUserDetails) authentication.getPrincipal();
        assertThat(principal.getDn()).isEqualTo("uid=sophie,c=NL,ou=customers,dc=example,dc=bank");
        assertThat(principal.getPassword()).startsWith("{SSHA256}");  // the hash, read with the service account
        assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
            .containsExactlyInAnyOrder("ROLE_BETA-TESTERS", "FACTOR_PASSWORD");  // Spring Security 7: how she signed in
    }

    @Test
    void providerManagerErasesTheHash() {
        var manager = new ProviderManager(new LdapAuthenticationProvider(bindAuthenticator()));

        var authentication = manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated("sophie",
            "Sophie-2026"));

        assertThat(((LdapUserDetails) authentication.getPrincipal()).getPassword()).isNull();
        assertThat(authentication.getCredentials()).isNull();  // the typed password is erased too
    }

    @Test
    void inetOrgPersonKeepsTheProfile() {
        var provider = new LdapAuthenticationProvider(bindAuthenticator());
        provider.setUserDetailsContextMapper(new InetOrgPersonContextMapper());

        var authentication = provider.authenticate(UsernamePasswordAuthenticationToken.unauthenticated("liam",
            "Liam-2026"));

        var person = (InetOrgPerson) authentication.getPrincipal();
        assertThat(person.getCn()).containsExactly("Liam Bakker");
        assertThat(person.getMail()).isEqualTo("liam@example.nl");  // the first of his two addresses
        assertThat(person.getUid()).isEqualTo("liam");
    }

    private static BindAuthenticator bindAuthenticator() {
        var authenticator = new BindAuthenticator(contextSource);
        authenticator.setUserDnPatterns(new String[] { "uid={0},c=NL,ou=customers", "uid={0},c=DE,ou=customers" });
        return authenticator;
    }
}
