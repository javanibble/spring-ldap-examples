package com.javanibble.module_03.section_03;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ldap.support.LdapEncoder;

import com.javanibble.login.SafeLoginLookup;
import com.javanibble.login.UnsafeLoginLookup;
import com.javanibble.module_03.support.TestDirectory;

/**
 * Module 3.3 lab – LDAP injection: what string concatenation lets an attacker do, and how escaping stops it.
 * <ul>
 *   <li>{@code *)(uid=*} closes the {@code uid} condition and opens a new one: the unsafe lookup matches everyone.</li>
 *   <li>The query builder and {@code filter("..{0}..", value)} escape {@code * ( ) \} and NUL in values.</li>
 *   <li>{@link LdapEncoder#filterEncode} is the escaping function they use, for the rare hand-built filter.</li>
 *   <li>Since 4.2 attribute names are validated too: {@code where("uid)(cn")} throws before anything is sent.</li>
 * </ul>
 * Rule: user input goes into a filter only as a value, through the builder or a placeholder. Never concatenate.
 */
class LdapInjectionTest {

    private static TestDirectory directory;
    private static UnsafeLoginLookup unsafe;
    private static SafeLoginLookup safe;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        unsafe = new UnsafeLoginLookup(directory.ldapClient());
        safe = new SafeLoginLookup(directory.ldapClient());
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void bothLookupsFindAnHonestUsername() {
        assertThat(unsafe.matchingUsernames("emma")).containsExactly("emma");
        assertThat(safe.matchingUsernames("emma")).containsExactly("emma");
    }

    @Test
    void theUnsafeLookupMatchesEveryCustomerForAStar() {
        // the filter becomes (&(objectClass=inetOrgPerson)(uid=*)(uid=*))
        assertThat(unsafe.matchingUsernames("*)(uid=*")).hasSize(6);
        assertThat(unsafe.matchingUsernames("*")).hasSize(6);  // even a lone star is a wildcard here
    }

    @ParameterizedTest
    @ValueSource(strings = {"*", "*)(uid=*", "emma)(|(uid=*", "e*"})
    void theSafeLookupSearchesForTheTextLiterally(String loginName) {
        assertThat(safe.matchingUsernames(loginName)).isEmpty();
        assertThat(safe.matchingUsernamesWithTemplate(loginName)).isEmpty();
    }

    @Test
    void escapingIsVisibleInTheEncodedFilter() {
        var filter = query().where("uid").is("*)(uid=*").filter().encode();

        assertThat(filter).isEqualTo("(uid=\\2a\\29\\28uid=\\2a)");  // each special character as \xx
        assertThat(LdapEncoder.filterEncode("*)(uid=*")).isEqualTo("\\2a\\29\\28uid=\\2a");
    }

    @Test
    void placeholdersAreEscapedToo() {
        var filter = query().filter("(&(uid={0})(mail={1}))", "*", "a\\b").filter().encode();

        assertThat(filter).isEqualTo("(&(uid=\\2a)(mail=a\\5cb))");
    }

    @Test
    void attributeNamesAreValidatedSince42() {
        assertThatThrownBy(() -> safe.usernamesWhere("uid)(cn", "x"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("'uid)(cn' is not a valid attribute description");
        assertThat(safe.usernamesWhere("mail", "mia@example.de")).containsExactly("mia");  // valid names still work
    }
}
