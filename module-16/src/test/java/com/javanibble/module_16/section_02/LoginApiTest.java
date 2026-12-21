package com.javanibble.module_16.section_02;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.javanibble.customerdirectory.CustomerDirectoryApplication;
import com.javanibble.module_16.support.SeedDataExtension;

/**
 * Module 16.2 lab – login, lockout and password reset through the API (Module 9).
 * <ul>
 *   <li>{@code POST /api/login} answers 200, 401 for a wrong password or unknown user, and 423 Locked after five
 *       failures in a row.</li>
 *   <li>A password reset sets a temporary password, which works at once, and lifts the lockout.</li>
 *   <li>An empty password is a failed attempt: it never reaches the directory.</li>
 * </ul>
 * Each test uses a different customer: the failure counts live in the application, not in the directory.
 */
@SpringBootTest(classes = CustomerDirectoryApplication.class)
@AutoConfigureMockMvc
@ExtendWith(SeedDataExtension.class)
class LoginApiTest {

    @Autowired
    private MockMvcTester mvc;

    private MvcTestResult login(String username, String password) {
        return mvc.post().uri("/api/login").contentType(MediaType.APPLICATION_JSON)
            .content("{ \"username\": \"%s\", \"password\": \"%s\" }".formatted(username, password)).exchange();
    }

    @Test
    void theRightPassword() {
        assertThat(login("emma", "Emma-2026")).hasStatusOk()
            .bodyJson().extractingPath("$.outcome").isEqualTo("SUCCESS");
    }

    @Test
    void wrongPasswordsAndUnknownUsers() {
        assertThat(login("sophie", "wrong")).hasStatus(401);
        assertThat(login("nobody", "Sophie-2026")).hasStatus(401);
        assertThat(login("sophie", "")).hasStatus(401);
    }

    @Test
    void lockoutAndReset() throws Exception {
        for (int attempt = 1; attempt < 5; attempt++) {
            assertThat(login("finn", "wrong")).hasStatus(401);
        }
        assertThat(login("finn", "wrong")).hasStatus(423);
        assertThat(login("finn", "Finn-2026")).hasStatus(423);  // even the right password

        var reset = mvc.post().uri("/api/customers/finn/password-reset").exchange();
        String temporary = JsonPath.read(reset.getResponse().getContentAsString(), "$.temporaryPassword");

        assertThat(login("finn", temporary)).hasStatusOk();
        assertThat(login("finn", "Finn-2026")).hasStatus(401);  // the old password is gone
    }
}
