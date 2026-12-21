package com.javanibble.module_05.section_01;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapClient;

import com.javanibble.module_05.support.TestDirectory;
import com.javanibble.profile.CustomerProfile;
import com.javanibble.profile.CustomerProfileMapper;

/**
 * Module 5.1 – {@link CustomerProfileMapper}, an {@code AbstractContextMapper} that maps optional attributes safely.
 * <ul>
 *   <li>{@code AbstractContextMapper} casts the result for you: implement {@code doMapFromContext}.</li>
 *   <li>Optional single-valued attributes map to {@code null}; an optional multi-valued one maps to an empty list.</li>
 *   <li>The same mapper serves lookups and searches.</li>
 * </ul>
 * Decide in the mapper what "missing" means for each field, so the rest of the code never sees a raw {@code null} array.
 */
class CustomerProfileMapperTest {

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
    void mapsAFullProfile() {
        var emma = ldapClient.search().name("uid=emma,c=NL,ou=customers").map(new CustomerProfileMapper()).single();

        assertThat(emma).isEqualTo(new CustomerProfile("emma", "Emma de Vries", List.of("emma@example.nl"), "+31 20 555 0101", "nl"));
    }

    @Test
    void mapsMissingAttributes() {
        var olivia = ldapClient.search().name("uid=olivia,ou=closed").map(new CustomerProfileMapper()).single();

        assertThat(olivia.phone()).isNull();
        assertThat(olivia.language()).isNull();
        assertThat(olivia.emails()).containsExactly("olivia@example.nl");
    }

    @Test
    void worksForSearchesToo() {
        var dutch = ldapClient.search()
            .query(query().base("c=NL,ou=customers").where("objectClass").is("inetOrgPerson"))
            .map(new CustomerProfileMapper())
            .list();

        assertThat(dutch).extracting(CustomerProfile::username).containsExactlyInAnyOrder("emma", "sophie", "liam");
    }
}
