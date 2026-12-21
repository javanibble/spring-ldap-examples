package com.javanibble.customerdirectory;

import io.micrometer.observation.ObservationRegistry;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.support.BaseLdapPathContextSource;
import org.springframework.ldap.core.support.ContextSourceObservationPostProcessor;
import org.springframework.ldap.transaction.compensating.manager.ContextSourceTransactionManager;
import org.springframework.ldap.transaction.compensating.manager.TransactionAwareContextSourceProxy;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * How the capstone talks to the directory, on top of the context source Spring Boot builds from {@code spring.ldap.*}.
 * <ul>
 *   <li>Every directory operation is observed: the post-processor wraps Boot's context source in an
 *       {@code ObservationContextSource} (Module 15.3).</li>
 *   <li>The {@link LdapClient} works through a {@link TransactionAwareContextSourceProxy}, so {@code @Transactional}
 *       methods are compensated on failure (Module 12). The proxy is created here rather than as a bean of its own:
 *       as a bean, it would be wrapped by the observation post-processor too, and the transaction manager could no
 *       longer find its target.</li>
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
@EnableTransactionManagement
public class DirectoryConfiguration {

    @Bean
    static ContextSourceObservationPostProcessor contextSourceObservationPostProcessor(
            ObjectProvider<ObservationRegistry> observationRegistry) {
        return new ContextSourceObservationPostProcessor(observationRegistry);
    }

    @Bean
    LdapClient ldapClient(BaseLdapPathContextSource contextSource) {
        return LdapClient.create(new TransactionAwareContextSourceProxy(contextSource));
    }

    @Bean
    ContextSourceTransactionManager transactionManager(BaseLdapPathContextSource contextSource) {
        return new ContextSourceTransactionManager(contextSource);
    }
}
