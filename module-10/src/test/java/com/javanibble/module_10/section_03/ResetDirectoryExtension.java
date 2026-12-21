package com.javanibble.module_10.section_03;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import com.javanibble.module_10.support.TestDirectory;

/**
 * Restores the seed data after every test: register it with {@code @RegisterExtension} next to the directory.
 */
final class ResetDirectoryExtension implements AfterEachCallback {

    private final TestDirectory directory;

    ResetDirectoryExtension(TestDirectory directory) {
        this.directory = directory;
    }

    @Override
    public void afterEach(ExtensionContext context) {
        directory.reset();
    }
}
