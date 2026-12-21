package com.javanibble.connectivity;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.util.Objects;

import javax.net.SocketFactory;
import javax.net.ssl.SSLSocketFactory;

/**
 * The socket factory JNDI uses for {@code ldaps://} connections, named in the {@code java.naming.ldap.factory.socket}
 * environment property (Module 8.2).
 * <p>
 * JNDI does not accept a factory instance, only a class name, and calls the class's static {@code getDefault()}.
 * So the configured factory has to live in a static field: call {@link #use(SSLSocketFactory)} once at start-up.
 * Spring Boot hides the same trick behind {@code spring.ldap.ssl.bundle}.
 */
public final class LdapsSocketFactory extends SSLSocketFactory {

    private static volatile SSLSocketFactory delegate = (SSLSocketFactory) SSLSocketFactory.getDefault();

    public static void use(SSLSocketFactory factory) {
        delegate = Objects.requireNonNull(factory, "factory");
    }

    /** Called by JNDI through reflection. */
    public static SocketFactory getDefault() {
        return new LdapsSocketFactory();
    }

    @Override
    public String[] getDefaultCipherSuites() {
        return delegate.getDefaultCipherSuites();
    }

    @Override
    public String[] getSupportedCipherSuites() {
        return delegate.getSupportedCipherSuites();
    }

    @Override
    public Socket createSocket() throws IOException {
        return delegate.createSocket();
    }

    @Override
    public Socket createSocket(Socket socket, String host, int port, boolean autoClose) throws IOException {
        return delegate.createSocket(socket, host, port, autoClose);
    }

    @Override
    public Socket createSocket(String host, int port) throws IOException {
        return delegate.createSocket(host, port);
    }

    @Override
    public Socket createSocket(String host, int port, InetAddress localHost, int localPort) throws IOException {
        return delegate.createSocket(host, port, localHost, localPort);
    }

    @Override
    public Socket createSocket(InetAddress host, int port) throws IOException {
        return delegate.createSocket(host, port);
    }

    @Override
    public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort) throws IOException {
        return delegate.createSocket(address, port, localAddress, localPort);
    }
}
