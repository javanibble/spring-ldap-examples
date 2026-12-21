package com.javanibble.module_01.section_02;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import javax.naming.InvalidNameException;
import javax.naming.directory.Attributes;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.query.SearchScope;

import com.javanibble.module_01.support.TestDirectory;

/**
 * Module 1.2 lab – the LDAP concepts Spring LDAP builds on: DNs, RDNs, object classes, attributes and scope.
 * <ul>
 *   <li>A DN names an entry from the entry up to the root; {@link LdapName} indexes it the other way round.</li>
 *   <li>The leftmost RDN ({@code uid=emma}) is the entry's own name; the rest is its parent.</li>
 *   <li>Attribute names are case-insensitive, and an attribute can hold several values ({@code mail} for Liam).</li>
 *   <li>Scope decides how deep a search goes: the base entry only, its children, or the whole subtree.</li>
 * </ul>
 * Rule of thumb: search with SUBTREE scope from the branch that holds what you want, never from the root.
 */
class DirectoryConceptsTest {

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
    void aDnIsReadFromTheEntryUpToTheRoot() throws InvalidNameException {
        var dn = new LdapName("uid=emma,c=NL,ou=customers,dc=example,dc=bank");

        assertThat(dn.size()).isEqualTo(5);
        assertThat(dn.get(0)).isEqualTo("dc=bank");               // index 0 is the RIGHTMOST RDN
        assertThat(dn.get(dn.size() - 1)).isEqualTo("uid=emma");   // the entry's own RDN is last
        assertThat(dn.getPrefix(dn.size() - 1)).hasToString("c=NL,ou=customers,dc=example,dc=bank");  // the parent
    }

    @Test
    void anRdnIsATypeAndAValue() throws InvalidNameException {
        var rdn = new LdapName("uid=emma,c=NL,ou=customers,dc=example,dc=bank").getRdn(4);

        assertThat(rdn.getType()).isEqualTo("uid");
        assertThat(rdn.getValue()).isEqualTo("emma");
        assertThat(rdn).isEqualTo(new Rdn("UID=emma"));  // attribute types compare case-insensitively
    }

    @Test
    void anEntryHasObjectClassesAndAttributes() {
        var entry = ldapClient.search().name("uid=liam,c=NL,ou=customers").single();

        assertThat(entry.getStringAttributes("objectClass"))
            .contains("inetOrgPerson", "organizationalPerson", "person", "top");
        assertThat(entry.getStringAttribute("CN")).isEqualTo("Liam Bakker");  // names are case-insensitive
        assertThat(entry.getStringAttributes("mail"))                          // a multi-valued attribute
            .containsExactlyInAnyOrder("liam@example.nl", "liam.bakker@work.example");
    }

    @Test
    void objectScopeReadsOnlyTheBaseEntry() {
        var names = ldapClient.search()
            .query(query().base("ou=customers").searchScope(SearchScope.OBJECT).where("objectClass").isPresent())
            .map((Attributes attributes) -> attributes.get("ou").get()).list();

        assertThat(names).containsExactly("customers");
    }

    @Test
    void oneLevelScopeReadsOnlyTheChildren() {
        var countries = ldapClient.search()
            .query(query().base("ou=customers").searchScope(SearchScope.ONELEVEL).where("objectClass").isPresent())
            .map((Attributes attributes) -> attributes.get("c").get()).list();

        assertThat(countries).containsExactlyInAnyOrder("NL", "DE");  // the customers are one level further down
    }

    @Test
    void subtreeScopeReadsEverythingBelow() {
        var entries = ldapClient.search()
            .query(query().base("ou=customers").searchScope(SearchScope.SUBTREE).where("objectClass").isPresent())
            .map((Attributes attributes) -> attributes.get("objectClass").get(0)).list();

        assertThat(entries).hasSize(9);  // ou=customers itself + 2 countries + 6 customers
    }

    @Test
    void theFilterDecidesWhatMatchesInsideTheScope() {
        var dutch = ldapClient.search()
            .query(query().base("c=NL,ou=customers").where("objectClass").is("inetOrgPerson"))
            .map((Attributes attributes) -> attributes.get("uid").get()).list();

        assertThat(dutch).containsExactlyInAnyOrder("emma", "sophie", "liam");
    }
}
