package com.javanibble.module_03.section_04;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import javax.naming.Name;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.NameNotFoundException;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.support.LdapUtils;

import com.javanibble.dn.CustomerDns;
import com.javanibble.module_03.support.TestDirectory;

/**
 * Module 3.4 – {@link CustomerDns}: customer DNs from a username and a country, and back again.
 * <ul>
 *   <li>{@code customer("emma", "nl")} gives {@code uid=emma,c=NL,ou=customers}, relative to the base.</li>
 *   <li>{@code LdapUtils.prepend} and {@code removeFirst} convert between relative and absolute DNs.</li>
 *   <li>{@code LdapUtils.getStringValue} reads an RDN value by its type, wherever it is in the DN.</li>
 *   <li>Passing an absolute DN to a client whose context source has a base doubles the base: name not found.</li>
 * </ul>
 * Inside the application, keep DNs relative; make them absolute only where the server stores them (group members).
 */
class CustomerDnsTest {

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
    void buildsACustomerDnFromUsernameAndCountry() {
        Name dn = CustomerDns.customer("emma", "nl");

        assertThat(dn).hasToString("uid=emma,c=NL,ou=customers");
        assertThat(ldapClient.search().name(dn).single().getStringAttribute("cn")).isEqualTo("Emma de Vries");
    }

    @Test
    void rejectsACountryWithoutCustomers() {
        assertThatThrownBy(() -> CustomerDns.customer("emma", "FR"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Example Bank has no customers in FR");
    }

    @Test
    void readsTheUsernameAndCountryBack() {
        Name dn = LdapUtils.newLdapName("uid=lucas,c=DE,ou=customers");

        assertThat(CustomerDns.usernameOf(dn)).isEqualTo("lucas");
        assertThat(CustomerDns.countryOf(dn)).isEqualTo("DE");
    }

    @Test
    void convertsBetweenRelativeAndAbsolute() {
        Name relative = CustomerDns.customer("lucas", "DE");
        Name absolute = CustomerDns.absolute(relative);

        assertThat(absolute).hasToString("uid=lucas,c=DE,ou=customers,dc=example,dc=bank");
        assertThat(CustomerDns.relative(absolute)).isEqualTo(relative);
    }

    @Test
    void groupMembersAreAbsolute() {
        String[] members = ldapClient.search().name("cn=premium,ou=groups").single().getStringAttributes("member");

        assertThat(LdapUtils.newLdapName(members[0])).isEqualTo(CustomerDns.absolute(CustomerDns.customer("emma", "NL")));
    }

    @Test
    void anAbsoluteDnGetsTheBaseAddedTwice() {
        Name absolute = CustomerDns.absolute(CustomerDns.customer("emma", "NL"));

        // the client prepends its base: uid=emma,...,dc=example,dc=bank,dc=example,dc=bank
        assertThatThrownBy(() -> ldapClient.search().name(absolute).single())
            .isInstanceOf(NameNotFoundException.class);
    }
}
