package com.javanibble.module_04.section_01;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import javax.naming.directory.BasicAttributes;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.NameAlreadyBoundException;
import org.springframework.ldap.NameNotFoundException;
import org.springframework.ldap.SchemaViolationException;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.support.LdapUtils;

import com.javanibble.accounts.CustomerAccounts;
import com.javanibble.accounts.SshaPasswordHasher;
import com.javanibble.module_04.support.SampleRegistrations;
import com.javanibble.module_04.support.TestDirectory;

/**
 * Module 4.1 lab – creating an entry with {@code ldapClient.bind(dn).attributes(attributes).execute()}.
 * <ul>
 *   <li>An entry is a DN plus attributes, and the attributes must include every object class and their required
 *       attributes ({@code cn} and {@code sn} for {@code person}).</li>
 *   <li>The RDN value must also be an attribute value: {@code uid=noah} needs {@code uid: noah}.</li>
 *   <li>A taken DN is a {@link NameAlreadyBoundException}; a missing parent is a {@link NameNotFoundException}.</li>
 *   <li>The server checks the schema: a missing required attribute is a {@link SchemaViolationException}.</li>
 * </ul>
 * Each test starts from the seed data: {@code directory.reset()} in {@code @BeforeEach} undoes the last test's writes.
 */
class RegisterCustomerTest {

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
    void registersNoah() {
        var dn = accounts.register(SampleRegistrations.noah());

        var entry = ldapClient.search().name(dn).single();
        assertThat(dn).hasToString("uid=noah,c=NL,ou=customers");
        assertThat(entry.getStringAttribute("cn")).isEqualTo("Noah Visser");
        assertThat(entry.getStringAttributes("objectClass")).contains("inetOrgPerson");
        assertThat(directory.count("ou=customers,dc=example,dc=bank", "(objectClass=inetOrgPerson)")).isEqualTo(7);
    }

    @Test
    void thePasswordIsStoredHashed() {
        var dn = accounts.register(SampleRegistrations.noah());

        var stored = new String((byte[]) ldapClient.search().name(dn).single().getObjectAttribute("userPassword"));
        assertThat(stored).startsWith("{SSHA256}").doesNotContain("Noah-2026!");
    }

    @Test
    void aTakenUsernameIsNameAlreadyBound() {
        assertThatThrownBy(() -> accounts.register(SampleRegistrations.secondEmma()))
            .isInstanceOf(NameAlreadyBoundException.class)
            .hasMessageContaining("error code 68");  // 68: entryAlreadyExists

        assertThat(ldapClient.search().name("uid=emma,c=NL,ou=customers").single().getStringAttribute("sn"))
            .isEqualTo("de Vries");  // the existing Emma is untouched
    }

    @Test
    void theParentMustExist() {
        var attributes = new BasicAttributes(true);
        attributes.put("objectClass", "inetOrgPerson");
        attributes.put("uid", "noah");
        attributes.put("cn", "Noah Visser");
        attributes.put("sn", "Visser");

        assertThatThrownBy(() -> ldapClient.bind(LdapUtils.newLdapName("uid=noah,c=FR,ou=customers"))
                .attributes(attributes).execute())
            .isInstanceOf(NameNotFoundException.class);  // there is no c=FR branch
    }

    @Test
    void theServerChecksTheSchema() {
        var attributes = new BasicAttributes(true);
        attributes.put("objectClass", "inetOrgPerson");
        attributes.put("uid", "noah");
        attributes.put("cn", "Noah Visser");  // no sn: person requires it

        assertThatThrownBy(() -> ldapClient.bind(LdapUtils.newLdapName("uid=noah,c=NL,ou=customers"))
                .attributes(attributes).execute())
            .isInstanceOf(SchemaViolationException.class)
            .hasMessageContaining("sn");

        assertThat(directory.count("ou=customers,dc=example,dc=bank", "(uid=noah)")).isZero();  // nothing was added
    }

    @Test
    void invalidUsernamesNeverReachTheDirectory() {
        assertThatThrownBy(() -> SampleRegistrations.noahAs("Noah Visser"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Invalid username: Noah Visser");
    }
}
