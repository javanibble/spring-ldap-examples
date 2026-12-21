package com.javanibble.directory;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * The customer API: Spring Boot with Spring Data LDAP repositories and an embedded directory (Module 7).
 * <p>
 * Boot finds {@link CustomerRepository} on its own: with {@code spring-boot-starter-data-ldap} on the classpath it
 * enables LDAP repositories for this package, so {@code @EnableLdapRepositories} is only needed without Boot (see
 * {@code PlainSpringRepositoriesTest}). Run it with {@code mvn spring-boot:run -pl module-07} and open
 * {@code /api/customers/emma}.
 */
@SpringBootApplication
public class CustomersApplication {

    public static void main(String[] args) {
        SpringApplication.run(CustomersApplication.class, args);
    }
}
