package com.javanibble.directory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.LdapTemplate;

/**
 * The Example Bank directory app – a Spring Boot application that logs how many customers it can see at startup
 * (Module 1.4).
 * <p>
 * {@code application.properties} starts Boot's embedded UnboundID server from {@code example-bank.ldif}, and Boot
 * auto-configures the {@code LdapContextSource} and {@code LdapTemplate}. Boot 4.2 does <em>not</em> create an
 * {@link LdapClient}, so this class declares one on top of the auto-configured template.
 * <p>
 * Run it with {@code mvn spring-boot:run -pl module-01} or from the IDE.
 */
@SpringBootApplication
public class DirectoryApplication {

    private static final Logger log = LoggerFactory.getLogger(DirectoryApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(DirectoryApplication.class, args);
    }

    @Bean
    LdapClient ldapClient(LdapTemplate ldapTemplate) {
        return LdapClient.create(ldapTemplate);
    }

    @Bean
    CustomerCounter customerCounter(LdapClient ldapClient) {
        return new CustomerCounter(ldapClient);
    }

    @Bean
    ApplicationRunner logCustomerCount(CustomerCounter counter) {
        return (args) -> log.info("Example Bank directory has {} customers under {}",
            counter.countCustomers(), CustomerCounter.CUSTOMERS);
    }
}
