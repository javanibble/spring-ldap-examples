package com.javanibble.module_01.section_01;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import javax.naming.directory.Attributes;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.support.LdapContextSource;

import com.javanibble.directory.CustomerCounter;
import com.javanibble.module_01.support.TestDirectory;

/**
 * Module 1.1 lab – the first search with Spring LDAP's {@link LdapClient}.
 * <ul>
 *   <li>An {@link LdapContextSource} holds the URL, the base DN and the bind credentials.</li>
 *   <li>{@code LdapClient.create(contextSource)} gives a fluent client: {@code search().query(..).map(mapper).list()}.</li>
 *   <li>Search bases are relative to the context source's base, so {@code ou=customers} is enough.</li>
 *   <li>No checked exceptions, no {@code close()}: the client opens and closes the connection for each call.</li>
 * </ul>
 * Compare this class with {@code RawJndiSearchTest}: same directory, same answer, a fraction of the code.
 */
class FirstLdapClientSearchTest {

    private static TestDirectory directory;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void findsEveryCustomer() {
        var counter = new CustomerCounter(directory.ldapClient());

        var names = counter.customerNames();

        assertThat(names).containsExactlyInAnyOrder(
            "Emma de Vries", "Sophie Jansen", "Liam Bakker", "Lucas Schmidt", "Mia Weber", "Finn Schneider");
        assertThat(counter.countCustomers()).isEqualTo(6);
    }

    @Test
    void buildingTheClientByHand() {
        var contextSource = new LdapContextSource();
        contextSource.setUrl(directory.url());
        contextSource.setBase("dc=example,dc=bank");
        contextSource.setUserDn("cn=online-banking,ou=applications,dc=example,dc=bank");
        contextSource.setPassword("online-banking-secret");
        contextSource.afterPropertiesSet();  // outside a Spring container you must call this yourself
        LdapClient ldapClient = LdapClient.create(contextSource);

        var emails = ldapClient.search()
            .query(query().base("ou=customers").where("uid").is("emma"))
            .map((Attributes attributes) -> (String) attributes.get("mail").get()).list();

        assertThat(emails).containsExactly("emma@example.nl");
    }

    @Test
    void theSameSearchInlineInOneStatement() {
        LdapClient ldapClient = directory.ldapClient();

        var names = ldapClient.search()
            .query(query().base("ou=closed").where("objectClass").is("inetOrgPerson"))
            .map((Attributes attributes) -> attributes.get("cn").get()).list();

        assertThat(names).containsExactly("Olivia Visser");
    }
}
