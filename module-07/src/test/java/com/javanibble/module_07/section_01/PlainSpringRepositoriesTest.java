package com.javanibble.module_07.section_01;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.ldap.repository.config.EnableLdapRepositories;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import com.javanibble.directory.CustomerRepository;
import com.javanibble.module_07.support.TestDirectory;

/**
 * Module 7.1 – Spring Data LDAP repositories without Spring Boot.
 * <ul>
 *   <li>{@code @EnableLdapRepositories} scans a package for repository interfaces and implements them.</li>
 *   <li>The repositories need one bean: an {@link LdapTemplate} called {@code ldapTemplate}.</li>
 * </ul>
 * Boot does both for you, which is why {@code CustomersApplication} has no annotation for it.
 */
@SpringJUnitConfig
class PlainSpringRepositoriesTest {

    private static final TestDirectory directory = TestDirectory.start();

    @Configuration(proxyBeanMethods = false)
    @EnableLdapRepositories(basePackageClasses = CustomerRepository.class)
    static class RepositoryConfiguration {

        @Bean
        LdapTemplate ldapTemplate() {
            return new LdapTemplate(directory.contextSource());
        }
    }

    @Autowired
    private CustomerRepository customers;

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void theRepositoryWorksWithoutBoot() {
        assertThat(customers.findByUsername("finn")).isPresent();
    }
}
