package com.javanibble.module_08.section_03;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import javax.naming.directory.Attributes;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.NameNotFoundException;
import org.springframework.ldap.core.AttributesMapper;
import org.springframework.ldap.core.LdapTemplate;

import com.javanibble.module_08.support.TestDirectory;

/**
 * Module 8.3 lab – the {@link LdapTemplate} switches that change how errors and limits are handled.
 * <ul>
 *   <li>{@code setIgnoreNameNotFoundException(true)}: a search under a missing base returns an empty list.</li>
 *   <li>{@code setIgnorePartialResultException(true)}: needed for Active Directory, which answers searches from the
 *       domain root with referrals that JNDI reports as {@code PartialResultException}.</li>
 *   <li>{@code setDefaultCountLimit} and {@code setDefaultTimeLimit} apply to every search without its own limits.</li>
 * </ul>
 * In Spring Boot the same switches are {@code spring.ldap.template.*} properties.
 */
class LdapTemplateOptionsTest {

    private static final AttributesMapper<Object> UID = (Attributes attributes) -> attributes.get("uid").get();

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
    void aMissingBaseIsAnErrorByDefault() {
        var ldapTemplate = new LdapTemplate(directory.contextSource());

        assertThatThrownBy(() -> ldapTemplate.search(query().base("c=FR,ou=customers").where("uid").isPresent(), UID))
            .isInstanceOf(NameNotFoundException.class);
    }

    @Test
    void ignoreNameNotFoundTurnsItIntoNoResults() {
        var ldapTemplate = new LdapTemplate(directory.contextSource());
        ldapTemplate.setIgnoreNameNotFoundException(true);

        assertThat(ldapTemplate.search(query().base("c=FR,ou=customers").where("uid").isPresent(), UID)).isEmpty();
    }

    @Test
    void defaultLimitsApplyToEverySearch() {
        var ldapTemplate = new LdapTemplate(directory.contextSource());
        ldapTemplate.setDefaultCountLimit(4);
        ldapTemplate.setDefaultTimeLimit(2_000);
        ldapTemplate.setIgnorePartialResultException(true);  // harmless here; required against Active Directory

        assertThat(ldapTemplate.search(query().base("ou=customers").where("uid").isPresent(), UID)).hasSize(4);
    }
}
