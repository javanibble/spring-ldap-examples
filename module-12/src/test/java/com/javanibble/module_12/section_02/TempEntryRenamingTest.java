package com.javanibble.module_12.section_02;

import static org.assertj.core.api.Assertions.assertThat;

import javax.naming.directory.Attributes;
import javax.naming.directory.BasicAttribute;
import javax.naming.directory.BasicAttributes;

import com.unboundid.ldap.sdk.LDAPException;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.transaction.compensating.manager.ContextSourceTransactionManager;
import org.springframework.ldap.transaction.compensating.manager.TransactionAwareContextSourceProxy;
import org.springframework.ldap.transaction.compensating.support.DifferentSubtreeTempEntryRenamingStrategy;
import org.springframework.transaction.support.TransactionTemplate;

import com.javanibble.module_12.support.TestDirectory;

/**
 * Module 12.2 lab – how a delete is made undoable: the entry is renamed, not deleted, until commit.
 * <ul>
 *   <li>Inside a transaction, {@code unbind} renames the entry to a temporary name; commit deletes it from there,
 *       rollback renames it back.</li>
 *   <li>{@code DefaultTempEntryRenamingStrategy} appends {@code _temp} to the RDN value: {@code uid=mia_temp}.</li>
 *   <li>{@code DifferentSubtreeTempEntryRenamingStrategy} moves it to a subtree of your choice, where searches
 *       of {@code ou=customers} no longer find it. The subtree must exist.</li>
 *   <li>{@code TransactionTemplate} runs a transaction in code, without {@code @Transactional}.</li>
 * </ul>
 * With the default strategy, searches during the transaction still find {@code uid=mia_temp}: pick the subtree
 * strategy when other readers must not see the half-deleted entry.
 */
class TempEntryRenamingTest {

    private static final String MIA = "uid=mia,c=DE,ou=customers," + TestDirectory.BASE;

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

    private static boolean exists(String dn) {
        try {
            return directory.server().getEntry(dn) != null;
        } catch (LDAPException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void theDefaultStrategyAddsATempSuffix() {
        var proxy = new TransactionAwareContextSourceProxy(directory.contextSource());
        var ldapClient = LdapClient.create(proxy);
        var transactions = new TransactionTemplate(new ContextSourceTransactionManager(proxy));

        transactions.executeWithoutResult((status) -> {
            ldapClient.unbind("uid=mia,c=DE,ou=customers").execute();

            assertThat(exists(MIA)).isFalse();
            assertThat(exists("uid=mia_temp,c=DE,ou=customers," + TestDirectory.BASE)).isTrue();  // not gone yet
        });

        assertThat(exists("uid=mia_temp,c=DE,ou=customers," + TestDirectory.BASE)).isFalse();  // commit deleted it
    }

    @Test
    void aSeparateSubtreeHidesTheEntryFromSearches() {
        directory.ldapClient().bind("ou=tempEntries").attributes(organizationalUnit("tempEntries")).execute();
        var proxy = new TransactionAwareContextSourceProxy(directory.contextSource());
        var ldapClient = LdapClient.create(proxy);
        var manager = new ContextSourceTransactionManager(proxy);
        manager.setRenamingStrategy(new DifferentSubtreeTempEntryRenamingStrategy("ou=tempEntries"));
        var transactions = new TransactionTemplate(manager);

        transactions.executeWithoutResult((status) -> {
            ldapClient.unbind("uid=mia,c=DE,ou=customers").execute();

            assertThat(directory.count("ou=customers," + TestDirectory.BASE, "(uid=mia*)")).isZero();
            assertThat(directory.count("ou=tempEntries," + TestDirectory.BASE, "(uid=mia*)")).isOne();
        });

        assertThat(directory.count(TestDirectory.BASE, "(uid=mia*)")).isZero();
    }

    @Test
    void aRollbackRenamesItBack() {
        var proxy = new TransactionAwareContextSourceProxy(directory.contextSource());
        var ldapClient = LdapClient.create(proxy);
        var transactions = new TransactionTemplate(new ContextSourceTransactionManager(proxy));

        transactions.executeWithoutResult((status) -> {
            ldapClient.unbind("uid=mia,c=DE,ou=customers").execute();
            status.setRollbackOnly();  // as if a later step had failed
        });

        assertThat(exists(MIA)).isTrue();
    }

    private static Attributes organizationalUnit(String name) {
        var attributes = new BasicAttributes(true);
        var objectClass = new BasicAttribute("objectClass");
        objectClass.add("top");
        objectClass.add("organizationalUnit");
        attributes.put(objectClass);
        attributes.put("ou", name);
        return attributes;
    }
}
