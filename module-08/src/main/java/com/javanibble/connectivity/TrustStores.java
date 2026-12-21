package com.javanibble.connectivity;

import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Objects;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;

/**
 * Builds an {@link SSLSocketFactory} that trusts the certificates in a PKCS#12 trust store (Module 8.2).
 * <p>
 * The directory's certificate is usually issued by an internal CA that the JDK does not trust. Rather than changing
 * the JDK's global trust store, the application loads its own and hands the factory to Spring LDAP.
 */
public final class TrustStores {

    private TrustStores() {
    }

    public static SSLSocketFactory sslSocketFactory(InputStream trustStore, char[] password) {
        Objects.requireNonNull(trustStore, "trustStore");
        try {
            KeyStore keyStore = KeyStore.getInstance("PKCS12");
            keyStore.load(trustStore, password);
            TrustManagerFactory trustManagers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            trustManagers.init(keyStore);
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, trustManagers.getTrustManagers(), null);
            return context.getSocketFactory();
        } catch (IOException | GeneralSecurityException e) {
            throw new IllegalStateException("Could not load the trust store", e);
        }
    }
}
