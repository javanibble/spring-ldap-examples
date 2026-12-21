package com.javanibble.module_03.section_02;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import javax.naming.directory.Attributes;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.filter.AndFilter;
import org.springframework.ldap.filter.EqualsFilter;
import org.springframework.ldap.filter.Filter;
import org.springframework.ldap.filter.HardcodedFilter;
import org.springframework.ldap.filter.LikeFilter;
import org.springframework.ldap.filter.NotFilter;
import org.springframework.ldap.filter.OrFilter;
import org.springframework.ldap.filter.PresentFilter;

import com.javanibble.module_03.support.TestDirectory;

/**
 * Module 3.2 lab – the {@code org.springframework.ldap.filter} classes the query builder is made of.
 * <ul>
 *   <li>Each class encodes one piece of RFC 4515 filter syntax; {@code encode()} prints it.</li>
 *   <li>{@link EqualsFilter} escapes its value; {@link LikeFilter} escapes everything except {@code *}.</li>
 *   <li>{@link AndFilter} and {@link OrFilter} collect filters, which suits filters built in a loop.</li>
 *   <li>{@link HardcodedFilter} is copied as is: it must never contain user input.</li>
 *   <li>Any filter goes into a query with {@code query().filter(filter)}.</li>
 * </ul>
 * Prefer the query builder; use the filter classes when the conditions are only known at run time.
 */
class FilterClassesTest {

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
    void equalsFilterEscapesItsValue() {
        assertThat(new EqualsFilter("uid", "emma").encode()).isEqualTo("(uid=emma)");
        assertThat(new EqualsFilter("cn", "Emma (NL)*").encode()).isEqualTo("(cn=Emma \\28NL\\29\\2a)");
    }

    @Test
    void likeFilterKeepsOnlyTheStar() {
        assertThat(new LikeFilter("cn", "Emma (NL)*").encode()).isEqualTo("(cn=Emma \\28NL\\29*)");
    }

    @Test
    void presentAndNotFilters() {
        assertThat(new PresentFilter("mail").encode()).isEqualTo("(mail=*)");
        assertThat(new NotFilter(new PresentFilter("mail")).encode()).isEqualTo("(!(mail=*))");
    }

    @Test
    void anOrFilterBuiltInALoop() {
        var anyOf = new OrFilter();
        for (String username : new String[] {"emma", "mia", "noah"}) {
            anyOf.or(new EqualsFilter("uid", username));
        }
        Filter filter = new AndFilter().and(new EqualsFilter("objectClass", "inetOrgPerson")).and(anyOf);

        var found = ldapClient.search()
            .query(query().base("ou=customers").filter(filter))
            .map((Attributes attributes) -> attributes.get("uid").get())
            .list();

        assertThat(filter.encode()).isEqualTo("(&(objectClass=inetOrgPerson)(|(uid=emma)(uid=mia)(uid=noah)))");
        assertThat(found).containsExactlyInAnyOrder("emma", "mia");
    }

    @Test
    void hardcodedFilterIsCopiedVerbatim() {
        var filter = new HardcodedFilter("(&(objectClass=groupOfNames)(cn=*))");  // fine: a constant, no input

        var groups = ldapClient.search()
            .query(query().base("ou=groups").filter(filter))
            .map((Attributes attributes) -> attributes.get("cn").get())
            .list();

        assertThat(groups).containsExactlyInAnyOrder("premium", "beta-testers");
    }

    @Test
    void aFilterIsValidatedOnlyByTheServer() {
        var broken = new HardcodedFilter("(uid=emma");  // missing ")": the class does not check

        assertThat(broken.encode()).isEqualTo("(uid=emma");
    }
}
