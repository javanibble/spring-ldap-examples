package com.javanibble.module_02.section_05;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.support.LdapUtils;

import com.javanibble.customers.CustomerDirectory;
import com.javanibble.customers.TemplateCustomerDirectory;
import com.javanibble.module_02.support.TestDirectory;

/**
 * Module 2.5 – the {@link LdapTemplate} way of doing the same searches, because most existing code uses it.
 * <ul>
 *   <li>{@code ldapTemplate.search(query, mapper)} is {@code ldapClient.search().query(query).map(mapper).list()}.</li>
 *   <li>{@code searchForObject} is {@code single()}: it throws {@link EmptyResultDataAccessException} for no match.</li>
 *   <li>{@code lookup(dn, mapper)} is {@code search().name(dn).map(mapper).single()}.</li>
 *   <li>{@code LdapClient.create(ldapTemplate)} wraps an existing template, so both APIs can live side by side.</li>
 * </ul>
 * Write new code with LdapClient; read old code knowing these equivalents.
 */
class LdapTemplateEquivalentsTest {

    private static TestDirectory directory;
    private static LdapTemplate ldapTemplate;
    private static TemplateCustomerDirectory templateDirectory;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        ldapTemplate = new LdapTemplate(directory.contextSource());
        templateDirectory = new TemplateCustomerDirectory(ldapTemplate);
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void bothApisFindTheSameCustomer() {
        var clientDirectory = new CustomerDirectory(LdapClient.create(ldapTemplate), TestDirectory.BASE);

        assertThat(templateDirectory.findByUsername("sophie")).isEqualTo(clientDirectory.findByUsername("sophie"));
    }

    @Test
    void searchForObjectExpectsExactlyOne() {
        assertThat(templateDirectory.getByEmail("mia@example.de").username()).isEqualTo("mia");
        assertThatThrownBy(() -> templateDirectory.getByEmail("nobody@example.nl"))
            .isInstanceOf(EmptyResultDataAccessException.class);
    }

    @Test
    void lookupReadsByDn() {
        var customer = templateDirectory.lookup(LdapUtils.newLdapName("uid=lucas,c=DE,ou=customers"));

        assertThat(customer.emails()).containsExactly("lucas@example.de");
    }

    @Test
    void anAttributesMapperWorksTheSameWay() {
        assertThat(templateDirectory.summaries()).hasSize(6);
    }
}
