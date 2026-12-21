package com.javanibble.module_04.section_04;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import javax.naming.directory.BasicAttribute;
import javax.naming.directory.BasicAttributes;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.ContextNotEmptyException;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.support.LdapUtils;

import com.javanibble.accounts.CustomerAccounts;
import com.javanibble.accounts.SshaPasswordHasher;
import com.javanibble.module_04.support.TestDirectory;

/**
 * Module 4.4 lab – deleting with {@code unbind}, and replacing a whole entry with a rebind.
 * <ul>
 *   <li>{@code unbind(dn)} deletes one leaf entry. Deleting an entry that does not exist is not an error.</li>
 *   <li>An entry with children cannot be deleted: {@link ContextNotEmptyException} (LDAP result 66).</li>
 *   <li>{@code unbind(dn).recursive(true)} deletes the children first, then the entry.</li>
 *   <li>{@code bind(dn).replaceExisting(true)} is a rebind: delete then add. Attributes you leave out are lost,
 *       which is why changing one attribute is a {@code modify}, never a rebind.</li>
 * </ul>
 * Recursive delete is many operations, not one: a failure half way leaves the branch half deleted.
 */
class DeleteAndRebindTest {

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
    void deletesALeafEntry() {
        accounts.delete(CustomerAccounts.closedDn("olivia"));

        assertThat(directory.count("ou=closed,dc=example,dc=bank", "(uid=olivia)")).isZero();
    }

    @Test
    void deletingAMissingEntrySucceedsSilently() {
        // JNDI's Context.unbind is idempotent by contract: "succeeds even if the terminal atomic name is not bound"
        assertThatNoException().isThrownBy(() -> accounts.delete(CustomerAccounts.closedDn("noah")));
    }

    @Test
    void aBranchWithChildrenCannotBeDeletedInOneGo() {
        var germany = LdapUtils.newLdapName("c=DE,ou=customers");

        assertThatThrownBy(() -> accounts.delete(germany))
            .isInstanceOf(ContextNotEmptyException.class);
        assertThat(directory.count("c=DE,ou=customers,dc=example,dc=bank", "(objectClass=inetOrgPerson)")).isEqualTo(3);
    }

    @Test
    void recursiveDeleteRemovesTheWholeBranch() {
        accounts.deleteBranch(LdapUtils.newLdapName("c=DE,ou=customers"));

        assertThat(directory.count("ou=customers,dc=example,dc=bank", "(objectClass=inetOrgPerson)")).isEqualTo(3);
        assertThat(directory.count("ou=customers,dc=example,dc=bank", "(c=DE)")).isZero();
    }

    @Test
    void aRebindReplacesEveryAttribute() {
        var lucas = CustomerAccounts.customerDn("lucas", "DE");
        var attributes = new BasicAttributes(true);
        var objectClass = new BasicAttribute("objectClass", "inetOrgPerson");
        attributes.put(objectClass);
        attributes.put("uid", "lucas");
        attributes.put("cn", "Lucas Schmidt");
        attributes.put("sn", "Schmidt");
        attributes.put("mail", "lucas.schmidt@example.de");  // telephoneNumber and userPassword left out

        ldapClient.bind(lucas).attributes(attributes).replaceExisting(true).execute();

        var entry = ldapClient.search().name(lucas).single();
        assertThat(entry.getStringAttribute("mail")).isEqualTo("lucas.schmidt@example.de");
        assertThat(entry.attributeExists("telephoneNumber")).isFalse();  // gone
        assertThat(entry.attributeExists("userPassword")).isFalse();     // gone: Lucas can no longer log in
    }
}
