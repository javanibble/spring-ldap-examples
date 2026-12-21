package com.javanibble.customerdirectory;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.ldap.NameAlreadyBoundException;
import org.springframework.ldap.NameNotFoundException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The REST API of the customer directory.
 * <table>
 *   <caption>Endpoints</caption>
 *   <tr><th>Request</th><th>Answer</th></tr>
 *   <tr><td>{@code POST /api/customers}</td><td>201 with the customer; 409 if the username is taken</td></tr>
 *   <tr><td>{@code GET /api/customers/{username}}</td><td>200 with the customer; 404 if unknown</td></tr>
 *   <tr><td>{@code GET /api/customers?surname=}</td><td>customers whose surname starts with it</td></tr>
 *   <tr><td>{@code PATCH /api/customers/{username}}</td><td>the updated customer</td></tr>
 *   <tr><td>{@code DELETE /api/customers/{username}}</td><td>204: the account is closed</td></tr>
 *   <tr><td>{@code POST /api/login}</td><td>200, 401, or 423 when locked out</td></tr>
 *   <tr><td>{@code POST /api/customers/{username}/password-reset}</td><td>the temporary password</td></tr>
 *   <tr><td>{@code PUT|DELETE /api/segments/{segment}/members/{username}}</td><td>204</td></tr>
 *   <tr><td>{@code GET /api/export/{country}?pageSize=}</td><td>all usernames and the number of pages</td></tr>
 *   <tr><td>{@code POST /api/import} (LDIF body)</td><td>the import report</td></tr>
 * </table>
 * Requests are trusted here: in production this API sits behind the bank's own authentication (Module 14).
 */
@RestController
@RequestMapping("/api")
public class CustomerController {

    /** Login request body. */
    public record Credentials(String username, String password) {
    }

    /** Export response body. */
    public record Export(int pages, List<String> usernames) {
    }

    private final CustomerService customers;
    private final LoginService logins;
    private final ImportService imports;

    public CustomerController(CustomerService customers, LoginService logins, ImportService imports) {
        this.customers = customers;
        this.logins = logins;
        this.imports = imports;
    }

    @PostMapping("/customers")
    @ResponseStatus(HttpStatus.CREATED)
    public Customer register(@RequestBody RegisterCustomer request) {
        return customers.register(request);
    }

    @GetMapping("/customers/{username}")
    public Customer find(@PathVariable String username) {
        return customers.find(username);
    }

    @GetMapping("/customers")
    public List<Customer> search(@RequestParam String surname) {
        return customers.searchBySurname(surname);
    }

    @PatchMapping("/customers/{username}")
    public Customer update(@PathVariable String username, @RequestBody ProfileUpdate update) {
        return customers.updateProfile(username, update);
    }

    @DeleteMapping("/customers/{username}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void close(@PathVariable String username) {
        customers.close(username);
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, String>> login(@RequestBody Credentials credentials) {
        var outcome = logins.login(credentials.username(), credentials.password());
        var status = switch (outcome) {
            case SUCCESS -> HttpStatus.OK;
            case FAILED -> HttpStatus.UNAUTHORIZED;
            case LOCKED_OUT -> HttpStatus.LOCKED;
        };
        return ResponseEntity.status(status).body(Map.of("outcome", outcome.name()));
    }

    @PostMapping("/customers/{username}/password-reset")
    public Map<String, String> resetPassword(@PathVariable String username) {
        var temporary = customers.resetPassword(username);
        logins.unlock(username);
        return Map.of("temporaryPassword", temporary);
    }

    @PutMapping("/segments/{segment}/members/{username}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void join(@PathVariable String segment, @PathVariable String username) {
        customers.addToSegment(segment, username);
    }

    @DeleteMapping("/segments/{segment}/members/{username}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(@PathVariable String segment, @PathVariable String username) {
        customers.removeFromSegment(segment, username);
    }

    @GetMapping("/export/{country}")
    public Export export(@PathVariable String country, @RequestParam(defaultValue = "500") int pageSize) {
        List<String> usernames = new ArrayList<>();
        int pages = customers.export(country, pageSize, usernames::addAll);
        return new Export(pages, usernames);
    }

    @PostMapping(path = "/import", consumes = "text/plain")
    public ImportService.Report importLdif(@RequestBody String ldif) {
        return imports.importLdif(new ByteArrayInputStream(ldif.getBytes(StandardCharsets.UTF_8)));
    }

    @ExceptionHandler(NameNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> notFound(NameNotFoundException e) {
        return Map.of("error", "not found");
    }

    @ExceptionHandler(NameAlreadyBoundException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> alreadyExists(NameAlreadyBoundException e) {
        return Map.of("error", "already exists");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> badRequest(IllegalArgumentException e) {
        return Map.of("error", e.getMessage());
    }
}
