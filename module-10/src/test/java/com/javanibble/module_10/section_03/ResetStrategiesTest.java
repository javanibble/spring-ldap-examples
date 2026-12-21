package com.javanibble.module_10.section_03;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;

import javax.naming.NamingException;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.support.LdapUtils;
import org.springframework.ldap.test.unboundid.LdapTestUtils;

import com.javanibble.directory.CustomerService;
import com.javanibble.module_10.support.TestDirectory;

/**
 * Module 10.3 lab – one server per test class, and resetting its data between tests.
 * <ul>
 *   <li>Starting a server per test is clean but slow; per class (in {@code @BeforeAll}) is the usual choice.</li>
 *   <li>Then every write leaks into the next test unless something undoes it.</li>
 *   <li>UnboundID snapshots restore the whole tree in microseconds; wrap that in an extension.</li>
 *   <li>{@code LdapTestUtils.cleanAndSetup} works on any server: delete everything below a node, then reload LDIF.</li>
 * </ul>
 * Each nested class shows one approach; the first one shows why you need one of the others.
 */
class ResetStrategiesTest {

    private static final TestDirectory directory = TestDirectory.start();
    private static final CustomerService customers = new CustomerService(new LdapTemplate(directory.contextSource()));

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
    class WithoutAReset {

        @Test
        @Order(1)
        void registerNoah() {
            customers.register("NL", "noah", "Noah", "Visser", "Noah-2026-secret");

            assertThat(customers.usernamesIn("NL")).hasSize(4);
        }

        @Test
        @Order(2)
        void noahIsStillThere() {
            assertThat(customers.findByUsername("noah")).isPresent();  // left behind by the test before

            directory.reset();  // tidy up, so the other nested classes start from the seed data
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
    class WithASnapshotReset {

        @RegisterExtension
        final ResetDirectoryExtension reset = new ResetDirectoryExtension(directory);

        @Test
        @Order(1)
        void closeEmma() {
            customers.close("NL", "emma");

            assertThat(directory.count("ou=closed,dc=example,dc=bank", "(uid=emma)")).isOne();
        }

        @Test
        @Order(2)
        void emmaIsBack() {
            assertThat(customers.findByUsername("emma")).isPresent();
            assertThat(directory.count("ou=closed,dc=example,dc=bank", "(uid=emma)")).isZero();
        }
    }

    @Nested
    class WithCleanAndSetup {

        @RegisterExtension
        final ResetDirectoryExtension reset = new ResetDirectoryExtension(directory);

        @Test
        void reloadOnlyTheCustomersBranch() throws NamingException, IOException {
            customers.register("DE", "jonas", "Jonas", "Weber", "Jonas-2026-secret");

            LdapTestUtils.cleanAndSetup(directory.contextSource(), LdapUtils.newLdapName("ou=customers"),
                new ClassPathResource("customers-branch.ldif"));  // delete everything below ou=customers, reload

            assertThat(customers.usernamesIn("DE")).containsExactlyInAnyOrder("lucas", "mia", "finn");
            assertThat(directory.count("ou=groups,dc=example,dc=bank", "(objectClass=groupOfNames)")).isEqualTo(2);
        }
    }
}
