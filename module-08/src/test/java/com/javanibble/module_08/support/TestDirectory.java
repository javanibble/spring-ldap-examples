package com.javanibble.module_08.support;

import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.LogRecord;

import com.unboundid.ldap.listener.Base64PasswordEncoderOutputFormatter;
import com.unboundid.ldap.listener.InMemoryDirectoryServer;
import com.unboundid.ldap.listener.InMemoryDirectoryServerConfig;
import com.unboundid.ldap.listener.InMemoryDirectoryServerSnapshot;
import com.unboundid.ldap.listener.InMemoryListenerConfig;
import com.unboundid.ldap.listener.SaltedMessageDigestInMemoryPasswordEncoder;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.SearchScope;
import com.unboundid.ldif.LDIFReader;
import com.unboundid.util.ssl.KeyStoreKeyManager;
import com.unboundid.util.ssl.SSLUtil;
import com.unboundid.util.ssl.TrustAllTrustManager;

import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.support.LdapContextSource;

/**
 * Module 8's in-process Example Bank directory: the usual UnboundID server, plus what the configuration lessons need.
 * <ul>
 *   <li>A plain {@code ldap://} listener that also accepts StartTLS, and an {@code ldaps://} listener.</li>
 *   <li>Both present the self-signed {@code CN=localhost} certificate in {@code tls/directory-keystore.p12}; clients
 *       trust it through {@code tls/client-truststore.p12} (password {@code changeit}). Test use only.</li>
 *   <li>An access log kept in memory, so tests can count connections and spot the StartTLS request.</li>
 *   <li>{@link #reset()} restores the seed data; {@link #dropAllConnections()} simulates a network failure.</li>
 * </ul>
 */
public final class TestDirectory implements AutoCloseable {

    public static final String BASE = "dc=example,dc=bank";
    public static final String SERVICE_ACCOUNT = "cn=online-banking,ou=applications," + BASE;
    public static final String SERVICE_PASSWORD = "online-banking-secret";

    private final InMemoryDirectoryServer server;
    private final InMemoryDirectoryServerSnapshot seed;
    private final List<String> accessLog;

    private TestDirectory(InMemoryDirectoryServer server, List<String> accessLog) {
        this.server = server;
        this.seed = server.createSnapshot();
        this.accessLog = accessLog;
    }

    public static TestDirectory start() {
        try {
            var serverTls = new SSLUtil(
                new KeyStoreKeyManager(resourcePath("/tls/directory-keystore.p12").toFile(), "changeit".toCharArray(),
                    "PKCS12", "directory"),
                new TrustAllTrustManager());

            var config = new InMemoryDirectoryServerConfig(BASE);
            config.setListenerConfigs(
                InMemoryListenerConfig.createLDAPConfig("ldap", null, 0, serverTls.createSSLSocketFactory()),
                InMemoryListenerConfig.createLDAPSConfig("ldaps", null, 0, serverTls.createSSLServerSocketFactory(), null));
            config.setPasswordEncoders(new SaltedMessageDigestInMemoryPasswordEncoder("{SSHA256}",
                Base64PasswordEncoderOutputFormatter.getInstance(), MessageDigest.getInstance("SHA-256"), 8, true, true));
            List<String> accessLog = new CopyOnWriteArrayList<>();
            config.setAccessLogHandler(new Handler() {
                @Override
                public void publish(LogRecord record) {
                    accessLog.add(record.getMessage());
                }

                @Override
                public void flush() {
                }

                @Override
                public void close() {
                }
            });

            var server = new InMemoryDirectoryServer(config);
            try (InputStream ldif = TestDirectory.class.getResourceAsStream("/example-bank.ldif")) {
                server.importFromLDIF(true, new LDIFReader(ldif));
            }
            server.startListening();
            return new TestDirectory(server, accessLog);
        } catch (Exception e) {
            throw new IllegalStateException("Could not start the test directory", e);
        }
    }

    private static Path resourcePath(String resource) throws URISyntaxException {
        return Path.of(TestDirectory.class.getResource(resource).toURI());
    }

    /** {@code ldap://localhost:<port>}: plain, or upgraded with StartTLS. */
    public String url() {
        return "ldap://localhost:" + server.getListenPort("ldap");
    }

    /** {@code ldaps://localhost:<port>}: TLS from the first byte. */
    public String ldapsUrl() {
        return "ldaps://localhost:" + server.getListenPort("ldaps");
    }

    /** A plain context source with base {@code dc=example,dc=bank} that binds as the online-banking service account. */
    public LdapContextSource contextSource() {
        var contextSource = new LdapContextSource();
        contextSource.setUrl(url());
        contextSource.setBase(BASE);
        contextSource.setUserDn(SERVICE_ACCOUNT);
        contextSource.setPassword(SERVICE_PASSWORD);
        contextSource.afterPropertiesSet();
        return contextSource;
    }

    public LdapClient ldapClient() {
        return LdapClient.create(contextSource());
    }

    /** How many client connections the server has accepted since the last {@link #clearAccessLog()}. */
    public long connectionsOpened() {
        return accessLog.stream().filter((line) -> line.contains("] CONNECT ")).count();
    }


    public void clearAccessLog() {
        accessLog.clear();
    }

    /** Closes every client connection, as a firewall or a server restart would. */
    public void dropAllConnections() {
        server.closeAllConnections(true);
    }

    public void reset() {
        server.restoreSnapshot(seed);
    }

    public int count(String baseDn, String filter) {
        try {
            return server.search(baseDn, SearchScope.SUB, filter).getEntryCount();
        } catch (LDAPException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void close() {
        server.shutDown(true);
    }
}
