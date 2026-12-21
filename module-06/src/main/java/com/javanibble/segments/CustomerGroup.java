package com.javanibble.segments;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import javax.naming.Name;

import org.springframework.ldap.odm.annotations.Attribute;
import org.springframework.ldap.odm.annotations.DnAttribute;
import org.springframework.ldap.odm.annotations.Entry;
import org.springframework.ldap.odm.annotations.Id;

/**
 * A customer segment such as {@code cn=premium} – a {@code groupOfNames} whose {@code member} values are DNs
 * (Module 6.3).
 * <p>
 * Mapping {@code member} to {@code Set<Name>} makes membership checks compare DNs by meaning, not by string, so
 * {@code UID=emma, C=NL,...} and {@code uid=emma,c=NL,...} are the same member. Members are absolute DNs, because
 * that is what the server stores.
 */
@Entry(objectClasses = {"groupOfNames", "top"}, base = "ou=groups")
public class CustomerGroup {

    @Id
    private Name dn;

    @Attribute(name = "cn")
    @DnAttribute(value = "cn", index = 1)
    private String name;

    @Attribute(name = "description")
    private String description;

    @Attribute(name = "member")
    private Set<Name> members = new LinkedHashSet<>();

    public CustomerGroup() {
    }

    public Name getDn() {
        return dn;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public Set<Name> getMembers() {
        return Collections.unmodifiableSet(members);
    }

    public boolean addMember(Name absoluteDn) {
        return members.add(absoluteDn);
    }

    public boolean removeMember(Name absoluteDn) {
        return members.remove(absoluteDn);
    }
}
