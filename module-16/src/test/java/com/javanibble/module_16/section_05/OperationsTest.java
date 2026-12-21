package com.javanibble.module_16.section_05;

import static io.micrometer.observation.tck.TestObservationRegistryAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.observation.tck.TestObservationRegistry;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.ldap.core.support.BaseLdapPathContextSource;
import org.springframework.ldap.core.support.ObservationContextSource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.javanibble.customerdirectory.CustomerDirectoryApplication;

/**
 * Module 16.5 lab – running it: health, and every directory call observed (Module 15).
 * <ul>
 *   <li>{@code /actuator/health} includes the {@code ldap} component from Boot's {@code LdapHealthIndicator}.</li>
 *   <li>The context source bean is an {@code ObservationContextSource}: the post-processor wrapped it.</li>
 *   <li>An API call produces {@code spring.ldap.dir.context.operations} observations, which tracing turns into
 *       spans below the HTTP request's span.</li>
 * </ul>
 * A {@code TestObservationRegistry} bean replaces Boot's registry, so the test can read what was observed.
 */
@SpringBootTest(classes = CustomerDirectoryApplication.class)
@AutoConfigureMockMvc
@Import(OperationsTest.ObservationConfiguration.class)  // with explicit classes, nested ones are not detected
class OperationsTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class ObservationConfiguration {

        @Bean
        TestObservationRegistry observationRegistry() {
            return TestObservationRegistry.create();
        }
    }

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private TestObservationRegistry registry;

    @Autowired
    private BaseLdapPathContextSource contextSource;

    @Test
    void healthIncludesTheDirectory() {
        assertThat(mvc.get().uri("/actuator/health")).hasStatusOk()
            .bodyJson().isLenientlyEqualTo("""
                { "status": "UP", "components": { "ldap": { "status": "UP", "details": { "version": "3" } } } }
                """);
    }

    @Test
    void directoryCallsAreObserved() {
        assertThat(contextSource).isInstanceOf(ObservationContextSource.class);

        mvc.get().uri("/api/customers/emma").exchange();

        assertThat(registry)
            .hasObservationWithNameEqualTo("spring.ldap.dir.context.operations")
            .that()
            .hasLowCardinalityKeyValue("operation", "search");
    }
}
