package com.javanibble.module_02.section_05;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.NameNotFoundException;
import org.springframework.ldap.support.LdapUtils;

import com.javanibble.customers.Customer;
import com.javanibble.customers.CustomerDirectory;
import com.javanibble.module_02.support.TestDirectory;

/**
 * Module 2.5 lab – {@link CustomerDirectory}, the module's service, tested end to end.
 * <ul>
 *   <li>Finders return {@code Optional} for "zero or one" and {@code List} for "any number".</li>
 *   <li>A group stores absolute member DNs; the directory makes them relative before looking them up.</li>
 *   <li>{@code streamAll()} must be closed by its caller.</li>
 * </ul>
 * The service hides LDAP entirely: its callers see customers, never filters or DNs.
 */
class CustomerDirectoryTest {

    private static TestDirectory directory;
    private static CustomerDirectory customers;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        customers = new CustomerDirectory(directory.ldapClient(), TestDirectory.BASE);
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void findsACustomerByUsername() {
        assertThat(customers.findByUsername("emma"))
            .get().extracting(Customer::fullName, Customer::country)
            .containsExactly("Emma de Vries", "NL");
    }

    @Test
    void anUnknownUsernameIsEmpty() {
        assertThat(customers.findByUsername("noah")).isEmpty();
    }

    @Test
    void findsACustomerByAnyOfTheirEmails() {
        assertThat(customers.findByEmail("liam.bakker@work.example")).get()
            .extracting(Customer::username).isEqualTo("liam");
    }

    @Test
    void closedAccountsAreNotCustomers() {
        assertThat(customers.findByEmail("olivia@example.nl")).isEmpty();  // she is under ou=closed
    }

    @Test
    void findsBySurnamePrefix() {
        assertThat(customers.findBySurnamePrefix("Sch"))
            .extracting(Customer::username)
            .containsExactlyInAnyOrder("lucas", "finn");
    }

    @Test
    void listsThePremiumCustomers() {
        assertThat(customers.listPremiumCustomers())
            .extracting(Customer::username, Customer::country)
            .containsExactlyInAnyOrder(
                org.assertj.core.groups.Tuple.tuple("emma", "NL"),
                org.assertj.core.groups.Tuple.tuple("lucas", "DE"));
    }

    @Test
    void looksUpByDn() {
        assertThat(customers.lookup(LdapUtils.newLdapName("uid=finn,c=DE,ou=customers")).fullName())
            .isEqualTo("Finn Schneider");
        assertThatThrownBy(() -> customers.lookup(LdapUtils.newLdapName("uid=finn,c=NL,ou=customers")))
            .isInstanceOf(NameNotFoundException.class);
    }

    @Test
    void streamsEveryCustomer() {
        try (var all = customers.streamAll()) {
            assertThat(all.filter((customer) -> customer.country().equals("NL")).count()).isEqualTo(3);
        }
    }
}
