package com.javanibble.customerdirectory;

import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.security.SecureRandom;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import javax.naming.Name;
import javax.naming.directory.Attributes;
import javax.naming.directory.BasicAttribute;
import javax.naming.directory.DirContext;
import javax.naming.directory.ModificationItem;
import javax.naming.directory.SearchControls;

import org.springframework.ldap.NameNotFoundException;
import org.springframework.ldap.control.PagedResultsControlExchangeDirContextProcessor;
import org.springframework.ldap.core.AttributesMapper;
import org.springframework.ldap.core.DirContextAdapter;
import org.springframework.ldap.core.DirContextOperations;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.LdapOperations;
import org.springframework.ldap.core.support.BaseLdapPathContextSource;
import org.springframework.ldap.core.support.SingleContextSource;
import org.springframework.ldap.support.LdapNameBuilder;
import org.springframework.ldap.support.LdapUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The customer lifecycle, each part built the way an earlier module taught it.
 * <table>
 *   <caption>Where each feature comes from</caption>
 *   <tr><th>Feature</th><th>Methods</th><th>Modules</th></tr>
 *   <tr><td>Register, profile, close</td><td>{@link #register}, {@link #updateProfile}, {@link #close}</td>
 *       <td>4, 5, 12</td></tr>
 *   <tr><td>Find and search</td><td>{@link #find}, {@link #searchBySurname}</td><td>2, 3</td></tr>
 *   <tr><td>Segments</td><td>{@link #addToSegment}, {@link #removeFromSegment}</td><td>6</td></tr>
 *   <tr><td>Password reset</td><td>{@link #resetPassword}</td><td>9</td></tr>
 *   <tr><td>Paged export</td><td>{@link #export}</td><td>11</td></tr>
 * </table>
 */
@Service
public class CustomerService {

    private static final String TEMPORARY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

    private final LdapClient ldapClient;
    private final BaseLdapPathContextSource contextSource;
    private final SecureRandom random = new SecureRandom();

    public CustomerService(LdapClient ldapClient, BaseLdapPathContextSource contextSource) {
        this.ldapClient = Objects.requireNonNull(ldapClient, "ldapClient");
        this.contextSource = Objects.requireNonNull(contextSource, "contextSource");
    }

    public Customer register(RegisterCustomer request) {
        var dn = LdapNameBuilder.newInstance("ou=customers").add("c", request.country()).add("uid", request.username())
            .build();
        var entry = new DirContextAdapter(dn);
        entry.setAttributeValues("objectClass", new String[] { "top", "person", "organizationalPerson", "inetOrgPerson" });
        entry.setAttributeValue("uid", request.username());
        entry.setAttributeValue("givenName", request.givenName());
        entry.setAttributeValue("sn", request.surname());
        entry.setAttributeValue("cn", request.givenName() + " " + request.surname());
        entry.setAttributeValue("mail", request.email());
        entry.setAttributeValue("userPassword", request.password());  // over TLS in production (Module 8.2)
        // .attributes(..), not .object(entry): in Spring LDAP 4.2.1 ObservationContextSource fails with a
        // NullPointerException on a bind without attributes, which is what .object(..) sends.
        ldapClient.bind(dn).attributes(entry.getAttributes()).execute();  // NameAlreadyBoundException if taken
        return find(request.username());
    }

    public Customer find(String username) {
        return toCustomer(entryOf(username));
    }

    public List<Customer> searchBySurname(String prefix) {
        if (prefix == null || prefix.isBlank() || prefix.contains("*")) {
            // like() escapes everything except "*", which stays a wildcard: refuse it, or "*" lists everyone
            throw new IllegalArgumentException("surname must be a plain prefix");
        }
        return ldapClient.search()
            .query(query().base("ou=customers").where("objectClass").is("inetOrgPerson").and("sn").like(prefix + "*"))
            .list().stream()
            .map((entry) -> toCustomer((DirContextOperations) entry))
            .toList();
    }

    public Customer updateProfile(String username, ProfileUpdate update) {
        var entry = entryOf(username);
        if (update.email() != null) {
            entry.setAttributeValue("mail", update.email());
        }
        if (update.language() != null) {
            entry.setAttributeValue("preferredLanguage", update.language());
        }
        ldapClient.modify(entry.getDn()).attributes(entry.getModificationItems()).execute();  // only what changed
        return find(username);
    }

    /** Leaves every segment, then moves the entry to {@code ou=closed}; undone as a whole if a step fails. */
    @Transactional
    public void close(String username) {
        var entry = entryOf(username);
        for (String segment : segmentsOf(entry.getDn())) {
            removeFromSegment(segment, username);
        }
        ldapClient.modify(entry.getDn()).name(LdapNameBuilder.newInstance("ou=closed").add("uid", username).build())
            .execute();
    }

    public void addToSegment(String segment, String username) {
        modifyMembership(segment, username, DirContext.ADD_ATTRIBUTE);
    }

    public void removeFromSegment(String segment, String username) {
        modifyMembership(segment, username, DirContext.REMOVE_ATTRIBUTE);
    }

    /** Sets a random 16-character temporary password and returns it. */
    public String resetPassword(String username) {
        var entry = entryOf(username);
        var temporary = new StringBuilder();
        for (int i = 0; i < 16; i++) {
            temporary.append(TEMPORARY_ALPHABET.charAt(random.nextInt(TEMPORARY_ALPHABET.length())));
        }
        ldapClient.modify(entry.getDn()).attributes(new ModificationItem(DirContext.REPLACE_ATTRIBUTE,
            new BasicAttribute("userPassword", temporary.toString()))).execute();
        return temporary.toString();
    }

    /** All usernames of a country branch, a page at a time, on one connection (Module 11.2). */
    public int export(String country, int pageSize, Consumer<List<String>> pageConsumer) {
        var controls = new SearchControls();
        controls.setSearchScope(SearchControls.ONELEVEL_SCOPE);
        controls.setReturningAttributes(new String[] { "uid" });
        AttributesMapper<String> uid = (Attributes attributes) -> (String) attributes.get("uid").get();
        var paging = new PagedResultsControlExchangeDirContextProcessor(pageSize);

        return SingleContextSource.doWithSingleContext(contextSource, (LdapOperations operations) -> {
            int pages = 0;
            do {
                pageConsumer.accept(operations.search("c=" + country + ",ou=customers", "(objectClass=inetOrgPerson)",
                    controls, uid, paging));
                pages++;
            } while (paging.hasMore());
            return pages;
        });
    }

    private DirContextOperations entryOf(String username) {
        return ldapClient.search()
            .query(query().base("ou=customers").countLimit(2).where("objectClass").is("inetOrgPerson")
                .and("uid").is(username))
            .optional()
            .map(DirContextOperations.class::cast)  // the mapper-less form returns the general LdapDataEntry type
            .orElseThrow(() -> new NameNotFoundException("No customer " + username));
    }

    private List<String> segmentsOf(Name customerDn) {
        String member = LdapUtils.prepend(customerDn, contextSource.getBaseLdapName()).toString();
        return ldapClient.search()
            .query(query().base("ou=groups").where("objectClass").is("groupOfNames").and("member").is(member))
            .map((Attributes attributes) -> (String) attributes.get("cn").get())
            .list();
    }

    private void modifyMembership(String segment, String username, int operation) {
        var member = LdapUtils.prepend(entryOf(username).getDn(), contextSource.getBaseLdapName()).toString();
        ldapClient.modify(LdapNameBuilder.newInstance("ou=groups").add("cn", segment).build())
            .attributes(new ModificationItem(operation, new BasicAttribute("member", member)))
            .execute();
    }

    private Customer toCustomer(DirContextOperations entry) {
        return new Customer(entry.getStringAttribute("uid"), LdapUtils.getStringValue(entry.getDn(), "c"),
            entry.getStringAttribute("cn"), entry.getStringAttribute("mail"),
            entry.getStringAttribute("preferredLanguage"), segmentsOf(entry.getDn()));
    }
}
