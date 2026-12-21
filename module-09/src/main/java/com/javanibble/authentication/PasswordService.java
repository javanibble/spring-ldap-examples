package com.javanibble.authentication;

import java.security.SecureRandom;
import java.util.Objects;

import javax.naming.NamingException;
import javax.naming.directory.BasicAttribute;
import javax.naming.directory.DirContext;
import javax.naming.directory.ModificationItem;

import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.LdapEntryIdentification;
import org.springframework.ldap.support.LdapUtils;

/**
 * Password change by the customer and password reset by the bank (Module 9.4).
 * <p>
 * A change runs <em>as the customer</em>: the current password is checked by binding with it, and the new one is
 * written over that same connection, so the directory's access rules and password policy apply to the customer.
 * A reset runs as the service account, because the customer has forgotten the password. The new value is sent in
 * clear text over the (TLS-protected, Module 8.2) connection and the server hashes it; a server that does not hash
 * on write needs the client-side hashing of Module 4.1.
 */
public final class PasswordService {

    public static final int MINIMUM_LENGTH = 10;

    private static final String TEMPORARY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

    private final LdapClient ldapClient;
    private final SecureRandom random = new SecureRandom();

    public PasswordService(LdapClient ldapClient) {
        this.ldapClient = Objects.requireNonNull(ldapClient, "ldapClient");
    }

    public void changePassword(String username, String currentPassword, String newPassword) {
        Objects.requireNonNull(newPassword, "newPassword");
        if (newPassword.length() < MINIMUM_LENGTH) {
            throw new IllegalArgumentException("The new password needs at least " + MINIMUM_LENGTH + " characters");
        }
        if (newPassword.equals(currentPassword)) {
            throw new IllegalArgumentException("The new password must differ from the current one");
        }
        ldapClient.authenticate()
            .query(CustomerAuthenticator.customerNamed(username))
            .password(currentPassword)  // a wrong current password fails here with AuthenticationException
            .execute((DirContext context, LdapEntryIdentification entry) -> {
                try {
                    context.modifyAttributes(entry.getRelativeName(), new ModificationItem[] {
                        new ModificationItem(DirContext.REPLACE_ATTRIBUTE, new BasicAttribute("userPassword", newPassword))
                    });
                    return null;
                } catch (NamingException e) {
                    throw LdapUtils.convertLdapException(e);
                }
            });
    }

    /** Sets a random temporary password with the service account and returns it, to send to the customer. */
    public String resetPassword(String username) {
        var entry = ldapClient.search().query(CustomerAuthenticator.customerNamed(username)).single();
        var temporary = temporaryPassword();
        ldapClient.modify(entry.getDn()).attributes(
            new ModificationItem(DirContext.REPLACE_ATTRIBUTE, new BasicAttribute("userPassword", temporary))
        ).execute();
        return temporary;
    }

    private String temporaryPassword() {
        var password = new StringBuilder();
        for (int i = 0; i < 16; i++) {
            password.append(TEMPORARY_ALPHABET.charAt(random.nextInt(TEMPORARY_ALPHABET.length())));
        }
        return password.toString();
    }
}
