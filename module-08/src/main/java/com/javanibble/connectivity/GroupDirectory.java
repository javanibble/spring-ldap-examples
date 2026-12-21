package com.javanibble.connectivity;

import java.util.Arrays;
import java.util.List;

import javax.naming.ldap.LdapName;

import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.support.BaseLdapNameAware;
import org.springframework.ldap.support.LdapNameBuilder;
import org.springframework.ldap.support.LdapUtils;

/**
 * Lists the usernames in a customer group, as a Spring bean that needs to know the context source's base (Module 8.1).
 * <p>
 * Group members are absolute DNs, so turning them into relative ones needs the base DN. Implementing
 * {@link BaseLdapNameAware} lets Spring inject it: a {@code BaseLdapPathBeanPostProcessor} bean finds the
 * context source and calls {@link #setBaseLdapPath(LdapName)} – no duplicated {@code dc=example,dc=bank} in config.
 */
public class GroupDirectory implements BaseLdapNameAware {

    private final LdapClient ldapClient;
    private LdapName base;

    public GroupDirectory(LdapClient ldapClient) {
        this.ldapClient = ldapClient;
    }

    @Override
    public void setBaseLdapPath(LdapName baseLdapPath) {
        this.base = baseLdapPath;
    }

    public LdapName base() {
        return base;
    }

    public List<String> usernamesIn(String group) {
        var groupDn = LdapNameBuilder.newInstance("ou=groups").add("cn", group).build();
        String[] members = ldapClient.search().name(groupDn).single().getStringAttributes("member");
        return Arrays.stream(members)
            .map((member) -> LdapUtils.removeFirst(LdapUtils.newLdapName(member), base))
            .map((dn) -> LdapUtils.getStringValue(dn, "uid"))
            .toList();
    }
}
