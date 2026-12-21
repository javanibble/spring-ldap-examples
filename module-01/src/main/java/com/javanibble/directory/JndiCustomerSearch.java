package com.javanibble.directory;

import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Objects;

import javax.naming.Context;
import javax.naming.NamingEnumeration;
import javax.naming.NamingException;
import javax.naming.directory.Attribute;
import javax.naming.directory.DirContext;
import javax.naming.directory.InitialDirContext;
import javax.naming.directory.SearchControls;
import javax.naming.directory.SearchResult;

/**
 * Lists customer names with nothing but the JDK's JNDI API – the "before" picture of Module 1.1.
 * <p>
 * Everything Spring LDAP takes away is visible here: building the environment {@link Hashtable}, opening a
 * {@link DirContext}, walking a {@link NamingEnumeration}, closing both in {@code finally}, and the checked
 * {@link NamingException} that every caller must handle (Module 1.3).
 */
public final class JndiCustomerSearch {

    private final String url;
    private final String bindDn;
    private final String password;

    public JndiCustomerSearch(String url, String bindDn, String password) {
        this.url = Objects.requireNonNull(url, "url");
        this.bindDn = Objects.requireNonNull(bindDn, "bindDn");
        this.password = Objects.requireNonNull(password, "password");
    }

    /** The {@code cn} of every {@code inetOrgPerson} under the given DN, in directory order. */
    public List<String> customerNames(String searchBase) throws NamingException {
        Hashtable<String, Object> env = new Hashtable<>();
        env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.ldap.LdapCtxFactory");
        env.put(Context.PROVIDER_URL, url);
        env.put(Context.SECURITY_AUTHENTICATION, "simple");
        env.put(Context.SECURITY_PRINCIPAL, bindDn);
        env.put(Context.SECURITY_CREDENTIALS, password);

        SearchControls controls = new SearchControls();
        controls.setSearchScope(SearchControls.SUBTREE_SCOPE);
        controls.setReturningAttributes(new String[] {"cn"});

        DirContext context = null;
        NamingEnumeration<SearchResult> results = null;
        try {
            context = new InitialDirContext(env);
            results = context.search(searchBase, "(objectClass=inetOrgPerson)", controls);
            List<String> names = new ArrayList<>();
            while (results.hasMore()) {
                Attribute cn = results.next().getAttributes().get("cn");
                names.add((String) cn.get());
            }
            return names;
        } finally {
            if (results != null) {
                try {
                    results.close();
                } catch (NamingException ignored) {
                    // nothing useful to do while closing
                }
            }
            if (context != null) {
                try {
                    context.close();
                } catch (NamingException ignored) {
                    // nothing useful to do while closing
                }
            }
        }
    }
}
