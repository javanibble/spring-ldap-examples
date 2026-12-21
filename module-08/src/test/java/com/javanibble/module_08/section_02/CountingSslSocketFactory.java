package com.javanibble.module_08.section_02;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicInteger;

import javax.net.ssl.SSLSocketFactory;

/**
 * Wraps an {@link SSLSocketFactory} and counts the sockets it layers TLS on top of an existing connection, which
 * is exactly what a StartTLS upgrade does.
 */
final class CountingSslSocketFactory extends SSLSocketFactory {

    private final SSLSocketFactory delegate;
    private final AtomicInteger upgrades = new AtomicInteger();

    CountingSslSocketFactory(SSLSocketFactory delegate) {
        this.delegate = delegate;
    }

    int upgrades() {
        return upgrades.get();
    }

    @Override
    public Socket createSocket(Socket socket, String host, int port, boolean autoClose) throws IOException {
        upgrades.incrementAndGet();
        return delegate.createSocket(socket, host, port, autoClose);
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
    public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort)
            throws IOException {
        return delegate.createSocket(address, port, localAddress, localPort);
    }
}
