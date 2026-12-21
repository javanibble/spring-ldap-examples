package com.javanibble.module_07.section_03;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.javanibble.directory.CustomersApplication;

/**
 * Module 7.3 lab – a REST endpoint on top of the repository, tested end to end against the embedded directory.
 * <ul>
 *   <li>{@code @SpringBootTest} starts the whole application, including Boot's embedded LDAP server.</li>
 *   <li>{@code @AutoConfigureMockMvc} adds a {@link MockMvcTester}: requests go through Spring MVC without a port.</li>
 *   <li>A missing customer is an empty {@code Optional}, which {@code ResponseEntity.of} turns into a 404.</li>
 *   <li>The JSON shows a view of the customer, with the country taken from the DN, and no DN.</li>
 * </ul>
 * The repository is the only LDAP code in the application; everything else is ordinary Spring MVC.
 */
@SpringBootTest(classes = CustomersApplication.class)
@AutoConfigureMockMvc
class CustomerControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void returnsACustomer() {
        assertThat(mvc.get().uri("/api/customers/{username}", "emma"))
            .hasStatusOk()
            .bodyJson()
            .isLenientlyEqualTo("""
                {"username": "emma", "fullName": "Emma de Vries", "email": "emma@example.nl", "country": "NL"}
                """);
    }

    @Test
    void anUnknownCustomerIs404() {
        assertThat(mvc.get().uri("/api/customers/{username}", "noah")).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void searchesBySurnamePrefix() {
        assertThat(mvc.get().uri("/api/customers").param("surname", "Sch"))
            .hasStatusOk()
            .bodyJson()
            .extractingPath("$[*].username").asArray().containsExactlyInAnyOrder("lucas", "finn");
    }

    @Test
    void theDnIsNotExposed() {
        assertThat(mvc.get().uri("/api/customers/{username}", "emma"))
            .bodyText().doesNotContain("dc=example");
    }
}
