package com.javanibble.module_02.section_03;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import javax.naming.directory.Attributes;
import javax.naming.ldap.LdapName;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.NameNotFoundException;
import org.springframework.ldap.core.DirContextOperations;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.support.LdapUtils;

import com.javanibble.customers.CustomerContextMapper;
import com.javanibble.module_02.support.TestDirectory;

/**
 * Module 2.3 lab – lookups: reading one entry by its DN with {@code search().name(dn)}.
 * <ul>
 *   <li>A lookup needs no filter: the DN names exactly one entry.</li>
 *   <li>It is the fastest read there is, but you must know the DN, including the country branch.</li>
 *   <li>A wrong DN is not an empty result: it is a {@link NameNotFoundException}.</li>
 *   <li>{@code name(..)} takes a {@code String} or a {@link javax.naming.Name}; Module 3 builds names safely.</li>
 * </ul>
 * Search when you know an attribute value; look up when you know the DN.
 */
class LookupTest {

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
    void looksUpAnEntryByDn() {
        var customer = ldapClient.search()
            .name("uid=sophie,c=NL,ou=customers")
            .map(new CustomerContextMapper())
            .single();

        assertThat(customer.fullName()).isEqualTo("Sophie Jansen");
        assertThat(customer.country()).isEqualTo("NL");
    }

    @Test
    void acceptsAJavaxNamingName() {
        LdapName dn = LdapUtils.newLdapName("uid=sophie,c=NL,ou=customers");

        var mail = ldapClient.search().name(dn).map((Attributes attributes) -> attributes.get("mail").get()).single();

        assertThat(mail).isEqualTo("sophie@example.nl");
    }

    @Test
    void singleWithoutAMapperReturnsTheEntry() {
        DirContextOperations group = ldapClient.search().name("cn=premium,ou=groups").single();

        assertThat(group.getStringAttributes("member")).hasSize(2);
    }

    @Test
    void theWrongBranchIsNameNotFound() {
        // Lucas is German: c=DE, not c=NL
        assertThatThrownBy(() -> ldapClient.search().name("uid=lucas,c=NL,ou=customers").single())
            .isInstanceOf(NameNotFoundException.class)
            .hasMessageContaining("uid=lucas,c=NL,ou=customers,dc=example,dc=bank");
    }
}
