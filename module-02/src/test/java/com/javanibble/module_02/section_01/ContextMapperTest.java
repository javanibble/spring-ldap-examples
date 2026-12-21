package com.javanibble.module_02.section_01;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.ContextMapper;
import org.springframework.ldap.core.DirContextOperations;
import org.springframework.ldap.core.LdapClient;

import com.javanibble.customers.Customer;
import com.javanibble.customers.CustomerContextMapper;
import com.javanibble.module_02.support.TestDirectory;

/**
 * Module 2.1 – {@link ContextMapper}: the mapper that also sees the entry's DN.
 * <ul>
 *   <li>The {@code Object} parameter is a {@link DirContextOperations}; cast it once. A lambda types its parameter
 *       as {@code Object} to pick the ContextMapper overload.</li>
 *   <li>{@code getDn()} is relative to the context source's base, so the country RDN is easy to read.</li>
 *   <li>{@code getStringAttributes} returns every value of a multi-valued attribute.</li>
 * </ul>
 * A ContextMapper is the default choice: everything an AttributesMapper has, plus the name.
 */
class ContextMapperTest {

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
    void mapsTheCountryFromTheDn() {
        var customer = ldapClient.search()
            .query(query().base("ou=customers").where("uid").is("lucas"))
            .map(new CustomerContextMapper()).single();

        assertThat(customer).isEqualTo(new Customer("lucas", "Lucas Schmidt", List.of("lucas@example.de"), "DE"));
    }

    @Test
    void readsEveryValueOfAMultiValuedAttribute() {
        var customer = ldapClient.search()
            .query(query().base("ou=customers").where("uid").is("liam"))
            .map(new CustomerContextMapper()).single();

        assertThat(customer.emails()).containsExactly("liam@example.nl", "liam.bakker@work.example");
        assertThat(customer.primaryEmail()).isEqualTo("liam@example.nl");
    }

    @Test
    void theDnIsRelativeToTheBase() {
        var dn = ldapClient.search()
            .query(query().base("ou=customers").where("uid").is("emma"))
            .map((Object context) -> ((DirContextOperations) context).getDn().toString()).single();

        assertThat(dn).isEqualTo("uid=emma,c=NL,ou=customers");               // no dc=example,dc=bank
    }

    @Test
    void theAbsoluteDnIsThereWhenYouNeedIt() {
        var dn = ldapClient.search()
            .query(query().base("ou=customers").where("uid").is("emma"))
            .map((Object context) -> ((DirContextOperations) context).getNameInNamespace()).single();

        assertThat(dn).isEqualTo("uid=emma,c=NL,ou=customers,dc=example,dc=bank");
    }
}
