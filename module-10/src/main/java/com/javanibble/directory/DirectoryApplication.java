package com.javanibble.directory;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.ldap.core.LdapTemplate;

/**
 * The Spring Boot application that {@code @DataLdapTest} starts a slice of (Module 10.4). Boot creates the
 * {@code LdapTemplate}; this class adds the {@link CustomerService} on top of it.
 */
@SpringBootApplication
public class DirectoryApplication {

    public static void main(String[] args) {
        SpringApplication.run(DirectoryApplication.class, args);
    }

    @Bean
    CustomerService customerService(LdapTemplate ldapTemplate) {
        return new CustomerService(ldapTemplate);
    }
}
