package com.javanibble.module_15.section_04;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.ldap.health.LdapHealthIndicator;
import org.springframework.ldap.CommunicationException;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.core.support.LdapContextSource;

import com.javanibble.module_15.support.TestDirectory;

/**
 * Module 15.4 lab – production checks: a health indicator, and timeouts for a server that stops answering.
 * <ul>
 *   <li>Spring Boot's {@link LdapHealthIndicator} reads the root DSE's {@code supportedLDAPVersion}: UP with the
 *       version as a detail, DOWN with the exception when the directory is unreachable.</li>
 *   <li>Actuator shows it under {@code /actuator/health/ldap} as soon as an {@code LdapTemplate} bean exists.</li>
 *   <li>{@code com.sun.jndi.ldap.read.timeout} bounds the wait for the answer to an operation: a slow search
 *       fails after that time instead of blocking a thread for as long as the server takes.</li>
 *   <li>The bind that opens each connection is different: JNDI waits for it with the <em>connect</em> timeout. With
 *       only a read timeout, a server that accepts connections but never answers blocks the caller forever.</li>
 * </ul>
 * Set both the connect and the read timeout (Module 8.1): the JNDI defaults are to wait without limit.
 */
class HealthAndTimeoutsTest {

    @Test
    void healthIsUpWhileTheDirectoryAnswers() {
        try (var directory = TestDirectory.start()) {
            var health = new LdapHealthIndicator(new LdapTemplate(directory.contextSource())).health(true);

            assertThat(health.getStatus()).isEqualTo(Status.UP);
            assertThat(health.getDetails()).containsEntry("version", "3");
        }
    }

    @Test
    void healthIsDownWhenItStops() {
        var directory = TestDirectory.start();
        var indicator = new LdapHealthIndicator(new LdapTemplate(directory.contextSource()));

        directory.close();

        var health = indicator.health(true);
        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat((String) health.getDetails().get("error")).startsWith(CommunicationException.class.getName());
    }

    private static LdapContextSource withTimeouts(String url, String connectTimeout, String readTimeout) {
        var contextSource = new LdapContextSource();
        contextSource.setUrl(url);
        contextSource.setBase(TestDirectory.BASE);
        contextSource.setUserDn(TestDirectory.SERVICE_ACCOUNT);
        contextSource.setPassword(TestDirectory.SERVICE_PASSWORD);
        contextSource.setBaseEnvironmentProperties(Map.of(
            "com.sun.jndi.ldap.connect.timeout", connectTimeout,
            "com.sun.jndi.ldap.read.timeout", readTimeout));
        contextSource.afterPropertiesSet();
        return contextSource;
    }

    @Test
    void theReadTimeoutStopsASlowSearch() {
        try (var directory = TestDirectory.startWithSlowSearches(Duration.ofSeconds(3))) {
            var ldapClient = LdapClient.create(withTimeouts(directory.url(), "2000", "500"));

            long start = System.nanoTime();
            assertThatThrownBy(() -> ldapClient.search().name("ou=customers").single())
                .isInstanceOf(CommunicationException.class)
                .hasMessageContaining("LDAP response read timed out, timeout used: 500 ms");
            assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(2));
        }
    }

    @Test
    void theBindWaitsForTheConnectTimeoutInstead() throws IOException {
        try (var silent = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread.ofVirtual().start(() -> {
                try (Socket ignored = silent.accept()) {
                    Thread.sleep(10_000);  // accept the connection, then never answer, not even the bind
                } catch (IOException | InterruptedException e) {
                    // the test is over
                }
            });
            var ldapClient = LdapClient.create(withTimeouts("ldap://localhost:" + silent.getLocalPort(), "700", "5000"));

            assertThatThrownBy(() -> ldapClient.search().name("ou=customers").single())
                .isInstanceOf(CommunicationException.class)
                .hasMessageContaining("timeout used: 700 ms");  // JNDI waits for a bind with the CONNECT timeout
        }
    }
}
