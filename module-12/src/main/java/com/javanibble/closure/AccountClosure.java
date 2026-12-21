package com.javanibble.closure;

import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.List;
import java.util.Objects;

import javax.naming.Name;
import javax.naming.directory.BasicAttribute;
import javax.naming.directory.DirContext;
import javax.naming.directory.ModificationItem;

import org.springframework.ldap.core.DirContextOperations;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.support.LdapNameBuilder;
import org.springframework.ldap.support.LdapUtils;
import org.springframework.transaction.annotation.Transactional;

/**
 * Closes a customer account in three directory steps and one outside step (Module 12.1):
 * <ol>
 *   <li>remove the customer from every group (one {@code modifyAttributes} per group),</li>
 *   <li>move the entry to {@code ou=closed} (a {@code rename}),</li>
 *   <li>tell the {@link AuditTrail}.</li>
 * </ol>
 * LDAP has no transactions across operations: if step 3 fails, steps 1 and 2 have already happened. With
 * {@code @Transactional} and a {@code ContextSourceTransactionManager}, Spring LDAP records each step and runs the
 * opposite operations in reverse order on rollback. The class is not {@code final}, so Spring can proxy it.
 */
public class AccountClosure {

    private final LdapClient ldapClient;
    private final AuditTrail auditTrail;
    private final Name base;

    public AccountClosure(LdapClient ldapClient, AuditTrail auditTrail, String base) {
        this.ldapClient = Objects.requireNonNull(ldapClient, "ldapClient");
        this.auditTrail = Objects.requireNonNull(auditTrail, "auditTrail");
        this.base = LdapUtils.newLdapName(base);
    }

    @Transactional
    public void close(String country, String username) {
        Name customer = LdapNameBuilder.newInstance("ou=customers").add("c", country).add("uid", username).build();
        String member = LdapUtils.prepend(customer, base).toString();  // group members are absolute DNs

        for (Name group : groupsWithMember(member)) {
            ldapClient.modify(group).attributes(
                new ModificationItem(DirContext.REMOVE_ATTRIBUTE, new BasicAttribute("member", member))).execute();
        }
        ldapClient.modify(customer).name(LdapNameBuilder.newInstance("ou=closed").add("uid", username).build())
            .execute();
        auditTrail.accountClosed(username);  // if this throws, the two steps above are compensated
    }

    private List<Name> groupsWithMember(String member) {
        return ldapClient.search()
            .query(query().base("ou=groups").where("objectClass").is("groupOfNames").and("member").is(member))
            .map((Object context) -> ((DirContextOperations) context).getDn())
            .list();
    }
}
