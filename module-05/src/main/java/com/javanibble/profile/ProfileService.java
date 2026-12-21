package com.javanibble.profile;

import java.util.List;
import java.util.Objects;

import javax.naming.Name;
import javax.naming.directory.ModificationItem;

import org.springframework.ldap.core.DirContextAdapter;
import org.springframework.ldap.core.DirContextOperations;
import org.springframework.ldap.core.LdapClient;

/**
 * Reads and updates customer profiles through {@link DirContextOperations}, without building attributes or
 * modification items by hand (Module 5).
 * <p>
 * An update is read, change, write: the entry is read into a {@link DirContextAdapter} in update mode, the form's
 * values are set on it, and {@code getModificationItems()} returns only what differs from what was read. When nothing
 * differs, no modify is sent at all. Creating an entry uses a fresh adapter that is not in update mode (Module 5.3).
 */
public final class ProfileService {

    private static final CustomerProfileMapper MAPPER = new CustomerProfileMapper();

    private final LdapClient ldapClient;

    public ProfileService(LdapClient ldapClient) {
        this.ldapClient = Objects.requireNonNull(ldapClient, "ldapClient");
    }

    public CustomerProfile profile(Name dn) {
        return ldapClient.search().name(dn).map(MAPPER).single();
    }

    /** Applies the form and returns the modifications that were sent; an empty list means nothing was sent. */
    public List<ModificationItem> update(Name dn, ProfileChanges changes) {
        DirContextOperations entry = ldapClient.search().name(dn).single();  // update mode: changes are tracked
        if (changes.fullName() != null) {
            entry.setAttributeValue("cn", changes.fullName());
        }
        if (changes.emails() != null) {
            entry.setAttributeValues("mail", changes.emails().toArray());
        }
        if (changes.phone() != null) {
            entry.setAttributeValue("telephoneNumber", changes.phone().isBlank() ? null : changes.phone());
        }
        if (changes.language() != null) {
            entry.setAttributeValue("preferredLanguage", changes.language());
        }

        ModificationItem[] items = entry.getModificationItems();
        if (items.length > 0) {
            ldapClient.modify(dn).attributes(items).execute();
        }
        return List.of(items);
    }

    /** Creates a customer entry from a new adapter: no update mode, so every attribute set is part of the entry. */
    public Name create(Name dn, String username, String givenName, String surname, String email) {
        DirContextAdapter entry = new DirContextAdapter(dn);
        entry.setAttributeValues("objectClass", new String[] {"top", "person", "organizationalPerson", "inetOrgPerson"});
        entry.setAttributeValue("uid", username);
        entry.setAttributeValue("cn", givenName + " " + surname);
        entry.setAttributeValue("givenName", givenName);
        entry.setAttributeValue("sn", surname);
        entry.setAttributeValue("mail", email);
        ldapClient.bind(dn).object(entry).execute();  // the adapter is the object: its attributes are written
        return dn;
    }
}
