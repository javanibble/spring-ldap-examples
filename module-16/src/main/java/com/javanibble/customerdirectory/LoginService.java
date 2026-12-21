package com.javanibble.customerdirectory;

import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.ldap.AuthenticationException;
import org.springframework.ldap.core.LdapClient;
import org.springframework.stereotype.Service;

/**
 * Login with search-then-bind and a lockout after {@value #MAX_ATTEMPTS} failures in a row (Module 9).
 */
@Service
public class LoginService {

    public static final int MAX_ATTEMPTS = 5;

    /** The outcome of a login attempt. */
    public enum Outcome { SUCCESS, FAILED, LOCKED_OUT }

    private final LdapClient ldapClient;
    private final Map<String, Integer> failures = new ConcurrentHashMap<>();

    public LoginService(LdapClient ldapClient) {
        this.ldapClient = Objects.requireNonNull(ldapClient, "ldapClient");
    }

    public Outcome login(String username, String password) {
        if (failures.getOrDefault(username, 0) >= MAX_ATTEMPTS) {
            return Outcome.LOCKED_OUT;
        }
        if (password != null && !password.isBlank() && passwordMatches(username, password)) {
            failures.remove(username);
            return Outcome.SUCCESS;
        }
        int failed = failures.merge(username, 1, Integer::sum);
        return failed >= MAX_ATTEMPTS ? Outcome.LOCKED_OUT : Outcome.FAILED;
    }

    public void unlock(String username) {
        failures.remove(username);
    }

    private boolean passwordMatches(String username, String password) {
        try {
            ldapClient.authenticate()
                .query(query().base("ou=customers").countLimit(2).where("uid").is(username))
                .password(password)
                .execute();
            return true;
        } catch (AuthenticationException | IncorrectResultSizeDataAccessException e) {
            return false;
        }
    }
}
