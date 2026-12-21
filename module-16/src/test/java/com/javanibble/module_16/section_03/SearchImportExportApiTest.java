package com.javanibble.module_16.section_03;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.javanibble.customerdirectory.CustomerDirectoryApplication;
import com.javanibble.module_16.support.SeedDataExtension;

/**
 * Module 16.3 lab – search, bulk import and paged export (Modules 3, 11 and 13).
 * <ul>
 *   <li>The surname search uses {@code like(prefix + "*")}, which escapes everything except {@code *}: the service
 *       refuses a {@code *} in the input, or {@code ?surname=*} would list every customer.</li>
 *   <li>{@code POST /api/import} reads LDIF with {@code StrictLdifParser} and accepts entries below
 *       {@code ou=customers} only: anything else, such as a new service account, is rejected.</li>
 *   <li>{@code GET /api/export/{country}} reads the branch in pages on one connection.</li>
 * </ul>
 * The import is generated in the test, so its size is easy to change.
 */
@SpringBootTest(classes = CustomerDirectoryApplication.class)
@AutoConfigureMockMvc
@ExtendWith(SeedDataExtension.class)
class SearchImportExportApiTest {

    @Autowired
    private MockMvcTester mvc;

    private static String generatedCustomers(int count) {
        var ldif = new StringBuilder();
        for (int i = 1; i <= count; i++) {
            var username = "nl-%05d".formatted(i);
            ldif.append("""
                dn: uid=%s,c=NL,ou=customers,dc=example,dc=bank
                objectClass: inetOrgPerson
                uid: %s
                sn: Customer
                cn: Customer %d

                """.formatted(username, username, i));
        }
        return ldif.toString();
    }

    @Test
    void searchBySurname() {
        assertThat(mvc.get().uri("/api/customers?surname=Sch")).hasStatusOk()
            .bodyJson().extractingPath("$[*].username").asArray().containsExactlyInAnyOrder("lucas", "finn");
        assertThat(mvc.get().uri("/api/customers?surname=*")).hasStatus(400);  // like() would keep it a wildcard
    }

    @Test
    void importThenExportInPages() {
        assertThat(mvc.post().uri("/api/import").contentType(MediaType.TEXT_PLAIN).content(generatedCustomers(1_200)))
            .hasStatusOk()
            .bodyJson().isLenientlyEqualTo("{ \"imported\": 1200, \"rejected\": [] }");

        assertThat(mvc.get().uri("/api/export/NL?pageSize=500")).hasStatusOk()
            .bodyJson().satisfies((json) -> {
                assertThat(json).extractingPath("$.pages").isEqualTo(3);        // 1,203 customers
                assertThat(json).extractingPath("$.usernames").asArray().hasSize(1_203);
            });
    }

    @Test
    void entriesOutsideTheCustomersBranchAreRejected() {
        var admin = """
            dn: cn=intruder,ou=applications,dc=example,dc=bank
            objectClass: applicationProcess
            cn: intruder
            """;

        assertThat(mvc.post().uri("/api/import").contentType(MediaType.TEXT_PLAIN).content(admin))
            .hasStatusOk()
            .bodyJson().isLenientlyEqualTo("""
                { "imported": 0, "rejected": ["cn=intruder,ou=applications,dc=example,dc=bank"] }
                """);
    }
}
