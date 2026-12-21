package com.javanibble.module_03.section_04;

import static org.assertj.core.api.Assertions.assertThat;

import javax.naming.Name;
import javax.naming.ldap.LdapName;

import org.junit.jupiter.api.Test;
import org.springframework.ldap.support.LdapEncoder;
import org.springframework.ldap.support.LdapNameBuilder;
import org.springframework.ldap.support.LdapUtils;

/**
 * Module 3.4 lab – building DNs with {@link LdapNameBuilder} instead of string concatenation.
 * <ul>
 *   <li>{@code newInstance(base).add(type, value)} appends RDNs from the root towards the entry.</li>
 *   <li>Values are escaped: a comma or plus in a value cannot split it into two RDNs.</li>
 *   <li>The result is a {@link LdapName}, which compares by meaning: case and spacing in types do not matter.</li>
 *   <li>{@link LdapEncoder#nameEncode} is the escaping on its own, for the rare hand-built DN.</li>
 * </ul>
 * The same injection rule as for filters: user input goes into a DN only as an RDN value, through the builder.
 */
class LdapNameBuilderTest {

    @Test
    void buildsFromTheRootTowardsTheEntry() {
        Name dn = LdapNameBuilder.newInstance("ou=customers")
            .add("c", "NL")
            .add("uid", "emma")
            .build();

        assertThat(dn).hasToString("uid=emma,c=NL,ou=customers");
    }

    @Test
    void startsFromAnEmptyNameOrAnyBase() {
        Name base = LdapNameBuilder.newInstance().add("dc", "bank").add("dc", "example").build();

        assertThat(base).hasToString("dc=example,dc=bank");
        assertThat(LdapNameBuilder.newInstance(base).add("ou", "groups").build())
            .hasToString("ou=groups,dc=example,dc=bank");
    }

    @Test
    void valuesAreEscaped() {
        Name dn = LdapNameBuilder.newInstance("ou=customers").add("cn", "Bakker, Liam").build();

        assertThat(dn).hasToString("cn=Bakker\\, Liam,ou=customers");
        assertThat(dn.size()).isEqualTo(2);  // still two RDNs: the comma is part of the value
        assertThat(LdapUtils.getStringValue(dn, "cn")).isEqualTo("Bakker, Liam");  // and reads back unescaped
    }

    @Test
    void aMaliciousValueStaysOneRdn() {
        Name dn = LdapNameBuilder.newInstance("ou=customers").add("uid", "eve,ou=applications").build();

        assertThat(dn).hasToString("uid=eve\\,ou\\=applications,ou=customers");  // "," and "=" both escaped
        assertThat(dn.size()).isEqualTo(2);
    }

    @Test
    void ldapNamesCompareByMeaning() {
        assertThat(LdapUtils.newLdapName("UID=emma, C=NL,ou=customers"))
            .isEqualTo(LdapUtils.newLdapName("uid=emma,c=NL,ou=customers"));
    }

    @Test
    void nameEncodeIsTheEscapingOnItsOwn() {
        assertThat(LdapEncoder.nameEncode("Bakker, Liam")).isEqualTo("Bakker\\, Liam");
        assertThat(LdapEncoder.nameEncode("a+b")).isEqualTo("a\\+b");
    }
}
