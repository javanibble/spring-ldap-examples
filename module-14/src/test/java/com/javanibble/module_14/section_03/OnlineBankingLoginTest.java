package com.javanibble.module_14.section_03;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.javanibble.banking.BankingApplication;

/**
 * Module 14.3 lab – the online banking form login, end to end against Boot's embedded directory.
 * <ul>
 *   <li>{@code formLogin().user(..).password(..)} posts to {@code /login} with a CSRF token, like the browser.</li>
 *   <li>The right password authenticates and carries the roles from the customer's groups.</li>
 *   <li>A wrong password and an unknown username both redirect to {@code /login?error}.</li>
 *   <li>The session from a real login reaches the dashboard, with the name read from the directory.</li>
 * </ul>
 * These tests run the real {@code AuthenticationManager}; Module 14.4 shows {@code @WithMockUser} for the cases where
 * the login itself is not what you test.
 */
@SpringBootTest(classes = BankingApplication.class)
@AutoConfigureMockMvc
class OnlineBankingLoginTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void theRightPasswordSignsIn() {
        assertThat(mvc.perform(formLogin().user("emma").password("Emma-2026")))
            .matches(authenticated().withUsername("emma").withRoles("PREMIUM"))
            .hasRedirectedUrl("/");
    }

    @Test
    void wrongPasswordsAndUnknownUsersAreTreatedAlike() {
        assertThat(mvc.perform(formLogin().user("emma").password("wrong")))
            .matches(unauthenticated())
            .hasRedirectedUrl("/login?error");
        assertThat(mvc.perform(formLogin().user("nobody").password("Emma-2026")))
            .matches(unauthenticated())
            .hasRedirectedUrl("/login?error");
    }

    @Test
    void theDashboardNeedsALogin() {
        assertThat(mvc.get().uri("/dashboard")).hasStatus3xxRedirection().hasRedirectedUrl("/login");
    }

    @Test
    void premiumCustomersSeeTheExtraSection() {
        var login = mvc.perform(formLogin().user("lucas").password("Lucas-2026"));
        var session = (MockHttpSession) login.getMvcResult().getRequest().getSession(false);

        assertThat(mvc.get().uri("/dashboard").session(session))
            .hasStatusOk()
            .bodyJson().isLenientlyEqualTo("""
                {
                  "greeting": "Hello, Lucas Schmidt",
                  "sections": ["accounts", "payments", "premium-offers", "beta-features"]
                }
                """);
    }
}
