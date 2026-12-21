package com.javanibble.module_04.section_03;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.NameAlreadyBoundException;
import org.springframework.ldap.NameNotFoundException;
import org.springframework.ldap.core.LdapClient;

import com.javanibble.accounts.CustomerAccounts;
import com.javanibble.accounts.SshaPasswordHasher;
import com.javanibble.module_04.support.TestDirectory;

/**
 * Module 4.3 lab – renaming and moving entries with a modify DN: {@code ldapClient.modify(dn).name(newDn)}.
 * <ul>
 *   <li>A new RDN renames the entry; JNDI removes the old RDN value, so {@code uid} follows the name.</li>
 *   <li>A new parent moves the entry, with all its attributes, to another branch.</li>
 *   <li>The old DN is gone afterwards: looking it up is a {@link NameNotFoundException}.</li>
 *   <li>Renaming onto a DN that exists is a {@link NameAlreadyBoundException}, and nothing changes.</li>
 * </ul>
 * Group memberships hold DNs, so a rename leaves stale members behind; Module 12 moves an entry and fixes its groups.
 */
class RenameAndMoveTest {

    private static TestDirectory directory;
    private static LdapClient ldapClient;
    private static CustomerAccounts accounts;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        ldapClient = directory.ldapClient();
        accounts = new CustomerAccounts(ldapClient, new SshaPasswordHasher());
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
    void renamesSophiesUsername() {
        var newDn = accounts.changeUsername("sophie", "NL", "sophie.jansen");

        var entry = ldapClient.search().name(newDn).single();
        assertThat(entry.getStringAttributes("uid")).containsExactly("sophie.jansen");  // the old value was removed
        assertThat(entry.getStringAttribute("cn")).isEqualTo("Sophie Jansen");           // everything else moved along
        assertThatThrownBy(() -> ldapClient.search().name(CustomerAccounts.customerDn("sophie", "NL")).single())
            .isInstanceOf(NameNotFoundException.class);
    }

    @Test
    void closingMovesTheAccountToAnotherBranch() {
        var closed = accounts.close("liam", "NL");

        assertThat(closed).hasToString("uid=liam,ou=closed");
        assertThat(ldapClient.search().name(closed).single().getStringAttributes("mail")).hasSize(2);
        assertThat(directory.count("ou=customers,dc=example,dc=bank", "(objectClass=inetOrgPerson)")).isEqualTo(5);
    }

    @Test
    void renamingOntoAnExistingEntryFails() {
        assertThatThrownBy(() -> accounts.changeUsername("sophie", "NL", "emma"))
            .isInstanceOf(NameAlreadyBoundException.class);

        assertThat(ldapClient.search().name(CustomerAccounts.customerDn("sophie", "NL")).single().getStringAttribute("uid"))
            .isEqualTo("sophie");  // still there, still sophie
    }

    @Test
    void groupMembershipsAreNotUpdated() {
        accounts.changeUsername("sophie", "NL", "sophie.jansen");

        var members = ldapClient.search().name("cn=beta-testers,ou=groups").single().getStringAttributes("member");
        assertThat(members).contains("uid=sophie,c=NL,ou=customers,dc=example,dc=bank");  // now points at nothing
    }
}
