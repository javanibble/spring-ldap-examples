package com.javanibble.module_16.section_04;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.javanibble.customerdirectory.CustomerDirectoryApplication;
import com.javanibble.module_16.support.SeedDataExtension;

/**
 * Module 16.4 lab – segment membership: groups whose {@code member} values are customer DNs (Modules 6 and 14).
 * <ul>
 *   <li>{@code PUT} adds the customer's full DN to the group, {@code DELETE} removes exactly that value.</li>
 *   <li>A customer's segments are found by searching {@code ou=groups} for {@code (member=<dn>)}.</li>
 *   <li>An unknown username is 404: the service looks the customer up before it touches the group.</li>
 * </ul>
 * Segments drive authorization too: Module 14 turns {@code cn=premium} into {@code ROLE_PREMIUM}.
 */
@SpringBootTest(classes = CustomerDirectoryApplication.class)
@AutoConfigureMockMvc
@ExtendWith(SeedDataExtension.class)
class SegmentsApiTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void joinAndLeave() {
        assertThat(mvc.put().uri("/api/segments/premium/members/sophie")).hasStatus(204);
        assertThat(mvc.get().uri("/api/customers/sophie")).bodyJson().extractingPath("$.segments")
            .asArray().containsExactlyInAnyOrder("premium", "beta-testers");

        assertThat(mvc.delete().uri("/api/segments/beta-testers/members/sophie")).hasStatus(204);
        assertThat(mvc.get().uri("/api/customers/sophie")).bodyJson().extractingPath("$.segments")
            .asArray().containsExactly("premium");
    }

    @Test
    void anUnknownCustomerIsNotFound() {
        assertThat(mvc.put().uri("/api/segments/premium/members/nobody")).hasStatus(404);
    }
}
