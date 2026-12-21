package com.javanibble.module_09.section_01;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import javax.naming.NamingException;
import javax.naming.directory.DirContext;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.ldap.AuthenticationException;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.LdapEntryIdentification;
import org.springframework.ldap.support.LdapUtils;

import com.javanibble.module_09.support.TestDirectory;

/**
 * Module 9.1 lab – search-then-bind with {@code ldapClient.authenticate()}.
 * <ul>
 *   <li>{@code authenticate().query(..)} finds the entry with the service account; {@code password(..)} is then used
 *       to bind as that entry. The bind <em>is</em> the password check: the password is never read or compared.</li>
 *   <li>{@code execute()} returns nothing on success and throws {@code AuthenticationException} for a wrong password.</li>
 *   <li>An unknown username is not an {@code AuthenticationException} but {@code EmptyResultDataAccessException}.</li>
 *   <li>The query must match exactly one entry; two matches throw {@code IncorrectResultSizeDataAccessException}.</li>
 *   <li>{@code execute(AuthenticatedLdapEntryContextMapper)} hands you the connection bound as the customer.</li>
 * </ul>
 * Catch both exceptions and answer the same way, or the login page tells attackers which usernames exist.
 */
class AuthenticateTest {

    private static TestDirectory directory;
    private static LdapClient ldapClient;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        ldapClient = directory.ldapClient();
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    private static String principalOf(DirContext context) {
        try {
            return (String) context.getEnvironment().get(DirContext.SECURITY_PRINCIPAL);
        } catch (NamingException e) {
            throw LdapUtils.convertLdapException(e);  // the mapper may not throw checked exceptions
        }
    }

    @Test
    void theRightPasswordBinds() {
        assertThatNoException().isThrownBy(() -> ldapClient.authenticate()
            .query(query().base("ou=customers").where("uid").is("emma"))
            .password("Emma-2026")
            .execute());
    }

    @Test
    void aWrongPasswordIsAnAuthenticationException() {
        assertThatThrownBy(() -> ldapClient.authenticate()
            .query(query().base("ou=customers").where("uid").is("emma"))
            .password("emma-2026")  // passwords are case-sensitive
            .execute())
            .isInstanceOf(AuthenticationException.class)
            .hasMessageContaining("error code 49");  // 49 = invalidCredentials
    }

    @Test
    void anUnknownUsernameIsAnEmptyResult() {
        assertThatThrownBy(() -> ldapClient.authenticate()
            .query(query().base("ou=customers").where("uid").is("nobody"))
            .password("whatever")
            .execute())
            .isInstanceOf(EmptyResultDataAccessException.class);  // the Javadoc says AuthenticationException: it is not
    }

    @Test
    void theQueryMustFindExactlyOneEntry() {
        assertThatThrownBy(() -> ldapClient.authenticate()
            .query(query().base("ou=customers").where("preferredLanguage").is("nl"))  // emma and sophie
            .password("Emma-2026")
            .execute())
            .isInstanceOf(IncorrectResultSizeDataAccessException.class);
    }

    @Test
    void anEntryWithoutAPasswordCannotLogIn() {
        assertThatThrownBy(() -> ldapClient.authenticate()
            .query(query().base("ou=closed").where("uid").is("olivia"))
            .password("anything")
            .execute())
            .isInstanceOf(AuthenticationException.class);
    }

    @Test
    void theMapperRunsOnTheCustomersOwnConnection() {
        String boundAs = ldapClient.authenticate()
            .query(query().base("ou=customers").where("uid").is("lucas"))
            .password("Lucas-2026")
            .execute((DirContext context, LdapEntryIdentification entry) -> {
                assertThat(entry.getRelativeName()).hasToString("uid=lucas,c=DE,ou=customers");
                assertThat(entry.getAbsoluteName()).hasToString("uid=lucas,c=DE,ou=customers,dc=example,dc=bank");
                return principalOf(context);
            });

        assertThat(boundAs).isEqualTo("uid=lucas,c=DE,ou=customers,dc=example,dc=bank");
    }
}
