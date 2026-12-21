package com.javanibble.module_11.support;

import java.io.InputStream;
import java.security.MessageDigest;

import com.unboundid.ldap.listener.Base64PasswordEncoderOutputFormatter;
import com.unboundid.ldap.listener.InMemoryDirectoryServer;
import com.unboundid.ldap.listener.InMemoryDirectoryServerConfig;
import com.unboundid.ldap.listener.InMemoryDirectoryServerSnapshot;
import com.unboundid.ldap.listener.InMemoryListenerConfig;
import com.unboundid.ldap.listener.SaltedMessageDigestInMemoryPasswordEncoder;
import com.unboundid.ldap.sdk.Attribute;
import com.unboundid.ldap.sdk.Entry;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.SearchScope;
import com.unboundid.ldif.LDIFReader;

import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.support.LdapContextSource;

/**
 * An in-process Example Bank directory for tests: an UnboundID {@link InMemoryDirectoryServer} on a free loopback
 * port, seeded from {@code example-bank.ldif} on the test classpath.
 * <p>
 * Passwords written to {@code userPassword} are hashed to {@code {SSHA256}}, the way OpenLDAP stores them, and
 * {@link #reset()} restores the seed data in microseconds, so each test can start from a known tree. Start one per
 * test class in {@code @BeforeAll} and {@link #close()} it in {@code @AfterAll}.
 * <p>
 * For Module 11 the server answers at most {@value #MAX_SIZE_LIMIT} entries per search, like most production servers
 * (OpenLDAP's default {@code olcSizeLimit} is 500), and {@link #addGeneratedCustomers} fills a country branch.
 */
public final class TestDirectory implements AutoCloseable {

    public static final String BASE = "dc=example,dc=bank";
    public static final String SERVICE_ACCOUNT = "cn=online-banking,ou=applications," + BASE;
    public static final String SERVICE_PASSWORD = "online-banking-secret";
    public static final int MAX_SIZE_LIMIT = 1000;

    private static final String[] SURNAMES = {
        "de Jong", "Jansen", "de Vries", "van den Berg", "Bakker", "Visser", "Smit", "Meijer", "de Boer", "Mulder"
    };

    private final InMemoryDirectoryServer server;
    private final InMemoryDirectoryServerSnapshot seed;

    private TestDirectory(InMemoryDirectoryServer server) {
        this.server = server;
        this.seed = server.createSnapshot();
    }

    /** A directory seeded from {@code example-bank.ldif}. */
    public static TestDirectory start() {
        return start("/example-bank.ldif");
    }

    /** A directory seeded from the given classpath LDIF file. */
    public static TestDirectory start(String ldifResource) {
        try {
            var config = new InMemoryDirectoryServerConfig(BASE);
            config.setListenerConfigs(InMemoryListenerConfig.createLDAPConfig("ldap", 0));
            config.setMaxSizeLimit(MAX_SIZE_LIMIT);  // a server-side limit no client setting can raise
            config.setPasswordEncoders(new SaltedMessageDigestInMemoryPasswordEncoder("{SSHA256}",
                Base64PasswordEncoderOutputFormatter.getInstance(), MessageDigest.getInstance("SHA-256"), 8, true, true));
            var server = new InMemoryDirectoryServer(config);
            try (InputStream ldif = TestDirectory.class.getResourceAsStream(ldifResource)) {
                if (ldif == null) {
                    throw new IllegalArgumentException("No LDIF on the classpath: " + ldifResource);
                }
                server.importFromLDIF(true, new LDIFReader(ldif));
            }
            server.startListening();
            return new TestDirectory(server);
        } catch (Exception e) {
            throw new IllegalStateException("Could not start the test directory", e);
        }
    }

    /** {@code ldap://localhost:<port>}. */
    public String url() {
        return "ldap://localhost:" + server.getListenPort();
    }

    /** A context source with base {@code dc=example,dc=bank} that binds as the online-banking service account. */
    public LdapContextSource contextSource() {
        var contextSource = new LdapContextSource();
        contextSource.setUrl(url());
        contextSource.setBase(BASE);
        contextSource.setUserDn(SERVICE_ACCOUNT);
        contextSource.setPassword(SERVICE_PASSWORD);
        contextSource.afterPropertiesSet();
        return contextSource;
    }

    /** An {@link LdapClient} over {@link #contextSource()}. */
    public LdapClient ldapClient() {
        return LdapClient.create(contextSource());
    }

    /** The raw UnboundID server, for checks that bypass Spring LDAP. */
    public InMemoryDirectoryServer server() {
        return server;
    }

    /**
     * Adds {@code count} generated customers {@code <country>-00001}, {@code <country>-00002}, ... to the country
     * branch, with ten common Dutch surnames in turn. They have no password: hashing 10,000 would be slow.
     */
    public void addGeneratedCustomers(String country, int count) {
        try {
            for (int i = 1; i <= count; i++) {
                var username = "%s-%05d".formatted(country.toLowerCase(), i);
                var surname = SURNAMES[i % SURNAMES.length];
                server.add(new Entry("uid=" + username + ",c=" + country + ",ou=customers," + BASE,
                    new Attribute("objectClass", "top", "person", "organizationalPerson", "inetOrgPerson"),
                    new Attribute("uid", username),
                    new Attribute("givenName", "Customer"),
                    new Attribute("sn", surname),
                    new Attribute("cn", "Customer " + surname),
                    new Attribute("mail", username + "@example.bank")));
            }
        } catch (LDAPException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Puts the seed data back, undoing everything the last test wrote. */
    public void reset() {
        server.restoreSnapshot(seed);
    }

    /** How many entries match the filter under the given DN (relative to nothing: pass a full DN). */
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
