package com.javanibble.module_10.section_02;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ldap.core.ContextSource;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.test.unboundid.TestContextSourceFactoryBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import com.javanibble.directory.CustomerService;
import com.javanibble.module_10.support.FreePort;

/**
 * Module 10.2 – {@link TestContextSourceFactoryBean}: server, context source and seed data as one Spring bean.
 * <ul>
 *   <li>Creating the bean starts an embedded server, empties it and loads the LDIF file; closing the Spring context
 *       stops the server.</li>
 *   <li>{@code baseOnTarget(true)} sets the partition suffix as the context source's base.</li>
 *   <li>The server lives in a static field of {@code LdapTestUtils}: only one can run per JVM at a time.</li>
 *   <li>Startup includes a fixed one-second pause, so share the Spring context between test classes.</li>
 * </ul>
 * Spring's test context cache keeps the context, and therefore the server, alive for every test class with the same
 * configuration.
 */
@SpringJUnitConfig
class TestContextSourceFactoryBeanTest {

    @Configuration(proxyBeanMethods = false)
    static class TestDirectoryConfiguration {

        @Bean
        TestContextSourceFactoryBean contextSource() {
            var factory = new TestContextSourceFactoryBean();
            factory.setPort(FreePort.find());
            factory.setDefaultPartitionSuffix("dc=example,dc=bank");
            factory.setDefaultPartitionName("example");
            factory.setPrincipal("uid=admin,ou=system");
            factory.setPassword("secret");
            factory.setBaseOnTarget(true);
            factory.setLdifFile(new ClassPathResource("example-bank-content.ldif"));
            return factory;
        }

        @Bean
        LdapTemplate ldapTemplate(ContextSource contextSource) {
            return new LdapTemplate(contextSource);
        }

        @Bean
        CustomerService customerService(LdapTemplate ldapTemplate) {
            return new CustomerService(ldapTemplate);
        }
    }

    @Autowired
    private CustomerService customers;

    @Test
    void theServiceRunsAgainstTheEmbeddedServer() {
        assertThat(customers.usernamesIn("NL")).containsExactlyInAnyOrder("emma", "sophie", "liam");
        assertThat(customers.checkPassword("emma", "Emma-2026")).isTrue();
    }
}
