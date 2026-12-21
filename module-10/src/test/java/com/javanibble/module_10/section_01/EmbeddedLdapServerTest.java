package com.javanibble.module_10.section_01;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.core.support.LdapContextSource;
import org.springframework.ldap.test.unboundid.EmbeddedLdapServer;
import org.springframework.ldap.test.unboundid.LdifPopulator;

import com.javanibble.directory.Customer;
import com.javanibble.directory.CustomerService;
import com.javanibble.module_10.support.FreePort;

/**
 * Module 10.1 lab – Spring LDAP's own test server: {@link EmbeddedLdapServer} plus {@link LdifPopulator}.
 * <ul>
 *   <li>{@code EmbeddedLdapServer.withPartitionSuffix(..)} builds an UnboundID server and creates the root entry
 *       ({@code objectClass: domain}) for you.</li>
 *   <li>It also adds an administrator, {@code uid=admin,ou=system} with password {@code secret}.</li>
 *   <li>It has no port getter: pick a free port first and pass it to {@code port(..)}.</li>
 *   <li>{@code LdifPopulator} binds every record of an LDIF file below the context source's base, so the file must
 *       not contain the root entry again; {@code setClean(true)} empties the tree first.</li>
 *   <li>{@code configurationCustomizer} gives access to the UnboundID configuration, e.g. for schema or encoders.</li>
 * </ul>
 * The {@code TestDirectory} used in the other modules is the same idea, written directly against UnboundID.
 */
class EmbeddedLdapServerTest {

    private static EmbeddedLdapServer server;
    private static CustomerService customers;

    @BeforeAll
    static void startServer() throws Exception {
        int port = FreePort.find();
        server = EmbeddedLdapServer.withPartitionSuffix("dc=example,dc=bank")
            .port(port)
            .configurationCustomizer((config) -> config.setSchema(null))  // no schema checks: faster, less realistic
            .build();
        server.start();

        var contextSource = new LdapContextSource();
        contextSource.setUrl("ldap://localhost:" + port);
        contextSource.setBase("dc=example,dc=bank");
        contextSource.setUserDn("uid=admin,ou=system");  // the built-in administrator
        contextSource.setPassword("secret");
        contextSource.afterPropertiesSet();

        var populator = new LdifPopulator();
        populator.setContextSource(contextSource);
        populator.setResource(new ClassPathResource("example-bank-content.ldif"));
        populator.setBase("dc=example,dc=bank");
        populator.setDefaultBase("dc=example,dc=bank");
        populator.setClean(true);
        populator.afterPropertiesSet();  // loads the file now

        customers = new CustomerService(new LdapTemplate(contextSource));
    }

    @AfterAll
    static void stopServer() {
        server.close();
    }

    @Test
    void theSeedDataIsLoaded() {
        assertThat(customers.findByUsername("emma")).contains(new Customer("emma", "Emma de Vries", "NL"));
        assertThat(customers.usernamesIn("DE")).containsExactlyInAnyOrder("lucas", "mia", "finn");
    }

    @Test
    void passwordsWork() {
        assertThat(customers.checkPassword("lucas", "Lucas-2026")).isTrue();  // stored in clear text: no encoder
        assertThat(customers.checkPassword("lucas", "wrong")).isFalse();
    }

    @Test
    void aServerStartsOnlyOnce() {
        assertThatIllegalArgumentException()
            .isThrownBy(server::start)
            .withMessage("The server has already been started.");
    }
}
