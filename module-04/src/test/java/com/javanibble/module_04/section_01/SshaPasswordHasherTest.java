package com.javanibble.module_04.section_01;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.AuthenticationException;
import org.springframework.ldap.support.LdapUtils;

import com.javanibble.accounts.CustomerAccounts;
import com.javanibble.accounts.SshaPasswordHasher;
import com.javanibble.module_04.support.SampleRegistrations;
import com.javanibble.module_04.support.TestDirectory;

/**
 * Module 4.1 – hashing {@code userPassword} in the application before it is written.
 * <ul>
 *   <li>Each hash has its own random salt, so equal passwords give different stored values.</li>
 *   <li>{@code matches} re-hashes the candidate with the stored salt and compares in constant time.</li>
 *   <li>The directory understands the scheme: a bind with the clear-text password succeeds against the hash.</li>
 * </ul>
 * Module 9 authenticates customers properly; here the bind only proves the stored hash is usable.
 */
class SshaPasswordHasherTest {

    private static TestDirectory directory;

    private final SshaPasswordHasher hasher = new SshaPasswordHasher();

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @BeforeEach
    void resetDirectory() {
        directory.reset();
    }

    @Test
    void equalPasswordsGetDifferentHashes() {
        var first = hasher.hash("Noah-2026!");
        var second = hasher.hash("Noah-2026!");

        assertThat(first).startsWith("{SSHA256}").isNotEqualTo(second);
        assertThat(hasher.matches("Noah-2026!", first)).isTrue();
        assertThat(hasher.matches("Noah-2026!", second)).isTrue();
    }

    @Test
    void aWrongPasswordDoesNotMatch() {
        var stored = hasher.hash("Noah-2026!");

        assertThat(hasher.matches("noah-2026!", stored)).isFalse();  // case matters
        assertThat(hasher.matches("Noah-2026!", "{SSHA}abc")).isFalse();  // another scheme
    }

    @Test
    void theDirectoryAcceptsTheHashForABind() {
        new CustomerAccounts(directory.ldapClient(), hasher).register(SampleRegistrations.noah());
        var contextSource = directory.contextSource();
        var noah = "uid=noah,c=NL,ou=customers,dc=example,dc=bank";  // a bind DN is always absolute

        var context = contextSource.getContext(noah, "Noah-2026!");
        LdapUtils.closeContext(context);

        assertThatThrownBy(() -> contextSource.getContext(noah, "wrong-password"))
            .isInstanceOf(AuthenticationException.class);
    }
}
