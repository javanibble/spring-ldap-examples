package com.javanibble.module_02.section_02;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.ldap.core.DirContextOperations;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.query.ContainerCriteria;

import com.javanibble.customers.Customer;
import com.javanibble.customers.CustomerContextMapper;
import com.javanibble.module_02.support.TestDirectory;

/**
 * Module 2.2 lab – the ways to finish an {@code LdapClient} search.
 * <ul>
 *   <li>Current API (since 4.1): {@code map(mapper)} followed by {@code single()}, {@code optional()},
 *       {@code list()}, {@code set()} or {@code stream()}.</li>
 *   <li>Without a mapper, {@code single()} and {@code list()} return the entries as {@link DirContextOperations}.</li>
 *   <li>{@code single()} and {@code optional()} both throw when two or more entries match; only {@code optional()}
 *       accepts zero.</li>
 *   <li>The older {@code toObject}, {@code toList}, {@code toStream} and {@code toEntry} are deprecated in 4.2. They
 *       still work, and you will meet them in existing code; the last test shows them side by side.</li>
 * </ul>
 * Pick the method that states your expectation: optional() for "maybe one", single() for "exactly one".
 */
class SearchResultMethodsTest {

    private static final CustomerContextMapper MAPPER = new CustomerContextMapper();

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

    private static ContainerCriteria customer(String uid) {
        return query().base("ou=customers").where("uid").is(uid);
    }

    private static ContainerCriteria germanCustomers() {
        return query().base("c=DE,ou=customers").where("objectClass").is("inetOrgPerson");
    }

    @Test
    void singleReturnsExactlyOneResult() {
        Customer mia = ldapClient.search().query(customer("mia")).map(MAPPER).single();

        assertThat(mia.fullName()).isEqualTo("Mia Weber");
    }

    @Test
    void listAndSetReturnEveryResult() {
        List<Customer> list = ldapClient.search().query(germanCustomers()).map(MAPPER).list();
        Set<Customer> set = ldapClient.search().query(germanCustomers()).map(MAPPER).set();

        assertThat(list).hasSize(3).containsExactlyInAnyOrderElementsOf(set);
    }

    @Test
    void streamsMustBeClosed() {
        try (Stream<Customer> customers = ldapClient.search().query(germanCustomers()).map(MAPPER).stream()) {
            // the stream reads results lazily over an open connection; try-with-resources releases it
            assertThat(customers.map(Customer::username)).containsExactlyInAnyOrder("lucas", "mia", "finn");
        }
    }

    @Test
    void optionalIsEmptyWhenNothingMatches() {
        Optional<Customer> nobody = ldapClient.search().query(customer("noah")).map(MAPPER).optional();

        assertThat(nobody).isEmpty();
    }

    @Test
    void singleThrowsWhenNothingMatches() {
        assertThatThrownBy(() -> ldapClient.search().query(customer("noah")).map(MAPPER).single())
            .isInstanceOf(EmptyResultDataAccessException.class);
    }

    @Test
    void singleAndOptionalBothThrowWhenSeveralMatch() {
        assertThatThrownBy(() -> ldapClient.search().query(germanCustomers()).map(MAPPER).single())
            .isInstanceOf(IncorrectResultSizeDataAccessException.class);
        assertThatThrownBy(() -> ldapClient.search().query(germanCustomers()).map(MAPPER).optional())
            .isInstanceOf(IncorrectResultSizeDataAccessException.class);
    }

    @Test
    void withoutAMapperYouGetTheEntries() {
        List<DirContextOperations> entries = ldapClient.search().query(germanCustomers()).list();
        DirContextOperations finn = ldapClient.search().query(customer("finn")).single();

        assertThat(entries).extracting((entry) -> entry.getStringAttribute("uid"))
            .containsExactlyInAnyOrder("lucas", "mia", "finn");
        assertThat(finn.getStringAttribute("sn")).isEqualTo("Schneider");
    }

    @Test
    @SuppressWarnings("deprecation")
    void theDeprecatedFormsGiveTheSameAnswers() {
        Customer toObject = ldapClient.search().query(customer("mia")).toObject(MAPPER);       // map(..).single()
        List<Customer> toList = ldapClient.search().query(germanCustomers()).toList(MAPPER);   // map(..).list()
        DirContextOperations toEntry = ldapClient.search().query(customer("mia")).toEntry();  // single()

        assertThat(toObject).isEqualTo(ldapClient.search().query(customer("mia")).map(MAPPER).single());
        assertThat(toList).hasSize(3);
        assertThat(toEntry.getStringAttribute("cn")).isEqualTo("Mia Weber");
    }
}
