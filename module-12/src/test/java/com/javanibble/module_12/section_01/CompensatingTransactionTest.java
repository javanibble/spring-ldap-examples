package com.javanibble.module_12.section_01;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.support.LdapContextSource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import com.javanibble.closure.AccountClosure;
import com.javanibble.closure.ClosureConfiguration;
import com.javanibble.module_12.support.TestDirectory;

/**
 * Module 12.1 lab – closing an account with {@code @Transactional}: all steps happen, or none stay.
 * <ul>
 *   <li>Lucas is in two groups: closing his account is two group modifications, one rename and an audit call.</li>
 *   <li>When the audit call fails, the transaction manager compensates: the rename is reversed and both
 *       memberships are added back, in reverse order.</li>
 *   <li>Without the transaction manager the same failure leaves a half-closed account.</li>
 *   <li>The bean is a Spring proxy: calling {@code close} on a plain {@code new AccountClosure(..)} is never
 *       transactional.</li>
 * </ul>
 * Compensation is best effort: if an undo operation itself fails, Spring LDAP logs it and moves on.
 */
@SpringJUnitConfig
class CompensatingTransactionTest {

    private static final TestDirectory directory = TestDirectory.start();
    private static final String LUCAS = "uid=lucas,c=DE,ou=customers,dc=example,dc=bank";

    @Configuration(proxyBeanMethods = false)
    @Import(ClosureConfiguration.class)
    static class TestConfiguration {

        @Bean
        LdapContextSource contextSource() {
            return directory.contextSource();
        }

        @Bean
        SwitchableAuditTrail auditTrail() {
            return new SwitchableAuditTrail();
        }
    }

    @Autowired
    private AccountClosure accountClosure;

    @Autowired
    private SwitchableAuditTrail auditTrail;

    @AfterEach
    void resetDirectory() {
        directory.reset();
        auditTrail.reset();
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    private static int groupsOfLucas() {
        return directory.count("ou=groups," + TestDirectory.BASE, "(member=" + LUCAS + ")");
    }

    @Test
    void aSuccessfulClosureCommitsEveryStep() {
        accountClosure.close("DE", "lucas");

        assertThat(directory.count("ou=closed," + TestDirectory.BASE, "(uid=lucas)")).isOne();
        assertThat(directory.count("ou=customers," + TestDirectory.BASE, "(uid=lucas)")).isZero();
        assertThat(groupsOfLucas()).isZero();
        assertThat(auditTrail.closed()).containsExactly("lucas");
    }

    @Test
    void aFailedStepRollsBackTheOthers() {
        auditTrail.failFromNowOn();

        assertThatIllegalStateException().isThrownBy(() -> accountClosure.close("DE", "lucas"))
            .withMessage("Audit system unavailable");

        assertThat(directory.count("ou=customers," + TestDirectory.BASE, "(uid=lucas)")).isOne();  // moved back
        assertThat(directory.count("ou=closed," + TestDirectory.BASE, "(uid=lucas)")).isZero();
        assertThat(groupsOfLucas()).isEqualTo(2);  // premium and beta-testers again
    }

    @Test
    void withoutATransactionTheAccountIsHalfClosed() {
        auditTrail.failFromNowOn();
        var plain = new AccountClosure(LdapClient.create(directory.contextSource()), auditTrail, TestDirectory.BASE);

        assertThatIllegalStateException().isThrownBy(() -> plain.close("DE", "lucas"));

        assertThat(directory.count("ou=closed," + TestDirectory.BASE, "(uid=lucas)")).isOne();  // moved...
        assertThat(groupsOfLucas()).isZero();                                                     // ...and removed
        assertThat(auditTrail.closed()).isEmpty();                                                // but never audited
    }

    @Test
    void theTransactionComesFromTheProxy() {
        assertThat(AopUtils.isAopProxy(accountClosure)).isTrue();
    }
}
