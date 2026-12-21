package com.javanibble.directory;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * A read-only REST endpoint backed directly by {@link CustomerRepository} (Module 7.3).
 * <p>
 * The response is a {@link CustomerView}, never the entity: the entity's {@code javax.naming.Name} ID is an internal
 * detail, and a DN in an API leaks the directory's structure.
 * <table>
 *   <caption>Endpoints</caption>
 *   <tr><th>Method and path</th><th>Result</th></tr>
 *   <tr><td>{@code GET /api/customers/{username}}</td><td>200 with the customer, or 404</td></tr>
 *   <tr><td>{@code GET /api/customers?surname=Sch}</td><td>200 with the customers whose surname starts with it</td></tr>
 * </table>
 */
@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerRepository customers;

    public CustomerController(CustomerRepository customers) {
        this.customers = customers;
    }

    @GetMapping("/{username}")
    public ResponseEntity<CustomerView> customer(@PathVariable String username) {
        return ResponseEntity.of(customers.findByUsername(username).map(CustomerView::of));
    }

    @GetMapping
    public List<CustomerView> bySurname(@RequestParam String surname) {
        return customers.findBySurnameStartingWith(surname).stream().map(CustomerView::of).toList();
    }

    /** What the API shows of a customer. */
    public record CustomerView(String username, String fullName, String email, String country) {

        static CustomerView of(Customer customer) {
            return new CustomerView(customer.getUsername(), customer.getFullName(), customer.getEmail(),
                customer.getCountry());
        }
    }
}
