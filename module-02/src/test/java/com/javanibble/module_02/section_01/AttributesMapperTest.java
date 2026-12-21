package com.javanibble.module_02.section_01;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.Collections;

import javax.naming.directory.Attributes;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.AttributesMapper;
import org.springframework.ldap.core.LdapClient;

import com.javanibble.customers.CustomerAttributesMapper;
import com.javanibble.customers.CustomerSummary;
import com.javanibble.module_02.support.TestDirectory;

/**
 * Module 2.1 lab – {@link AttributesMapper}: turning a result's attributes into a Java object.
 * <ul>
 *   <li>The mapper sees only {@link Attributes}: the values, never the DN.</li>
 *   <li>{@code attributes.get("mail").get()} returns the first value; a multi-valued attribute needs {@code getAll()}.</li>
 *   <li>Asking for fewer attributes with {@code attributes(..)} makes the others {@code null} in the mapper.</li>
 *   <li>A lambda must declare its parameter type: {@code (Attributes attributes) -> ..}. An untyped lambda matches
 *       both {@code AttributesMapper} and {@code ContextMapper}, and the compiler reports an ambiguous call.</li>
 * </ul>
 * Use an AttributesMapper for flat read-only views; switch to a ContextMapper as soon as you need the DN.
 */
class AttributesMapperTest {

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
    void mapsAttributesToASummary() {
        var summaries = ldapClient.search()
            .query(query().base("ou=customers").where("uid").is("emma"))
            .map(new CustomerAttributesMapper()).list();

        assertThat(summaries).containsExactly(new CustomerSummary("emma", "Emma de Vries", "emma@example.nl"));
    }

    @Test
    void getReturnsOnlyTheFirstValue() {
        var summary = ldapClient.search()
            .query(query().base("ou=customers").where("uid").is("liam"))
            .map(new CustomerAttributesMapper()).single();

        assertThat(summary.email()).isEqualTo("liam@example.nl");  // Liam has two mail values; the second is lost
    }

    @Test
    void getAllReadsEveryValue() {
        var emails = ldapClient.search()
            .query(query().base("ou=customers").where("uid").is("liam"))
            .map((Attributes attributes) -> Collections.list(attributes.get("mail").getAll()))
            .single();

        assertThat(emails).hasToString("[liam@example.nl, liam.bakker@work.example]");
    }

    @Test
    void attributesYouDidNotAskForAreMissing() {
        var summary = ldapClient.search()
            .query(query().base("ou=customers").attributes("uid", "cn").where("uid").is("emma"))  // no "mail"
            .map(new CustomerAttributesMapper()).single();

        assertThat(summary.email()).isNull();  // not an error: the server simply did not send it
    }

    @Test
    void aLambdaIsAnAttributesMapperWhenItsParameterIsTyped() {
        var names = ldapClient.search()
            .query(query().base("c=DE,ou=customers").where("objectClass").is("inetOrgPerson"))
            .map((Attributes attributes) -> (String) attributes.get("cn").get()).list();
        // .map((attributes) -> ...) would not compile: "reference to map is ambiguous"

        assertThat(names).containsExactlyInAnyOrder("Lucas Schmidt", "Mia Weber", "Finn Schneider");
    }
}
