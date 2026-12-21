package com.javanibble.module_11.section_02;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import javax.naming.directory.Attributes;
import javax.naming.directory.SearchControls;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.control.PagedResultsControlExchangeDirContextProcessor;
import org.springframework.ldap.core.AttributesMapper;
import org.springframework.ldap.core.LdapTemplate;

import com.javanibble.export.CustomerExport;
import com.javanibble.export.ExportResult;
import com.javanibble.module_11.support.TestDirectory;

/**
 * Module 11.2 lab – reading a large branch page by page with the paged results control (RFC 2696).
 * <ul>
 *   <li>{@code PagedResultsControlExchangeDirContextProcessor(pageSize)} adds the control before each search and
 *       reads the server's cookie after it.</li>
 *   <li>Repeat the same search with the same processor while {@code hasMore()} is true.</li>
 *   <li>The cookie belongs to one connection: {@code SingleContextSource.doWithSingleContext} keeps it open.</li>
 *   <li>Each page is below the server's size limit, so all 10,003 customers arrive.</li>
 * </ul>
 * Process each page as it arrives instead of collecting all of them: memory stays flat however big the branch grows.
 */
class PagedResultsTest {

    private static final AttributesMapper<String> UID = (Attributes attributes) -> (String) attributes.get("uid").get();

    private static TestDirectory directory;
    private static CustomerExport export;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        directory.addGeneratedCustomers("NL", 10_000);
        export = new CustomerExport(directory.contextSource());
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void pagesOfFiveHundredDeliverEveryone() {
        List<List<String>> pages = new ArrayList<>();

        ExportResult result = export.export("NL", 500, pages::add);

        assertThat(result).isEqualTo(new ExportResult(21, 10_003));  // 20 full pages and one of 3
        assertThat(pages).allSatisfy((page) -> assertThat(page).hasSizeLessThanOrEqualTo(500));
        assertThat(pages.getLast()).hasSize(3);
    }

    @Test
    void noCustomerArrivesTwice() {
        var seen = new HashSet<String>();

        export.export("NL", 1_000, seen::addAll);

        assertThat(seen).hasSize(10_003).contains("emma", "nl-00001", "nl-10000");
    }

    @Test
    void thisServerForgivesANewConnectionPerPage() {
        var ldapTemplate = new LdapTemplate(directory.contextSource());  // a new connection for every search
        var processor = new PagedResultsControlExchangeDirContextProcessor(500);
        var controls = new SearchControls();
        controls.setSearchScope(SearchControls.ONELEVEL_SCOPE);
        var seen = new HashSet<String>();

        int pages = 0;
        do {
            seen.addAll(ldapTemplate.search("c=NL,ou=customers", "(objectClass=inetOrgPerson)", controls, UID,
                processor));
            pages++;
        } while (processor.hasMore() && pages < 30);  // a guard, in case a server keeps answering page one

        // UnboundID's cookie carries the position itself. OpenLDAP and Active Directory keep paging state per
        // connection and reject this cookie: an embedded server can hide bugs the real one would show (Module 10.5).
        assertThat(seen).hasSize(10_003);
    }

    @Test
    void aSmallBranchIsOnePage() {
        assertThat(export.export("DE", 500, (page) -> { })).isEqualTo(new ExportResult(1, 3));
    }
}
