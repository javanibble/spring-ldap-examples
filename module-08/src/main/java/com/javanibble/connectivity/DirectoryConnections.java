package com.javanibble.connectivity;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import javax.net.ssl.SSLSocketFactory;

import org.springframework.ldap.core.ContextSource;
import org.springframework.ldap.core.support.DefaultTlsDirContextAuthenticationStrategy;
import org.springframework.ldap.core.support.LdapContextSource;
import org.springframework.ldap.pool2.factory.PoolConfig;
import org.springframework.ldap.pool2.factory.PooledContextSource;
import org.springframework.ldap.pool2.validation.DefaultDirContextValidator;

/**
 * Builds the context sources the online banking app needs in production: fail-over, timeouts, TLS and pooling
 * (Module 8).
 * <p>
 * Each factory method sets the properties a real deployment needs and nothing else, so the differences between them
 * are easy to read. Every context source binds as the {@code cn=online-banking} service account; authenticating
 * customers is a separate concern (Module 9) that must never go through a pool.
 */
public final class DirectoryConnections {

    /** JNDI's connect and read timeouts, in milliseconds, as strings. */
    public static final String CONNECT_TIMEOUT = "com.sun.jndi.ldap.connect.timeout";
    public static final String READ_TIMEOUT = "com.sun.jndi.ldap.read.timeout";
    public static final String SOCKET_FACTORY = "java.naming.ldap.factory.socket";

    private DirectoryConnections() {
    }

    /** A plain context source; with several URLs, JNDI tries them in order until one connects. */
    public static LdapContextSource serviceAccount(List<String> urls, String base, String userDn, String password,
                                                   Duration timeout) {
        var contextSource = new LdapContextSource();
        contextSource.setUrls(urls.toArray(String[]::new));
        contextSource.setBase(base);
        contextSource.setUserDn(userDn);
        contextSource.setPassword(password);
        contextSource.setBaseEnvironmentProperties(Map.of(
            CONNECT_TIMEOUT, String.valueOf(timeout.toMillis()),
            READ_TIMEOUT, String.valueOf(timeout.toMillis())));
        contextSource.afterPropertiesSet();
        return contextSource;
    }

    /** Connects on the plain port, then upgrades to TLS with StartTLS <em>before</em> sending the bind password. */
    public static LdapContextSource startTls(String url, String base, String userDn, String password,
                                             SSLSocketFactory trustedFactory) {
        var tls = new DefaultTlsDirContextAuthenticationStrategy();
        tls.setSslSocketFactory(trustedFactory);
        tls.setShutdownTlsGracefully(true);

        var contextSource = new LdapContextSource();
        contextSource.setUrl(url);
        contextSource.setBase(base);
        contextSource.setUserDn(userDn);
        contextSource.setPassword(password);
        contextSource.setAuthenticationStrategy(tls);
        contextSource.setPooled(false);  // JNDI's own pooling cannot pool connections that were upgraded to TLS
        contextSource.afterPropertiesSet();
        return contextSource;
    }

    /** TLS from the first byte on the {@code ldaps://} port, through {@link LdapsSocketFactory}. */
    public static LdapContextSource ldaps(String ldapsUrl, String base, String userDn, String password,
                                          SSLSocketFactory trustedFactory) {
        LdapsSocketFactory.use(trustedFactory);
        var contextSource = new LdapContextSource();
        contextSource.setUrl(ldapsUrl);
        contextSource.setBase(base);
        contextSource.setUserDn(userDn);
        contextSource.setPassword(password);
        contextSource.setBaseEnvironmentProperties(Map.of(SOCKET_FACTORY, LdapsSocketFactory.class.getName()));
        contextSource.afterPropertiesSet();
        return contextSource;
    }

    /** A Commons Pool 2 pool of connections around the target, validated on borrow. */
    public static PooledContextSource pooled(ContextSource target, int maxConnections) {
        var config = new PoolConfig();
        config.setMaxTotal(maxConnections);
        config.setMaxTotalPerKey(maxConnections);  // read-only and read-write connections are pooled separately
        config.setMaxIdlePerKey(maxConnections);
        config.setTestOnBorrow(true);              // check a connection before handing it out
        config.setTestWhileIdle(true);
        config.setTimeBetweenEvictionRunsMillis(Duration.ofMinutes(1).toMillis());

        var pool = new PooledContextSource(config);
        pool.setContextSource(target);
        pool.setDirContextValidator(new DefaultDirContextValidator());  // a one-entry search on the root DSE
        return pool;
    }
}
