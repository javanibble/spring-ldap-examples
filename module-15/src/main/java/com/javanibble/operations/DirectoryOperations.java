package com.javanibble.operations;

import java.util.Objects;

import javax.naming.directory.DirContext;
import javax.naming.directory.SearchControls;
import javax.naming.ldap.LdapContext;

import org.springframework.ldap.core.ContextExecutor;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.core.SearchExecutor;
import org.springframework.ldap.core.support.CountNameClassPairCallbackHandler;

/**
 * Two operations {@code LdapTemplate} has no method for, written with its callback interfaces (Module 15.1).
 * <ul>
 *   <li>{@link #whoAmI()} runs a JNDI call of your own on a managed connection with {@link ContextExecutor}:
 *       Spring LDAP opens and closes the connection and translates exceptions.</li>
 *   <li>{@link #countCustomersSpeaking} uses a {@link SearchExecutor} for JNDI's {@code search} with filter
 *       arguments, which JNDI escapes like {@code LdapQueryBuilder} does, and counts results without mapping them.</li>
 * </ul>
 */
public final class DirectoryOperations {

    private final LdapTemplate ldapTemplate;

    public DirectoryOperations(LdapTemplate ldapTemplate) {
        this.ldapTemplate = Objects.requireNonNull(ldapTemplate, "ldapTemplate");
    }

    /** The identity the directory sees on this application's connections. */
    public String whoAmI() {
        ContextExecutor<String> whoAmI = (DirContext context) -> {
            var response = (WhoAmIRequest.Response) ((LdapContext) context).extendedOperation(new WhoAmIRequest());
            return response.identity();
        };
        return ldapTemplate.executeReadOnly(whoAmI);
    }

    /** How many customers have this {@code preferredLanguage}. */
    public int countCustomersSpeaking(String language) {
        var controls = new SearchControls();
        controls.setSearchScope(SearchControls.SUBTREE_SCOPE);
        controls.setReturningAttributes(new String[0]);  // only the names: nothing to transfer but the count
        SearchExecutor search = (DirContext context) -> context.search("ou=customers",
            "(&(objectClass=inetOrgPerson)(preferredLanguage={0}))", new Object[] { language }, controls);

        var counter = new CountNameClassPairCallbackHandler();
        ldapTemplate.search(search, counter);
        return counter.getNoOfRows();
    }
}
