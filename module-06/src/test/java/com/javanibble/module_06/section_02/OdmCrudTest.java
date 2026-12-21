package com.javanibble.module_06.section_02;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.ldap.core.LdapTemplate;

import com.javanibble.module_06.support.TestDirectory;
import com.javanibble.segments.Customer;
import com.javanibble.segments.OdmTemplates;
import com.javanibble.segments.SegmentService;

/**
 * Module 6.2 lab – reading and writing entities with {@code LdapTemplate}'s ODM methods.
 * <ul>
 *   <li>{@code find(query)} returns entities; ODM adds the {@code @Entry} object classes to the filter.</li>
 *   <li>The search base is the query's base. {@code LdapTemplate} does not use the {@code @Entry} base for searches,
 *       and {@code findAll(Customer.class)} searches the whole tree: see {@code OdmFailuresDemoTest}.</li>
 *   <li>{@code findOne(query)} expects exactly one: none is {@link EmptyResultDataAccessException}.</li>
 *   <li>{@code create} works out the DN from the {@code @DnAttribute} indexes when {@code @Id} is {@code null}.</li>
 *   <li>{@code update} re-reads the entry and sends only the attributes that changed.</li>
 *   <li>{@code delete} removes the entry named by {@code @Id}.</li>
 * </ul>
 * The template keeps its DirContextAdapter tracking of Module 5 underneath: ODM is a typed layer on top.
 */
class OdmCrudTest {

    private static TestDirectory directory;
    private static LdapTemplate ldapTemplate;
    private static SegmentService segments;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        ldapTemplate = OdmTemplates.ldapTemplate(directory.contextSource());
        segments = new SegmentService(ldapTemplate, TestDirectory.BASE);
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @BeforeEach
    void resetDirectory() {
        directory.reset();
    }

    @Test
    void findReturnsEveryCustomerUnderTheQueryBase() {
        List<Customer> all = ldapTemplate.find(query().base("ou=customers").where("uid").isPresent(), Customer.class);

        assertThat(all).hasSize(6);  // Olivia in ou=closed is outside the base
    }

    @Test
    void findWithAQuery() {
        assertThat(segments.customersIn("DE")).extracting(Customer::getUsername)
            .containsExactlyInAnyOrder("lucas", "mia", "finn");
        assertThat(ldapTemplate.find(query().base("ou=customers").where("preferredLanguage").is("en"), Customer.class))
            .extracting(Customer::getUsername).containsExactlyInAnyOrder("liam", "finn");
    }

    @Test
    void findOneExpectsExactlyOne() {
        assertThat(segments.customer("sophie").getFullName()).isEqualTo("Sophie Jansen");
        assertThatThrownBy(() -> segments.customer("noah")).isInstanceOf(EmptyResultDataAccessException.class);
    }

    @Test
    void createCalculatesTheDnFromTheDnAttributes() {
        var noah = Customer.newCustomer("noah", "NL", "Noah", "Visser");
        noah.setEmails(List.of("noah@example.nl"));
        noah.setLanguage(Locale.of("nl"));

        ldapTemplate.create(noah);

        assertThat(noah.getDn()).hasToString("uid=noah,c=NL,ou=customers");  // filled in by create
        assertThat(segments.customer("noah").getEmails()).containsExactly("noah@example.nl");
    }

    @Test
    void updateWritesTheChangedFields() {
        Customer mia = segments.customer("mia");
        mia.setFullName("Mia Weber-Klein");
        mia.setLanguage(Locale.of("en"));

        ldapTemplate.update(mia);

        Customer reread = segments.customer("mia");
        assertThat(reread.getFullName()).isEqualTo("Mia Weber-Klein");
        assertThat(reread.getLanguage()).isEqualTo(Locale.ENGLISH);
    }

    @Test
    void deleteRemovesTheEntry() {
        ldapTemplate.delete(segments.customer("finn"));

        assertThat(segments.customersIn("DE")).extracting(Customer::getUsername).containsExactlyInAnyOrder("lucas", "mia");
    }
}
