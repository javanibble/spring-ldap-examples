package com.javanibble.module_16.support;

import java.util.Map;
import java.util.WeakHashMap;

import com.unboundid.ldap.listener.InMemoryDirectoryServer;
import com.unboundid.ldap.listener.InMemoryDirectoryServerSnapshot;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.test.context.junit.jupiter.SpringExtension;

/**
 * Restores Spring Boot's embedded directory to the seed data after every test. The first time it sees a server it
 * takes a snapshot; after each test it restores that snapshot, so tests sharing a cached Spring context cannot see
 * each other's writes. Register it with {@code @ExtendWith(SeedDataExtension.class)} on a {@code @SpringBootTest}.
 */
public final class SeedDataExtension implements BeforeEachCallback, AfterEachCallback {

    private static final Map<InMemoryDirectoryServer, InMemoryDirectoryServerSnapshot> SEEDS = new WeakHashMap<>();

    private static InMemoryDirectoryServer serverOf(ExtensionContext context) {
        return SpringExtension.getApplicationContext(context).getBean(InMemoryDirectoryServer.class);
    }

    @Override
    public void beforeEach(ExtensionContext context) {
        var server = serverOf(context);
        synchronized (SEEDS) {
            SEEDS.computeIfAbsent(server, InMemoryDirectoryServer::createSnapshot);
        }
    }

    @Override
    public void afterEach(ExtensionContext context) {
        var server = serverOf(context);
        synchronized (SEEDS) {
            server.restoreSnapshot(SEEDS.get(server));
        }
    }
}
