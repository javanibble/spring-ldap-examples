package com.javanibble.module_09.section_03;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapClient;

import com.javanibble.authentication.CustomerAuthenticator;
import com.javanibble.authentication.LoginResult;
import com.javanibble.authentication.LoginService;
import com.javanibble.authentication.SignedInCustomer;
import com.javanibble.module_09.support.TestDirectory;

/**
 * Module 9.3 lab – {@link LoginService}: online banking login with a lockout after five failures in a row.
 * <ul>
 *   <li>Each failure returns the attempts left; the fifth locks the account.</li>
 *   <li>A locked account is refused even with the right password, and no bind is attempted.</li>
 *   <li>A success resets the count; {@code unlock} is the help desk's way back in.</li>
 *   <li>Unknown usernames count down exactly like known ones, so the answers reveal nothing.</li>
 * </ul>
 * Pattern matching over the sealed {@link LoginResult} makes the compiler check that every outcome is handled.
 */
class LoginServiceTest {

    private static TestDirectory directory;
    private static CustomerAuthenticator authenticator;

    private LoginService loginService;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        var contextSource = directory.contextSource();
        authenticator = new CustomerAuthenticator(LdapClient.create(contextSource), contextSource);
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @BeforeEach
    void newLoginService() {
        loginService = new LoginService(authenticator);
    }

    private static String describe(LoginResult result) {
        return switch (result) {  // no default: add a LoginResult and this stops compiling
            case LoginResult.Success success -> "welcome " + success.customer().fullName();
            case LoginResult.Failed failed -> failed.attemptsLeft() + " attempts left";
            case LoginResult.LockedOut lockedOut -> "locked";
        };
    }

    @Test
    void theRightPasswordSignsIn() {
        assertThat(loginService.login("emma", "Emma-2026"))
            .isEqualTo(new LoginResult.Success(new SignedInCustomer("emma", "Emma de Vries", "nl")));
    }

    @Test
    void fiveFailuresLockTheAccount() {
        for (int left = 4; left >= 1; left--) {
            assertThat(describe(loginService.login("sophie", "wrong"))).isEqualTo(left + " attempts left");
        }

        assertThat(loginService.login("sophie", "wrong")).isEqualTo(new LoginResult.LockedOut());
        assertThat(loginService.isLockedOut("sophie")).isTrue();
    }

    @Test
    void aLockedAccountRefusesEvenTheRightPassword() {
        for (int i = 0; i < LoginService.MAX_ATTEMPTS; i++) {
            loginService.login("liam", "wrong");
        }

        assertThat(describe(loginService.login("liam", "Liam-2026"))).isEqualTo("locked");
    }

    @Test
    void unlockLetsTheCustomerBackIn() {
        for (int i = 0; i < LoginService.MAX_ATTEMPTS; i++) {
            loginService.login("liam", "wrong");
        }

        loginService.unlock("liam");

        assertThat(describe(loginService.login("liam", "Liam-2026"))).isEqualTo("welcome Liam Bakker");
    }

    @Test
    void aSuccessResetsTheCount() {
        loginService.login("mia", "wrong");
        loginService.login("mia", "wrong");

        loginService.login("mia", "Mia-2026");

        assertThat(loginService.login("mia", "wrong")).isEqualTo(new LoginResult.Failed(4));
    }

    @Test
    void unknownUsernamesLookLikeWrongPasswords() {
        assertThat(loginService.login("nobody", "Emma-2026")).isEqualTo(loginService.login("finn", "wrong"));
    }
}
