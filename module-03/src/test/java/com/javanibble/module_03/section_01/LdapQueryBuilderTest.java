package com.javanibble.module_03.section_01;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.List;

import javax.naming.directory.Attributes;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.query.LdapQuery;
import org.springframework.ldap.query.SearchScope;

import com.javanibble.module_03.support.TestDirectory;

/**
 * Module 3.1 lab – {@code LdapQueryBuilder}: base, scope, attributes, limits and the filter, in one fluent object.
 * <ul>
 *   <li>{@code where(..)} starts a condition: {@code is}, {@code like}, {@code gte}, {@code lte}, {@code isPresent},
 *       and {@code not()} in front of any of them.</li>
 *   <li>{@code and(..)}/{@code or(..)} chain conditions; passing a whole query to {@code and}/{@code or} nests it.</li>
 *   <li>{@code filter().encode()} shows the exact filter string sent to the server: the best debugging aid there is.</li>
 *   <li>A query is an immutable value ({@link LdapQuery}) you can build once and reuse.</li>
 * </ul>
 * Mixing {@code and} and {@code or} in one chain is not allowed: nest a query instead.
 */
class LdapQueryBuilderTest {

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

    private static List<String> usernames(LdapQuery query) {
        return ldapClient.search().query(query).map((Attributes attributes) -> (String) attributes.get("uid").get()).list();
    }

    @Test
    void isMatchesAnExactValue() {
        var query = query().base("ou=customers").where("preferredLanguage").is("de");

        assertThat(query.filter().encode()).isEqualTo("(preferredLanguage=de)");
        assertThat(usernames(query)).containsExactlyInAnyOrder("lucas", "mia");
    }

    @Test
    void likeKeepsTheStarAsAWildcard() {
        var query = query().base("ou=customers").where("cn").like("*Schn*");

        assertThat(query.filter().encode()).isEqualTo("(cn=*Schn*)");
        assertThat(usernames(query)).containsExactly("finn");
    }

    @Test
    void whitespaceWildcardsLikeTurnsSpacesIntoWildcards() {
        var query = query().base("ou=customers").where("cn").whitespaceWildcardsLike("emma vries");

        assertThat(query.filter().encode()).isEqualTo("(cn=*emma*vries*)");  // matching is case-insensitive for cn
        assertThat(usernames(query)).containsExactly("emma");
    }

    @Test
    void gteAndLteCompareInTheAttributesOrdering() {
        var query = query().base("ou=customers").where("uid").gte("l").and("uid").lte("m");

        assertThat(query.filter().encode()).isEqualTo("(&(uid>=l)(uid<=m))");
        assertThat(usernames(query)).containsExactlyInAnyOrder("lucas", "liam");  // "mia" sorts after "m"
    }

    @Test
    void isPresentAndNot() {
        var query = query().base("ou=customers")
            .where("objectClass").is("inetOrgPerson")
            .and("telephoneNumber").not().isPresent();

        assertThat(query.filter().encode()).isEqualTo("(&(objectClass=inetOrgPerson)(!(telephoneNumber=*)))");
        assertThat(usernames(query)).containsExactlyInAnyOrder("sophie", "liam", "mia", "finn");
    }

    @Test
    void nestedQueriesMixAndWithOr() {
        var query = query().base("ou=customers")
            .where("objectClass").is("inetOrgPerson")
            .and(query().where("preferredLanguage").is("en").or("telephoneNumber").isPresent());

        assertThat(query.filter().encode())
            .isEqualTo("(&(objectClass=inetOrgPerson)(|(preferredLanguage=en)(telephoneNumber=*)))");
        assertThat(usernames(query)).containsExactlyInAnyOrder("liam", "finn", "emma", "lucas");
    }

    @Test
    void theQueryCarriesBaseScopeAttributesAndLimit() {
        var query = query()
            .base("c=NL,ou=customers")
            .searchScope(SearchScope.ONELEVEL)
            .attributes("uid", "cn")
            .countLimit(10)
            .where("objectClass").is("inetOrgPerson");

        assertThat(query.base()).hasToString("c=NL,ou=customers");
        assertThat(query.searchScope()).isEqualTo(SearchScope.ONELEVEL);
        assertThat(query.attributes()).containsExactly("uid", "cn");
        assertThat(query.countLimit()).isEqualTo(10);
        assertThat(usernames(query)).containsExactlyInAnyOrder("emma", "sophie", "liam");
    }
}
