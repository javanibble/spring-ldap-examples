package com.javanibble.module_11.section_03;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.javanibble.export.CustomerExport;
import com.javanibble.module_11.support.TestDirectory;

/**
 * Module 11.3 lab – server-side sorting with the sort control (RFC 2891).
 * <ul>
 *   <li>LDAP returns entries in no particular order; {@code SortControlExchange("sn", "uid")} asks the server to sort
 *       by surname, then username.</li>
 *   <li>The server sorts with each attribute's ordering rule: {@code sn} ignores case, so "de Vries" sorts under d.</li>
 *   <li>Sorting combines with paging through {@code AggregateDirContextProcessor}: the order holds across pages.</li>
 * </ul>
 * Sorting 10,000 entries costs the server memory and time: many servers limit or refuse it, so ask your directory team.
 */
class SortControlTest {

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
    void theServerSortsBySurname() {
        assertThat(export.usernamesSortedBySurname("DE"))
            .containsExactly("lucas", "finn", "mia");  // Schmidt, Schneider, Weber
    }

    @Test
    void sortingHoldsAcrossPages() {
        List<String> all = new ArrayList<>();

        var result = export.exportSorted("NL", 500, all::addAll);

        assertThat(result.customers()).isEqualTo(10_003);
        assertThat(all.getFirst()).isEqualTo("liam");      // Bakker, and "liam" sorts before "nl-..."
        assertThat(all.getLast()).isEqualTo("nl-09995");   // Visser is last; uid breaks the tie
    }
}
