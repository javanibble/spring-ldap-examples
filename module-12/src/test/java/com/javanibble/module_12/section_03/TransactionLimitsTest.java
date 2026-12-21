package com.javanibble.module_12.section_03;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.support.LdapContextSource;
import org.springframework.ldap.transaction.compensating.manager.ContextSourceTransactionManager;
import org.springframework.ldap.transaction.compensating.manager.TransactionAwareContextSourceProxy;
import org.springframework.transaction.support.TransactionTemplate;

import com.javanibble.module_12.support.TestDirectory;

/**
 * Module 12.3 lab – what compensating transactions are not.
 * <ul>
 *   <li>Not isolated: every step is a real, immediately visible directory change. Other connections see the
 *       intermediate state, and see it change back on rollback.</li>
 *   <li>Not for anonymous read-only context sources: the transaction manager refuses them.</li>
 *   <li>Not shared with JDBC: {@code ContextSourceAndDataSourceTransactionManager} was removed in Spring LDAP 4.0.
 *       Keep a database and the directory consistent with an outbox or a saga instead.</li>
 * </ul>
 * Use them to keep a few related directory changes together, not as a substitute for database transactions.
 */
class TransactionLimitsTest {

    private static TestDirectory directory;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @AfterEach
    void resetDirectory() {
        directory.reset();
    }

    @Test
    void otherReadersSeeTheIntermediateState() {
        var proxy = new TransactionAwareContextSourceProxy(directory.contextSource());
        var ldapClient = LdapClient.create(proxy);
        var outsider = directory.ldapClient();  // its own connection, outside the transaction
        var transactions = new TransactionTemplate(new ContextSourceTransactionManager(proxy));

        transactions.executeWithoutResult((status) -> {
            ldapClient.modify("uid=finn,c=DE,ou=customers").name("uid=finn,ou=closed").execute();

            var seenOutside = outsider.search().name("uid=finn,ou=closed").single();
            assertThat(seenOutside.getStringAttribute("cn")).isEqualTo("Finn Schneider");  // visible at once
            status.setRollbackOnly();
        });

        assertThat(directory.count("ou=closed," + TestDirectory.BASE, "(uid=finn)")).isZero();
    }

    @Test
    void anonymousReadOnlyIsRefused() {
        var contextSource = new LdapContextSource();
        contextSource.setUrl(directory.url());
        contextSource.setBase(TestDirectory.BASE);
        contextSource.setAnonymousReadOnly(true);
        contextSource.afterPropertiesSet();

        assertThatIllegalArgumentException()
            .isThrownBy(() -> new ContextSourceTransactionManager(contextSource))
            .withMessage("Compensating LDAP transactions cannot be used when context-source is anonymous-read-only");
    }

    @Test
    void theJdbcIntegrationIsGone() {
        assertThatThrownBy(() -> Class.forName("org.springframework.ldap.transaction.compensating.manager."
            + "ContextSourceAndDataSourceTransactionManager"))
            .isInstanceOf(ClassNotFoundException.class);
    }
}
