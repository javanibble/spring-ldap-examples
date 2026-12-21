package com.javanibble.module_15.section_03;

import static io.micrometer.observation.tck.TestObservationRegistryAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.observation.ObservationRegistry;
import io.micrometer.observation.tck.TestObservationRegistry;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.ldap.core.ContextSource;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.support.ContextSourceObservationPostProcessor;
import org.springframework.ldap.core.support.LdapContextSource;
import org.springframework.ldap.core.support.ObservationContextSource;

import com.javanibble.module_15.support.TestDirectory;

/**
 * Module 15.3 lab – Micrometer observations of every directory operation.
 * <ul>
 *   <li>{@link ObservationContextSource} wraps a context source; each operation on its connections is observed
 *       as {@code spring.ldap.dir.context.operations}.</li>
 *   <li>Low-cardinality key values ({@code operation}, {@code base}, {@code urls}) become metric tags; the entry
 *       name is high-cardinality and goes only to traces.</li>
 *   <li>{@link ContextSourceObservationPostProcessor} wraps every context source bean for you. Spring Boot 4.2 does
 *       not register it: declare it as a {@code static @Bean}.</li>
 *   <li>{@code TestObservationRegistry} records observations so a test can assert on them.</li>
 * </ul>
 * With Spring Boot's tracing and metrics configured, these observations become spans and timers without more code.
 */
class ObservationTest {

    private static TestDirectory directory;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void searchesAreObserved() {
        var registry = TestObservationRegistry.create();
        var ldapClient = LdapClient.create(new ObservationContextSource(directory.contextSource(), registry));

        ldapClient.search().name("uid=emma,c=NL,ou=customers").single();

        assertThat(registry)
            .hasObservationWithNameEqualTo("spring.ldap.dir.context.operations")
            .that()
            .hasLowCardinalityKeyValue("operation", "search")
            .hasLowCardinalityKeyValue("base", TestDirectory.BASE)
            .hasContextualNameEqualTo("perform search")
            .hasBeenStarted()
            .hasBeenStopped();
    }

    @Test
    void failuresAreObservedToo() {
        var registry = TestObservationRegistry.create();
        var ldapClient = LdapClient.create(new ObservationContextSource(directory.contextSource(), registry));

        try {
            ldapClient.search().name("uid=nobody,c=NL,ou=customers").single();
        } catch (RuntimeException expected) {
            // the observation records the error before it is rethrown
        }

        assertThat(registry)
            .hasObservationWithNameEqualTo("spring.ldap.dir.context.operations")
            .that()
            .hasError();
    }

    @Configuration(proxyBeanMethods = false)
    static class ObservedConfiguration {

        @Bean
        static ContextSourceObservationPostProcessor contextSourceObservationPostProcessor(
                ObjectProvider<ObservationRegistry> registry) {
            return new ContextSourceObservationPostProcessor(registry);
        }

        @Bean
        ObservationRegistry observationRegistry() {
            return TestObservationRegistry.create();
        }

        @Bean
        LdapContextSource contextSource() {
            return directory.contextSource();
        }
    }

    @Test
    void thePostProcessorWrapsContextSourceBeans() {
        try (var context = new AnnotationConfigApplicationContext(ObservedConfiguration.class)) {
            assertThat(context.getBean(ContextSource.class)).isInstanceOf(ObservationContextSource.class);
        }
    }
}
