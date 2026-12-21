package com.javanibble.closure;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.support.LdapContextSource;
import org.springframework.ldap.transaction.compensating.manager.ContextSourceTransactionManager;
import org.springframework.ldap.transaction.compensating.manager.TransactionAwareContextSourceProxy;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * The wiring compensating transactions need (Module 12.1), given an {@link LdapContextSource} and an
 * {@link AuditTrail} bean:
 * <ul>
 *   <li>a {@link TransactionAwareContextSourceProxy} around the context source, which hands out one shared,
 *       recording connection inside a transaction;</li>
 *   <li>the {@code LdapClient} built on that proxy, never on the plain context source;</li>
 *   <li>a {@link ContextSourceTransactionManager}, which commits or compensates what was recorded.</li>
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
@EnableTransactionManagement
public class ClosureConfiguration {

    @Bean
    TransactionAwareContextSourceProxy transactionAwareContextSource(LdapContextSource contextSource) {
        return new TransactionAwareContextSourceProxy(contextSource);
    }

    @Bean
    LdapClient ldapClient(TransactionAwareContextSourceProxy transactionAwareContextSource) {
        return LdapClient.create(transactionAwareContextSource);
    }

    @Bean
    ContextSourceTransactionManager transactionManager(TransactionAwareContextSourceProxy transactionAwareContextSource) {
        return new ContextSourceTransactionManager(transactionAwareContextSource);  // it unwraps the proxy itself
    }

    @Bean
    AccountClosure accountClosure(LdapClient ldapClient, AuditTrail auditTrail, LdapContextSource contextSource) {
        return new AccountClosure(ldapClient, auditTrail, contextSource.getBaseLdapPathAsString());
    }
}
