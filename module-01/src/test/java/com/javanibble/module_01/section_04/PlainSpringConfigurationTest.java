package com.javanibble.module_01.section_04;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import com.javanibble.directory.CustomerCounter;
import com.javanibble.module_01.support.TestDirectory;
import com.javanibble.plainspring.PlainSpringLdapConfiguration;

/**
 * Module 1.4 – Spring LDAP without Spring Boot: the same beans, declared by hand.
 * <ul>
 *   <li>{@code @SpringJUnitConfig} starts a plain Spring context from one {@code @Configuration} class.</li>
 *   <li>{@code @DynamicPropertySource} hands the test server's random URL to the {@code ldap.url} placeholder.</li>
 *   <li>{@link LdapTemplate} and {@link LdapClient} share one context source; either can do every operation.</li>
 * </ul>
 * Older projects declare these beans in XML with the {@code <ldap:context-source>} and {@code <ldap:ldap-template>}
 * namespace elements. The beans are the same; only the syntax differs.
 */
@SpringJUnitConfig(PlainSpringLdapConfiguration.class)
class PlainSpringConfigurationTest {

    private static TestDirectory directory;

    @Autowired
    private CustomerCounter counter;

    @Autowired
    private LdapTemplate ldapTemplate;

    @DynamicPropertySource
    static void ldapProperties(DynamicPropertyRegistry registry) {
        directory = TestDirectory.start();  // runs before the context starts
        registry.add("ldap.url", directory::url);
        registry.add("ldap.base", () -> TestDirectory.BASE);
        registry.add("ldap.user-dn", () -> TestDirectory.SERVICE_ACCOUNT);
        registry.add("ldap.password", () -> TestDirectory.SERVICE_PASSWORD);
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void theHandWrittenBeansWorkLikeBootsOnes() {
        assertThat(counter.countCustomers()).isEqualTo(6);
    }

    @Test
    void ldapTemplateIsTheClassicApiOverTheSameContextSource() {
        var names = ldapTemplate.list("ou=customers");  // the RDNs of the direct children

        assertThat(names).containsExactlyInAnyOrder("c=NL", "c=DE");
    }
}
