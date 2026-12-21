package com.javanibble.segments;

import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.List;
import java.util.Objects;

import javax.naming.Name;
import javax.naming.ldap.LdapName;

import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.support.LdapNameBuilder;
import org.springframework.ldap.support.LdapUtils;

/**
 * Manages customers and their segments through ODM entities instead of attributes (Module 6.2 and 6.3).
 * <p>
 * The {@link LdapTemplate} ODM methods – {@code findOne}, {@code find}, {@code findByDn}, {@code create},
 * {@code update} and {@code delete} – take and return entities. Group membership stores absolute DNs, so the service
 * converts between the relative {@code @Id} of a customer and the absolute {@code member} value.
 */
public final class SegmentService {

    private final LdapTemplate ldapTemplate;
    private final LdapName base;

    public SegmentService(LdapTemplate ldapTemplate, String base) {
        this.ldapTemplate = Objects.requireNonNull(ldapTemplate, "ldapTemplate");
        this.base = LdapUtils.newLdapName(Objects.requireNonNull(base, "base"));
    }

    /** One customer; throws {@code EmptyResultDataAccessException} for an unknown username. */
    public Customer customer(String username) {
        return ldapTemplate.findOne(query().base("ou=customers").where("uid").is(username), Customer.class);
    }

    public List<Customer> customersIn(String country) {
        Name branch = LdapNameBuilder.newInstance("ou=customers").add("c", country).build();
        return ldapTemplate.find(query().base(branch).where("uid").isPresent(), Customer.class);
        // no objectClass condition needed: ODM adds the @Entry object classes to every filter
    }

    public CustomerGroup group(String name) {
        return ldapTemplate.findByDn(groupDn(name), CustomerGroup.class);
    }

    /** Adds the customer to the group; returns {@code false} when they were a member already. */
    public boolean addToGroup(String username, String groupName) {
        CustomerGroup group = group(groupName);
        boolean added = group.addMember(LdapUtils.prepend(customer(username).getDn(), base));
        if (added) {
            ldapTemplate.update(group);  // only the member attribute changed, so only it is sent
        }
        return added;
    }

    public List<Customer> membersOf(String groupName) {
        return group(groupName).getMembers().stream()
            .map((member) -> LdapUtils.removeFirst(member, base))
            .map((dn) -> ldapTemplate.findByDn(dn, Customer.class))
            .toList();
    }

    private static Name groupDn(String name) {
        return LdapNameBuilder.newInstance("ou=groups").add("cn", name).build();
    }
}
