package com.javanibble.module_14.section_04;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.javanibble.banking.BankingApplication;

/**
 * Module 14.4 lab – testing authorization with {@code @WithMockUser}, without a directory login.
 * <ul>
 *   <li>{@code @WithMockUser(username, roles)} puts a ready-made authentication in the security context: no form,
 *       no bind, no group search.</li>
 *   <li>Use it to test what each role may see; test the LDAP login itself once, as in Module 14.3.</li>
 *   <li>{@code /premium/**} needs {@code ROLE_PREMIUM}: other customers get 403 Forbidden.</li>
 * </ul>
 * The principal is a plain {@code User}, not an {@code InetOrgPerson}: code that reads directory attributes from it
 * needs the real login.
 */
@SpringBootTest(classes = BankingApplication.class)
@AutoConfigureMockMvc
class DashboardAuthorizationTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    @WithMockUser(username = "finn")
    void aCustomerWithoutGroupsSeesTheBasics() {
        assertThat(mvc.get().uri("/dashboard"))
            .hasStatusOk()
            .bodyJson().isLenientlyEqualTo("""
                { "greeting": "Hello, finn", "sections": ["accounts", "payments"] }
                """);
    }

    @Test
    @WithMockUser(username = "emma", roles = "PREMIUM")
    void premiumCustomersMayOpenTheOffers() {
        assertThat(mvc.get().uri("/premium/offers")).hasStatusOk();
    }

    @Test
    @WithMockUser(username = "sophie", roles = "BETA-TESTERS")
    void otherCustomersMayNot() {
        assertThat(mvc.get().uri("/premium/offers")).hasStatus(403);
    }

    @Test
    void theWelcomePageIsPublic() {
        assertThat(mvc.get().uri("/")).hasStatusOk().hasBodyTextEqualTo("Welcome to Example Bank online banking");
    }
}
