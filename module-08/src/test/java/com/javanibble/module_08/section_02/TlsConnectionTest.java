package com.javanibble.module_08.section_02;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.cert.CertPathBuilderException;

import javax.net.ssl.SSLSocketFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.UncategorizedLdapException;
import org.springframework.ldap.core.LdapClient;

import com.javanibble.connectivity.DirectoryConnections;
import com.javanibble.connectivity.TrustStores;
import com.javanibble.module_08.support.TestDirectory;

/**
 * Module 8.2 lab – encrypting the connection: StartTLS on the plain port, or LDAPS on its own port.
 * <ul>
 *   <li>{@code DefaultTlsDirContextAuthenticationStrategy} sends the StartTLS request and upgrades the connection
 *       before the bind, so the service account's password is never sent in clear text.</li>
 *   <li>{@code ldaps://} is TLS from the first byte; JNDI needs a socket factory class name for a custom trust store.</li>
 *   <li>The client must trust the server's certificate: with only the JDK's default trust store the handshake fails.</li>
 *   <li>Turn JNDI's native pooling off with StartTLS: it cannot pool upgraded connections.</li>
 * </ul>
 * Without TLS, the bind password crosses the network in clear text: never use plain {@code ldap://} in production.
 */
class TlsConnectionTest {

    private static TestDirectory directory;
    private static SSLSocketFactory trusted;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        trusted = TrustStores.sslSocketFactory(
            TlsConnectionTest.class.getResourceAsStream("/tls/client-truststore.p12"), "changeit".toCharArray());
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void startTlsUpgradesThePlainPort() {
        var counting = new CountingSslSocketFactory(trusted);
        var contextSource = DirectoryConnections.startTls(directory.url(), TestDirectory.BASE,
            TestDirectory.SERVICE_ACCOUNT, TestDirectory.SERVICE_PASSWORD, counting);

        var emma = LdapClient.create(contextSource).search().name("uid=emma,c=NL,ou=customers").single();

        assertThat(emma.getStringAttribute("cn")).isEqualTo("Emma de Vries");
        assertThat(counting.upgrades()).isEqualTo(1);  // the plain connection was wrapped in TLS once
        assertThat(contextSource.isPooled()).isFalse();
    }

    @Test
    void ldapsIsTlsFromTheFirstByte() {
        var contextSource = DirectoryConnections.ldaps(directory.ldapsUrl(), TestDirectory.BASE,
            TestDirectory.SERVICE_ACCOUNT, TestDirectory.SERVICE_PASSWORD, trusted);

        var lucas = LdapClient.create(contextSource).search().name("uid=lucas,c=DE,ou=customers").single();

        assertThat(lucas.getStringAttribute("cn")).isEqualTo("Lucas Schmidt");
        assertThat(contextSource.getUrls()).containsExactly(directory.ldapsUrl());
    }

    @Test
    void anUntrustedCertificateFailsTheHandshake() {
        var contextSource = DirectoryConnections.startTls(directory.url(), TestDirectory.BASE,
            TestDirectory.SERVICE_ACCOUNT, TestDirectory.SERVICE_PASSWORD,
            (SSLSocketFactory) SSLSocketFactory.getDefault());  // the JDK's trust store does not know our test CA

        assertThatThrownBy(() -> LdapClient.create(contextSource).search().name("ou=customers").single())
            .isInstanceOf(UncategorizedLdapException.class)
            .hasMessage("Failed to negotiate TLS session")
            .hasRootCauseInstanceOf(CertPathBuilderException.class);  // "PKIX path building failed"
    }
}
