package com.javanibble.module_08.section_01;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.support.BaseLdapPathBeanPostProcessor;
import org.springframework.ldap.core.support.LdapContextSource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import com.javanibble.connectivity.GroupDirectory;
import com.javanibble.module_08.support.TestDirectory;

/**
 * Module 8.1 – {@code BaseLdapNameAware} and {@link BaseLdapPathBeanPostProcessor}: one base DN, injected where needed.
 * <ul>
 *   <li>A bean that implements {@code BaseLdapNameAware} declares that it needs the base DN.</li>
 *   <li>A {@code static} {@link BaseLdapPathBeanPostProcessor} bean reads it from the context source and injects it.</li>
 * </ul>
 * The base is configured once, on the context source, and nowhere else.
 */
@SpringJUnitConfig
class BaseLdapPathAwareTest {

    private static final TestDirectory directory = TestDirectory.start();

    @Configuration(proxyBeanMethods = false)
    static class DirectoryConfiguration {

        @Bean
        LdapContextSource contextSource() {
            return directory.contextSource();
        }

        @Bean
        static BaseLdapPathBeanPostProcessor baseLdapPathBeanPostProcessor() {  // static: post-processors start early
            return new BaseLdapPathBeanPostProcessor();
        }

        @Bean
        GroupDirectory groupDirectory(LdapContextSource contextSource) {
            return new GroupDirectory(LdapClient.create(contextSource));
        }
    }

    @Autowired
    private GroupDirectory groups;

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void theBaseIsInjected() {
        assertThat(groups.base()).hasToString("dc=example,dc=bank");
    }

    @Test
    void andUsedToMakeMembersRelative() {
        assertThat(groups.usernamesIn("beta-testers")).containsExactlyInAnyOrder("sophie", "lucas");
    }
}
