package com.javanibble.module_10.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;

/**
 * Finds a free loopback port. {@code EmbeddedLdapServer} and {@code TestContextSourceFactoryBean} need the port up
 * front: they can listen on port 0, but they do not tell you which port they got.
 */
public final class FreePort {

    private FreePort() {
    }

    /** A port that was free a moment ago; a small race, acceptable in tests. */
    public static int find() {
        try (var socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
