package com.javanibble.export;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import javax.naming.directory.Attributes;
import javax.naming.directory.SearchControls;

import org.springframework.ldap.control.ControlExchangeDirContextProcessor;
import org.springframework.ldap.control.PagedResultsControlExchangeDirContextProcessor;
import org.springframework.ldap.control.SortControlExchange;
import org.springframework.ldap.core.AttributesMapper;
import org.springframework.ldap.core.ContextSource;
import org.springframework.ldap.core.DirContextProcessor;
import org.springframework.ldap.core.LdapOperations;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.core.support.AggregateDirContextProcessor;
import org.springframework.ldap.core.support.SingleContextSource;

/**
 * Exports the customers of a country branch, which in production holds far more entries than the server returns
 * for one search (Module 11).
 * <p>
 * {@link #usernamesIn} is the naive single search that the server's size limit silently cuts short (Module 11.1).
 * {@link #export} asks for pages with the paged results control (Module 11.2), {@link #usernamesSortedBySurname}
 * lets the server sort (Module 11.3), and {@link #exportSorted} combines both. The controls are request controls
 * on the connection, so this class needs {@code LdapTemplate}: {@code LdapClient} has no {@code DirContextProcessor}
 * parameter.
 */
public final class CustomerExport {

    private static final String CUSTOMERS = "(objectClass=inetOrgPerson)";
    private static final AttributesMapper<String> UID = (Attributes attributes) -> (String) attributes.get("uid").get();

    private final ContextSource contextSource;
    private final LdapTemplate ldapTemplate;

    public CustomerExport(ContextSource contextSource) {
        this.contextSource = Objects.requireNonNull(contextSource, "contextSource");
        this.ldapTemplate = new LdapTemplate(contextSource);
    }

    private static String branch(String country) {
        return "c=" + country + ",ou=customers";
    }

    private static SearchControls usernamesOnly() {
        var controls = new SearchControls();
        controls.setSearchScope(SearchControls.ONELEVEL_SCOPE);
        controls.setReturningAttributes(new String[] { "uid" });
        return controls;
    }

    /** One plain search: at most as many entries as the server's size limit allows, without any error. */
    public List<String> usernamesIn(String country) {
        return ldapTemplate.search(branch(country), CUSTOMERS, usernamesOnly(), UID);
    }

    /** Every customer of the branch, handed to {@code pageConsumer} one page at a time. */
    public ExportResult export(String country, int pageSize, Consumer<List<String>> pageConsumer) {
        return exportWith(country, pageConsumer, new PagedResultsControlExchangeDirContextProcessor(pageSize), null);
    }

    /** The branch sorted by surname, then username, by the server (sort control, RFC 2891). */
    public List<String> usernamesSortedBySurname(String country) {
        var sort = new ControlExchangeDirContextProcessor<>(new SortControlExchange("sn", "uid"));
        return ldapTemplate.search(branch(country), CUSTOMERS, usernamesOnly(), UID, sort);
    }

    /** Paged and sorted: one {@link AggregateDirContextProcessor} sends both controls with every page. */
    public ExportResult exportSorted(String country, int pageSize, Consumer<List<String>> pageConsumer) {
        var paging = new PagedResultsControlExchangeDirContextProcessor(pageSize);
        var sort = new ControlExchangeDirContextProcessor<>(new SortControlExchange("sn", "uid"));
        return exportWith(country, pageConsumer, paging, sort);
    }

    private ExportResult exportWith(String country, Consumer<List<String>> pageConsumer,
            PagedResultsControlExchangeDirContextProcessor paging, DirContextProcessor sort) {
        var processor = new AggregateDirContextProcessor();
        processor.addDirContextProcessor(paging);
        if (sort != null) {
            processor.addDirContextProcessor(sort);
        }
        // The paging cookie is only valid on the connection that received it: keep one connection for all pages.
        return SingleContextSource.doWithSingleContext(contextSource, (LdapOperations operations) -> {
            int pages = 0;
            int customers = 0;
            do {
                List<String> page = operations.search(branch(country), CUSTOMERS, usernamesOnly(), UID, processor);
                pageConsumer.accept(page);
                pages++;
                customers += page.size();
            } while (paging.hasMore());  // the server's cookie is empty after the last page
            return new ExportResult(pages, customers);
        });
    }
}
