package com.javanibble.authentication;

import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.Objects;
import java.util.Optional;

import javax.naming.NamingException;
import javax.naming.directory.DirContext;

import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.ldap.AuthenticationException;
import org.springframework.ldap.core.AuthenticatedLdapEntryContextMapper;
import org.springframework.ldap.core.ContextSource;
import org.springframework.ldap.core.DirContextOperations;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.LdapEntryIdentification;
import org.springframework.ldap.query.LdapQuery;
import org.springframework.ldap.support.LdapUtils;

/**
 * Checks a customer's username and password the way LDAP intends: search for the entry with the service account,
 * then bind as that entry with the password the customer typed (search-then-bind).
 * <p>
 * Three versions sit side by side for Module 9.1: {@link #checkPassword} with {@code ldapClient.authenticate()},
 * {@link #signIn} that reads the entry while bound as the customer, and {@link #checkPasswordByHand} that does the
 * same two steps with a {@link ContextSource}. Blank passwords are refused before any request is sent (Module 9.2).
 */
public final class CustomerAuthenticator {

    private final LdapClient ldapClient;
    private final ContextSource contextSource;

    public CustomerAuthenticator(LdapClient ldapClient, ContextSource contextSource) {
        this.ldapClient = Objects.requireNonNull(ldapClient, "ldapClient");
        this.contextSource = Objects.requireNonNull(contextSource, "contextSource");
    }

    /** The one customer with this username; {@code countLimit(2)} is enough to detect a duplicate. */
    static LdapQuery customerNamed(String username) {
        return query().base("ou=customers").countLimit(2)
            .where("objectClass").is("inetOrgPerson")
            .and("uid").is(username);
    }

    /** {@code true} if the password is right; {@code false} for a wrong password or an unknown username. */
    public boolean checkPassword(String username, String password) {
        if (password == null || password.isBlank()) {
            return false;  // never send an empty password: some servers treat it as an anonymous bind
        }
        try {
            ldapClient.authenticate().query(customerNamed(username)).password(password).execute();
            return true;
        } catch (AuthenticationException | IncorrectResultSizeDataAccessException e) {
            return false;  // wrong password, or no such customer: the caller must not learn which
        }
    }

    /** Binds as the customer and reads their own entry with that connection, so the directory's rules apply. */
    public Optional<SignedInCustomer> signIn(String username, String password) {
        if (password == null || password.isBlank()) {
            return Optional.empty();
        }
        AuthenticatedLdapEntryContextMapper<SignedInCustomer> asTheCustomer =
            (DirContext context, LdapEntryIdentification entry) -> {
                try {
                    var attributes = context.getAttributes(entry.getRelativeName(),
                        new String[] { "uid", "cn", "preferredLanguage" });
                    var language = attributes.get("preferredLanguage");
                    return new SignedInCustomer((String) attributes.get("uid").get(), (String) attributes.get("cn").get(),
                        language == null ? null : (String) language.get());
                } catch (NamingException e) {
                    throw LdapUtils.convertLdapException(e);
                }
            };
        try {
            return Optional.of(ldapClient.authenticate().query(customerNamed(username)).password(password)
                .execute(asTheCustomer));
        } catch (AuthenticationException | IncorrectResultSizeDataAccessException e) {
            return Optional.empty();
        }
    }

    /** The same search-then-bind, written out: what {@code authenticate()} does for you. */
    public boolean checkPasswordByHand(String username, String password) {
        if (password == null || password.isBlank()) {
            return false;
        }
        Optional<DirContextOperations> entry = ldapClient.search().query(customerNamed(username)).optional();
        if (entry.isEmpty()) {
            return false;
        }
        DirContext context = null;
        try {
            context = contextSource.getContext(entry.get().getNameInNamespace(), password);  // the bind is the check
            return true;
        } catch (AuthenticationException e) {
            return false;
        } finally {
            LdapUtils.closeContext(context);  // always close: this connection is authenticated as the customer
        }
    }
}
