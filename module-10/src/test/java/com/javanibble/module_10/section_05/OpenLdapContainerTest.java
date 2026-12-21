package com.javanibble.module_10.section_05;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ldap.SchemaViolationException;
import org.springframework.ldap.core.DirContextAdapter;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.core.support.LdapContextSource;
import org.springframework.ldap.test.unboundid.LdifPopulator;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import com.javanibble.directory.Customer;
import com.javanibble.directory.CustomerService;

/**
 * Module 10.5 lab – the same service against a real OpenLDAP server, started in Docker by Testcontainers.
 * <ul>
 *   <li>An embedded server is fast but is not the server you run in production: schema, password storage, access
 *       control and controls all differ. Keep a few tests against the real thing.</li>
 *   <li>{@code @Testcontainers(disabledWithoutDocker = true)} skips the class when Docker is not running.</li>
 *   <li>The tests carry {@code @Tag("openldap")}: {@code -Popenldap} runs only them, {@code -Pno-docker} leaves
 *       them out.</li>
 *   <li>The {@code osixia/openldap} image creates the root entry from {@code LDAP_DOMAIN}, so the seed data is the
 *       file without the root entry, loaded with {@code LdifPopulator}.</li>
 * </ul>
 * One static container per class: starting OpenLDAP takes seconds, not microseconds.
 */
@Tag("openldap")
@Testcontainers(disabledWithoutDocker = true)
class OpenLdapContainerTest {

    @Container
    private static final GenericContainer<?> openLdap =
        new GenericContainer<>(DockerImageName.parse("osixia/openldap:1.5.0"))
            .withEnv("LDAP_ORGANISATION", "Example Bank")
            .withEnv("LDAP_DOMAIN", "example.bank")
            .withEnv("LDAP_ADMIN_PASSWORD", "admin-secret")
            .withExposedPorts(389)
            .waitingFor(Wait.forLogMessage(".*slapd starting.*", 1));

    private static LdapTemplate ldapTemplate;
    private static CustomerService customers;

    @BeforeAll
    static void loadSeedData() throws Exception {
        var contextSource = new LdapContextSource();
        contextSource.setUrl("ldap://" + openLdap.getHost() + ":" + openLdap.getMappedPort(389));
        contextSource.setBase("dc=example,dc=bank");
        contextSource.setUserDn("cn=admin,dc=example,dc=bank");
        contextSource.setPassword("admin-secret");
        contextSource.afterPropertiesSet();

        var populator = new LdifPopulator();
        populator.setContextSource(contextSource);
        populator.setResource(new ClassPathResource("example-bank-content.ldif"));
        populator.setBase("dc=example,dc=bank");
        populator.setDefaultBase("dc=example,dc=bank");
        populator.afterPropertiesSet();

        ldapTemplate = new LdapTemplate(contextSource);
        customers = new CustomerService(ldapTemplate);
    }

    @Test
    void theServiceWorksAgainstOpenLdap() {
        assertThat(customers.findByUsername("mia")).contains(new Customer("mia", "Mia Weber", "DE"));
        assertThat(customers.checkPassword("mia", "Mia-2026")).isTrue();
        assertThat(customers.checkPassword("mia", "wrong")).isFalse();
    }

    @Test
    void openLdapEnforcesTheSchema() {
        var withoutSurname = new DirContextAdapter("uid=noah,c=NL,ou=customers");
        withoutSurname.setAttributeValues("objectClass", new String[] { "top", "inetOrgPerson" });
        withoutSurname.setAttributeValue("uid", "noah");
        withoutSurname.setAttributeValue("cn", "Noah Visser");  // inetOrgPerson inherits MUST sn from person

        assertThatThrownBy(() -> ldapTemplate.bind(withoutSurname))
            .isInstanceOf(SchemaViolationException.class);
    }
}
