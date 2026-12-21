package com.javanibble.module_11.section_01;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import javax.naming.directory.Attributes;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.SizeLimitExceededException;
import org.springframework.ldap.core.AttributesMapper;
import org.springframework.ldap.core.LdapTemplate;

import com.javanibble.export.CustomerExport;
import com.javanibble.module_11.support.TestDirectory;

/**
 * Module 11.1 lab – the server's size limit: why one search cannot read a large branch.
 * <ul>
 *   <li>The c=NL branch holds 10,003 customers; this server returns at most 1,000 entries per search.</li>
 *   <li>{@code LdapTemplate} ignores {@code SizeLimitExceededException} by default: you get 1,000 entries and no
 *       sign that 9,003 are missing.</li>
 *   <li>{@code setIgnoreSizeLimitExceededException(false)} turns the silent truncation into an exception.</li>
 *   <li>Asking for more with {@code countLimit} does not help: the server's limit wins.</li>
 * </ul>
 * Never rely on one search for a branch that can grow: page it (Module 11.2).
 */
class ServerSizeLimitTest {

    private static final AttributesMapper<String> UID = (Attributes attributes) -> (String) attributes.get("uid").get();

    private static TestDirectory directory;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        directory.addGeneratedCustomers("NL", 10_000);
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void theBranchReallyHoldsTenThousandCustomers() throws Exception {
        int belowBranch = directory.server().countEntriesBelow("c=NL,ou=customers," + TestDirectory.BASE) - 1;

        assertThat(belowBranch).isEqualTo(10_003);  // counted inside the server, past the protocol and its limit
    }

    @Test
    void oneSearchIsSilentlyCutShort() {
        var export = new CustomerExport(directory.contextSource());

        assertThat(export.usernamesIn("NL")).hasSize(TestDirectory.MAX_SIZE_LIMIT);
    }

    @Test
    void theTruncationCanBeMadeVisible() {
        var ldapTemplate = new LdapTemplate(directory.contextSource());
        ldapTemplate.setIgnoreSizeLimitExceededException(false);

        assertThatThrownBy(() -> ldapTemplate.search(query().base("c=NL,ou=customers").where("uid").isPresent(), UID))
            .isInstanceOf(SizeLimitExceededException.class);
    }

    @Test
    void askingForMoreDoesNotHelp() {
        var ldapTemplate = new LdapTemplate(directory.contextSource());

        var usernames = ldapTemplate.search(
            query().base("c=NL,ou=customers").countLimit(20_000).where("uid").isPresent(), UID);

        assertThat(usernames).hasSize(TestDirectory.MAX_SIZE_LIMIT);
    }
}
