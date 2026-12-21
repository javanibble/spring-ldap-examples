package com.javanibble.module_09.section_04;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.AuthenticationException;
import org.springframework.ldap.core.LdapClient;

import com.javanibble.authentication.CustomerAuthenticator;
import com.javanibble.authentication.PasswordService;
import com.javanibble.module_09.support.TestDirectory;

/**
 * Module 9.4 lab – changing and resetting passwords with {@link PasswordService}.
 * <ul>
 *   <li>A change binds with the current password and writes the new one over that same connection.</li>
 *   <li>A wrong current password fails the bind, so nothing is written.</li>
 *   <li>Simple rules (length, must differ) are checked before the directory is contacted.</li>
 *   <li>A reset by the service account sets a random temporary password and returns it.</li>
 *   <li>The server stores a salted hash, never the clear text.</li>
 * </ul>
 * Password rules belong in the directory's password policy too, so every application enforces the same ones.
 */
class PasswordServiceTest {

    private static TestDirectory directory;
    private static PasswordService passwords;
    private static CustomerAuthenticator authenticator;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        var contextSource = directory.contextSource();
        var ldapClient = LdapClient.create(contextSource);
        passwords = new PasswordService(ldapClient);
        authenticator = new CustomerAuthenticator(ldapClient, contextSource);
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @AfterEach
    void resetDirectory() {
        directory.reset();
    }

    @Test
    void aChangeReplacesThePassword() {
        passwords.changePassword("emma", "Emma-2026", "correct-horse-battery");

        assertThat(authenticator.checkPassword("emma", "correct-horse-battery")).isTrue();
        assertThat(authenticator.checkPassword("emma", "Emma-2026")).isFalse();
    }

    @Test
    void theServerStoresAHash() throws Exception {
        passwords.changePassword("emma", "Emma-2026", "correct-horse-battery");

        var stored = directory.server().getEntry("uid=emma,c=NL,ou=customers,dc=example,dc=bank")
            .getAttributeValue("userPassword");
        assertThat(stored).startsWith("{SSHA256}").doesNotContain("correct-horse-battery");
    }

    @Test
    void aWrongCurrentPasswordChangesNothing() {
        assertThatThrownBy(() -> passwords.changePassword("emma", "wrong", "correct-horse-battery"))
            .isInstanceOf(AuthenticationException.class);

        assertThat(authenticator.checkPassword("emma", "Emma-2026")).isTrue();
    }

    @Test
    void weakPasswordsAreRefusedBeforeAnyBind() {
        assertThatIllegalArgumentException()
            .isThrownBy(() -> passwords.changePassword("emma", "Emma-2026", "short"))
            .withMessage("The new password needs at least 10 characters");
        assertThatIllegalArgumentException()
            .isThrownBy(() -> passwords.changePassword("emma", "Emma-2026-x", "Emma-2026-x"))
            .withMessage("The new password must differ from the current one");
    }

    @Test
    void aResetSetsATemporaryPassword() {
        var temporary = passwords.resetPassword("lucas");

        assertThat(temporary).hasSize(16).doesNotContain("0", "O", "1", "l", "I");  // nothing to misread
        assertThat(authenticator.checkPassword("lucas", temporary)).isTrue();
        assertThat(authenticator.checkPassword("lucas", "Lucas-2026")).isFalse();
    }
}
