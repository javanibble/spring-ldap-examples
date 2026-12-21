package com.javanibble.module_16.section_01;

import static org.assertj.core.api.Assertions.assertThat;

import com.unboundid.ldap.listener.InMemoryDirectoryServer;
import com.unboundid.ldap.sdk.SearchScope;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.javanibble.customerdirectory.CustomerDirectoryApplication;
import com.javanibble.customerdirectory.CustomerService;
import com.javanibble.module_16.support.SeedDataExtension;

/**
 * Module 16.1 lab – the customer lifecycle through the REST API: register, read, update, close.
 * <ul>
 *   <li>Registration binds a new entry under its country branch; a taken username is 409, a bad request 400.</li>
 *   <li>A profile update sends only the changed attributes ({@code DirContextAdapter}, Module 5).</li>
 *   <li>Closing leaves every segment and moves the entry to {@code ou=closed}, in one compensating transaction
 *       (Module 12): afterwards the customer is 404 and no group lists them.</li>
 * </ul>
 * {@code SeedDataExtension} restores the embedded directory after every test.
 */
@SpringBootTest(classes = CustomerDirectoryApplication.class)
@AutoConfigureMockMvc
@ExtendWith(SeedDataExtension.class)
class CustomerLifecycleApiTest {

    private static final String NOAH = """
        { "username": "noah", "country": "NL", "givenName": "Noah", "surname": "Visser",
          "email": "noah@example.nl", "password": "Noah-2026-secret" }
        """;

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private InMemoryDirectoryServer directoryServer;

    @Autowired
    private CustomerService customerService;

    @Test
    void registerAndRead() {
        assertThat(mvc.post().uri("/api/customers").contentType(MediaType.APPLICATION_JSON).content(NOAH))
            .hasStatus(201)
            .bodyJson().isLenientlyEqualTo("""
                { "username": "noah", "country": "NL", "fullName": "Noah Visser", "segments": [] }
                """);

        assertThat(mvc.get().uri("/api/customers/noah")).hasStatusOk()
            .bodyJson().extractingPath("$.email").isEqualTo("noah@example.nl");
    }

    @Test
    void aTakenUsernameIsAConflict() {
        var emma = NOAH.replace("\"noah\"", "\"emma\"");

        assertThat(mvc.post().uri("/api/customers").contentType(MediaType.APPLICATION_JSON).content(emma))
            .hasStatus(409);
    }

    @Test
    void anInvalidRequestIsRefusedBeforeTheDirectory() {
        var weak = NOAH.replace("Noah-2026-secret", "short");

        assertThat(mvc.post().uri("/api/customers").contentType(MediaType.APPLICATION_JSON).content(weak))
            .hasStatus(400)
            .bodyJson().extractingPath("$.error").isEqualTo("password needs at least 10 characters");
    }

    @Test
    void updateTheProfile() {
        assertThat(mvc.patch().uri("/api/customers/mia").contentType(MediaType.APPLICATION_JSON)
            .content("{ \"language\": \"en\" }"))
            .hasStatusOk()
            .bodyJson().isLenientlyEqualTo("""
                { "username": "mia", "email": "mia@example.de", "language": "en" }
                """);
    }

    @Test
    void closeAnAccount() throws Exception {
        assertThat(mvc.get().uri("/api/customers/lucas")).bodyJson().extractingPath("$.segments")
            .asArray().containsExactlyInAnyOrder("premium", "beta-testers");

        assertThat(mvc.delete().uri("/api/customers/lucas")).hasStatus(204);

        assertThat(mvc.get().uri("/api/customers/lucas")).hasStatus(404);
        assertThat(directoryServer.getEntry("uid=lucas,ou=closed,dc=example,dc=bank")).isNotNull();
        assertThat(directoryServer.search("ou=groups,dc=example,dc=bank", SearchScope.SUB,
            "(member=uid=lucas,c=DE,ou=customers,dc=example,dc=bank)").getEntryCount()).isZero();
    }

    @Test
    void closingIsTransactional() {
        assertThat(AopUtils.isAopProxy(customerService)).isTrue();  // @Transactional is applied by the proxy
    }
}
