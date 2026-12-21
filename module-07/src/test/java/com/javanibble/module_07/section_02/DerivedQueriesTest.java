package com.javanibble.module_07.section_02;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.ldap.test.autoconfigure.DataLdapTest;
import org.springframework.test.context.ContextConfiguration;

import com.javanibble.directory.Customer;
import com.javanibble.directory.CustomerRepository;
import com.javanibble.directory.CustomersApplication;

/**
 * Module 7.2 lab – derived queries, {@code @Query} and {@code LdapQuery} parameters.
 * <ul>
 *   <li>The method name is the query: {@code findBy<Property><Operator>And..} over entity properties, not LDAP
 *       attribute names.</li>
 *   <li>Supported operators: {@code Like}, {@code NotLike}, {@code StartingWith}, {@code EndingWith},
 *       {@code Containing}, {@code Not}, {@code GreaterThanEqual}, {@code LessThanEqual}, {@code IsNull} and
 *       {@code IsNotNull}. {@code In} and other keywords throw {@code IllegalArgumentException} when called.</li>
 *   <li>Derived queries search from the {@code @Entry} base, so the closed account is out of reach.</li>
 *   <li>{@code @Query} takes a filter with {@code {0}} placeholders, escaped like Module 3's templates.</li>
 *   <li>{@code findAll(LdapQuery)} accepts any query-builder query for the one-off cases.</li>
 * </ul>
 * Keep derived names short; switch to {@code @Query} or {@code findAll(LdapQuery)} when they grow.
 */
@DataLdapTest
@ContextConfiguration(classes = CustomersApplication.class)  // the app lives outside this test's package
class DerivedQueriesTest {

    @Autowired
    private CustomerRepository customers;

    @Test
    void findByOneProperty() {
        assertThat(customers.findByUsername("sophie")).get().extracting(Customer::getFullName).isEqualTo("Sophie Jansen");
        assertThat(customers.findByUsername("olivia")).isEmpty();  // ou=closed is outside the @Entry base
    }

    @Test
    void findByEmailMatchesAnyValueOfAMultiValuedAttribute() {
        var liam = customers.findByEmail("liam.bakker@work.example").orElseThrow();

        assertThat(liam.getUsername()).isEqualTo("liam");
        assertThat(liam.getEmail()).isEqualTo("liam@example.nl");  // the field holds the first value
    }

    @Test
    void startingWithAndLike() {
        assertThat(customers.findBySurnameStartingWith("Sch")).extracting(Customer::getUsername)
            .containsExactlyInAnyOrder("lucas", "finn");
        assertThat(customers.findByLanguageAndSurnameLike("de", "*e*")).extracting(Customer::getUsername)
            .containsExactly("mia");  // Weber; Schmidt has no "e"
    }

    @Test
    void notNegatesAProperty() {
        assertThat(customers.findByLanguageNot("de")).extracting(Customer::getUsername)
            .containsExactlyInAnyOrder("emma", "sophie", "liam", "finn");
    }

    @Test
    void queryAnnotationWithAPlaceholder() {
        assertThat(customers.findByLogin("emma")).get().extracting(Customer::getUsername).isEqualTo("emma");
        assertThat(customers.findByLogin("mia@example.de")).get().extracting(Customer::getUsername).isEqualTo("mia");
        assertThat(customers.findByLogin("*")).isEmpty();  // the placeholder is escaped
    }

    @Test
    void findAllWithAnLdapQuery() {
        var withPhone = customers.findAll(query().base("ou=customers").where("telephoneNumber").isPresent());

        assertThat(withPhone).extracting(Customer::getUsername).containsExactlyInAnyOrder("emma", "lucas");
    }
}
