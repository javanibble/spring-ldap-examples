package com.javanibble.module_07.section_01;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.ldap.test.autoconfigure.DataLdapTest;
import org.springframework.data.repository.PagingAndSortingRepository;
import org.springframework.ldap.support.LdapUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ContextConfiguration;

import com.javanibble.directory.Customer;
import com.javanibble.directory.CustomerRepository;
import com.javanibble.directory.CustomersApplication;

/**
 * Module 7.1 lab – {@code LdapRepository}: CRUD without writing any LDAP code.
 * <ul>
 *   <li>{@code @DataLdapTest} starts only the LDAP part of the app: the embedded server, the template and the
 *       repositories. No web layer.</li>
 *   <li>The ID type is {@code javax.naming.Name}: {@code findById} is a lookup by DN.</li>
 *   <li>{@code findAll()} searches the whole tree, not the {@code @Entry} base, so the closed account is included.</li>
 *   <li>{@code save} creates or updates; a new entity whose DN you set yourself must say so with {@code Persistable}.</li>
 *   <li>There is no paging or sorting: {@code LdapRepository} is not a {@code PagingAndSortingRepository}.</li>
 * </ul>
 * Writes change the shared embedded directory, so the test that writes marks the context dirty.
 */
@DataLdapTest
@ContextConfiguration(classes = CustomersApplication.class)  // the app lives outside this test's package
class CustomerRepositoryTest {

    @Autowired
    private CustomerRepository customers;

    @Test
    void findsByIdWhichIsTheDn() {
        var lucas = customers.findById(LdapUtils.newLdapName("uid=lucas,c=DE,ou=customers"));

        assertThat(lucas).get().extracting(Customer::getFullName).isEqualTo("Lucas Schmidt");
    }

    @Test
    void findAllSearchesTheWholeTree() {
        assertThat(customers.findAll()).extracting(Customer::getUsername)
            .hasSize(7)
            .contains("olivia");  // ou=closed: findAll() does not use the @Entry base
        assertThat(customers.count()).isEqualTo(7);
    }

    @Test
    @DirtiesContext
    void savesANewCustomerAndUpdatesIt() {
        var noah = Customer.newCustomer("noah", "NL", "Noah", "Visser", "noah@example.nl");

        customers.save(noah);                                 // isNew() is true: create
        var saved = customers.findByUsername("noah").orElseThrow();
        saved.setEmail("noah.visser@example.nl");
        customers.save(saved);                                // isNew() is false: update

        assertThat(customers.findByUsername("noah")).get()
            .extracting(Customer::getEmail).isEqualTo("noah.visser@example.nl");
        assertThat(saved.getCountry()).isEqualTo("NL");
    }

    @Test
    void thereIsNoPagingOrSorting() {
        assertThat(PagingAndSortingRepository.class.isAssignableFrom(CustomerRepository.class)).isFalse();
    }
}
