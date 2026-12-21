package com.javanibble.module_02.section_04;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import javax.naming.directory.Attributes;
import javax.naming.directory.SearchControls;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.SizeLimitExceededException;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.query.SearchScope;

import com.javanibble.module_02.support.TestDirectory;

/**
 * Module 2.4 lab – search scope, count limits and time limits.
 * <ul>
 *   <li>The default scope is SUBTREE; ONELEVEL stops at the children of the base.</li>
 *   <li>{@code countLimit(n)} asks the server for at most n entries. By default {@code LdapClient} ignores the
 *       resulting size-limit error and returns the first n.</li>
 *   <li>{@code ignoreSizeLimitExceededException(false)} on the builder turns that into a
 *       {@link SizeLimitExceededException}, so a truncated result cannot pass for a complete one.</li>
 *   <li>{@code timeLimit(ms)} bounds how long the server may search; it is not a client-side timeout.</li>
 * </ul>
 * A count limit is a safety net, not paging: Module 11 reads large result sets page by page.
 */
class ScopeAndLimitsTest {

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
    void subtreeIsTheDefaultScope() {
        var everyCustomer = ldapClient.search()
            .query(query().base("ou=customers").where("objectClass").is("inetOrgPerson"))
            .map((Attributes attributes) -> attributes.get("uid").get()).list();

        assertThat(everyCustomer).hasSize(6);  // found two levels down, under c=NL and c=DE
    }

    @Test
    void oneLevelDoesNotSeeTheCustomers() {
        var directChildren = ldapClient.search()
            .query(query().base("ou=customers").searchScope(SearchScope.ONELEVEL).where("objectClass").is("inetOrgPerson"))
            .map((Attributes attributes) -> attributes.get("uid").get()).list();

        assertThat(directChildren).isEmpty();
    }

    @Test
    void aCountLimitSilentlyTruncatesByDefault() {
        var firstTwo = ldapClient.search()
            .query(query().base("ou=customers").countLimit(2).where("objectClass").is("inetOrgPerson"))
            .map((Attributes attributes) -> attributes.get("uid").get()).list();

        assertThat(firstTwo).hasSize(2);  // no error, no hint that four more exist
    }

    @Test
    void aStrictClientReportsTheTruncation() {
        LdapClient strict = ldapClient.mutate().ignoreSizeLimitExceededException(false).build();

        assertThatThrownBy(() -> strict.search()
                .query(query().base("ou=customers").countLimit(2).where("objectClass").is("inetOrgPerson"))
                .map((Attributes attributes) -> attributes.get("uid").get()).list())
            .isInstanceOf(SizeLimitExceededException.class);
    }

    @Test
    void defaultSearchControlsApplyToEveryQuery() {
        LdapClient limited = ldapClient.mutate()
            .defaultSearchControls(() -> {
                var controls = new SearchControls();
                controls.setSearchScope(SearchControls.SUBTREE_SCOPE);
                controls.setCountLimit(3);
                controls.setTimeLimit(2_000);  // milliseconds the server may spend
                return controls;
            })
            .build();

        var names = limited.search()
            .query(query().base("ou=customers").where("objectClass").is("inetOrgPerson"))
            .map((Attributes attributes) -> attributes.get("uid").get()).list();

        assertThat(names).hasSize(3);
    }

    @Test
    void aQueryTimeLimitIsSentToTheServer() {
        var everyone = ldapClient.search()
            .query(query().base("ou=customers").timeLimit(5_000).where("objectClass").is("inetOrgPerson"))
            .map((Attributes attributes) -> attributes.get("uid").get()).list();

        assertThat(everyone).hasSize(6);  // a small directory answers well within five seconds
    }
}
