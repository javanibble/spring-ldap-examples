package com.javanibble.module_03.section_03;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.query.LdapQueryBuilder;

import com.javanibble.login.UnsafeLoginLookup;
import com.javanibble.module_03.support.TestDirectory;

/**
 * Module 3.3 – every test here FAILS on purpose. Read each failure message.
 * <pre>mvn test -pl module-03 -Dtest=InjectionFailuresDemoTest -DexcludedGroups=none</pre>
 * These are the security tests the unsafe lookup should have had. Each one fails, and the message shows what an
 * attacker gets back.
 */
@Tag("expected-failure-tests")
class InjectionFailuresDemoTest {

    private static TestDirectory directory;
    private static UnsafeLoginLookup unsafe;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        unsafe = new UnsafeLoginLookup(directory.ldapClient());
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void anInjectedLoginNameShouldMatchNobody() {
        // Expecting empty but was: ["finn", "lucas", "mia", "emma", "liam", "sophie"]
        assertThat(unsafe.matchingUsernames("*)(uid=*")).isEmpty();
    }

    @Test
    void aBrokenFilterShouldBeHarmless() {
        // Expecting code not to raise a throwable but caught
        //   "org.springframework.ldap.InvalidSearchFilterException: Missing 'equals'" – the input broke the syntax
        assertThatNoException().isThrownBy(() -> unsafe.matchingUsernames("emma)("));
    }

    @Test
    void anInvalidAttributeNameShouldBeAccepted() {
        // java.lang.IllegalArgumentException: 'uid)(cn' is not a valid attribute description – this one is
        // Spring LDAP protecting you: since 4.2 the builder refuses it before anything reaches the server
        LdapQueryBuilder.query().where("uid)(cn").is("x");
    }
}
