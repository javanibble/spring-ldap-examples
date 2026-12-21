package com.javanibble.customerdirectory;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * {@code customer-directory}: the REST service that owns the Example Bank customer lifecycle (Module 16).
 */
@SpringBootApplication
public class CustomerDirectoryApplication {

    public static void main(String[] args) {
        SpringApplication.run(CustomerDirectoryApplication.class, args);
    }
}
