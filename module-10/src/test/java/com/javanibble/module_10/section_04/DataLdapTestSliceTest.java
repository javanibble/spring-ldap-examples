package com.javanibble.module_10.section_04;

import static org.assertj.core.api.Assertions.assertThat;

import javax.naming.directory.Attributes;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.ldap.test.autoconfigure.DataLdapTest;
import org.springframework.context.ApplicationContext;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ContextConfiguration;

import com.javanibble.directory.CustomerService;
import com.javanibble.directory.DirectoryApplication;

/**
 * Module 10.4 lab – Spring Boot's {@code @DataLdapTest} slice.
 * <ul>
 *   <li>The slice starts Boot's embedded UnboundID server from {@code spring.ldap.embedded.*} and creates the
 *       {@code LdapContextSource} and {@code LdapTemplate}; nothing else of the application is auto-configured.</li>
 *   <li>{@code @ContextConfiguration} names the application class, because the test package
 *       ({@code com.javanibble.module_10}) is not below it; its {@code @Bean} methods are still applied.</li>
 *   <li>Boot 4.2 does not create an {@code LdapClient} bean: build one from the {@code LdapTemplate} if you want it.</li>
 *   <li>Unlike {@code @DataJpaTest}, nothing is rolled back: a test that writes needs {@code @DirtiesContext}.</li>
 *   <li>The embedded server stores {@code userPassword} exactly as the LDIF gives it.</li>
 * </ul>
 * {@code @DirtiesContext} restarts the server for the next test class: cheap here, but use it only where you write.
 */
@DataLdapTest(properties = {
    "spring.ldap.embedded.base-dn=dc=example,dc=bank",
    "spring.ldap.embedded.ldif=classpath:example-bank.ldif",
    "spring.ldap.base=dc=example,dc=bank"
})
@ContextConfiguration(classes = DirectoryApplication.class)
class DataLdapTestSliceTest {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private LdapTemplate ldapTemplate;

    @Autowired
    private CustomerService customers;

    @Test
    void theSliceProvidesAnLdapTemplate() {
        assertThat(customers.usernamesIn("DE")).containsExactlyInAnyOrder("lucas", "mia", "finn");
        assertThat(context.getBeanNamesForType(LdapClient.class)).isEmpty();  // build it: LdapClient.create(ldapTemplate)
    }

    @Test
    void passwordsAreStoredAsGiven() {
        byte[] stored = ldapTemplate.lookup("uid=emma,c=NL,ou=customers",
            (Attributes attributes) -> (byte[]) attributes.get("userPassword").get());

        assertThat(new String(stored)).isEqualTo("Emma-2026");  // no hashing: fine for tests, never for production
    }

    @Test
    @DirtiesContext  // the registration would otherwise be visible to every later test using this context
    void writesAreNotRolledBack() {
        customers.register("NL", "noah", "Noah", "Visser", "Noah-2026-secret");

        assertThat(customers.checkPassword("noah", "Noah-2026-secret")).isTrue();
    }
}
