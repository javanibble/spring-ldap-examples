package com.javanibble.module_05.section_03;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.DirContextAdapter;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.support.LdapUtils;

import com.javanibble.module_05.support.TestDirectory;
import com.javanibble.profile.ProfileService;

/**
 * Module 5.3 lab – creating entries from a new {@link DirContextAdapter} instead of hand-built {@code Attributes}.
 * <ul>
 *   <li>{@code new DirContextAdapter(dn)} is not in update mode: every value set is simply part of the entry.</li>
 *   <li>{@code bind(dn).object(adapter)} writes the adapter's attributes; no {@code Attributes} object needed.</li>
 *   <li>A new adapter has no modification items: there is nothing to compare against.</li>
 * </ul>
 * The same getters and setters for reading, updating and creating: one API for the whole entry lifecycle.
 */
class CreateWithAdapterTest {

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

    @BeforeEach
    void resetDirectory() {
        directory.reset();
    }

    @Test
    void aNewAdapterIsNotInUpdateMode() {
        var adapter = new DirContextAdapter(LdapUtils.newLdapName("uid=noah,c=NL,ou=customers"));
        adapter.setAttributeValue("cn", "Noah Visser");

        assertThat(adapter.isUpdateMode()).isFalse();
        assertThat(adapter.getModificationItems()).isEmpty();
        assertThat(adapter.getAttributes().size()).isEqualTo(1);
    }

    @Test
    void createsNoahFromAnAdapter() {
        var dn = new ProfileService(ldapClient)
            .create(LdapUtils.newLdapName("uid=noah,c=NL,ou=customers"), "noah", "Noah", "Visser", "noah@example.nl");

        var noah = ldapClient.search().name(dn).single();
        assertThat(noah.getStringAttribute("cn")).isEqualTo("Noah Visser");
        assertThat(noah.getStringAttributes("objectClass")).contains("inetOrgPerson");
    }
}
