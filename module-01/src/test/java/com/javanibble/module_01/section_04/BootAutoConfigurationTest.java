package com.javanibble.module_01.section_04;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.ldap.core.ContextSource;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.core.support.LdapContextSource;
import org.springframework.ldap.odm.core.ObjectDirectoryMapper;

import com.javanibble.directory.CustomerCounter;
import com.javanibble.directory.DirectoryApplication;

/**
 * Module 1.4 lab – what Spring Boot auto-configures for LDAP, started against Boot's embedded UnboundID server.
 * <ul>
 *   <li>{@code spring.ldap.embedded.*} starts an in-memory directory from an LDIF file; {@code port=0} picks a free
 *       port and Boot points {@code spring.ldap.urls} at it.</li>
 *   <li>Boot creates an {@link LdapContextSource}, an {@link LdapTemplate} and an {@link ObjectDirectoryMapper}.</li>
 *   <li>Boot 4.2 does <em>not</em> create an {@link LdapClient}: the application declares it.</li>
 *   <li>{@code spring.ldap.base} is the base every relative DN in the application is resolved against.</li>
 * </ul>
 * Look for the startup line "Example Bank directory has 6 customers" in the test output.
 */
@SpringBootTest(classes = DirectoryApplication.class)
@ExtendWith(OutputCaptureExtension.class)
class BootAutoConfigurationTest {

    @Autowired
    private ConfigurableApplicationContext context;

    @Autowired
    private LdapContextSource contextSource;

    @Autowired
    private CustomerCounter counter;

    @Test
    void bootCreatesTheContextSourceTemplateAndMapper() {
        assertThat(context.getBeanNamesForType(ContextSource.class)).containsExactly("ldapContextSource");
        assertThat(context.getBeanNamesForType(LdapTemplate.class)).containsExactly("ldapTemplate");
        assertThat(context.getBeanNamesForType(ObjectDirectoryMapper.class)).containsExactly("objectDirectoryMapper");
    }

    @Test
    void theLdapClientComesFromTheApplication() {
        // one LdapClient bean, and it is the one DirectoryApplication declares
        assertThat(context.getBeanNamesForType(LdapClient.class)).containsExactly("ldapClient");
        assertThat(context.getBeanFactory().getBeanDefinition("ldapClient").getFactoryBeanName()).isEqualTo("directoryApplication");
    }

    @Test
    void theContextSourcePointsAtTheEmbeddedServer() {
        assertThat(contextSource.getUrls()).singleElement().asString().startsWith("ldap://localhost:");
        assertThat(contextSource.getBaseLdapPathAsString()).isEqualTo("dc=example,dc=bank");
        assertThat(context.getEnvironment().getProperty("local.ldap.port")).isNotBlank();  // the random port
    }

    @Test
    void theEmbeddedServerWasSeededFromTheLdif() {
        assertThat(counter.countCustomers()).isEqualTo(6);
    }

    @Test
    void theStartupRunnerLogsTheCustomerCount(CapturedOutput output) throws Exception {
        // The context started before this test, so its startup line is not in this test's captured output.
        // Run the same ApplicationRunner bean again and read what it logs.
        context.getBean("logCustomerCount", ApplicationRunner.class).run(new DefaultApplicationArguments());

        assertThat(output).contains("Example Bank directory has 6 customers under ou=customers");
    }
}
