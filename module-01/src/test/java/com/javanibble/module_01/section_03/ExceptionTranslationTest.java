package com.javanibble.module_01.section_03;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.AuthenticationException;
import org.springframework.ldap.CommunicationException;
import org.springframework.ldap.NameNotFoundException;
import org.springframework.ldap.NamingException;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.support.LdapContextSource;

import com.javanibble.module_01.support.TestDirectory;

/**
 * Module 1.3 lab – exception translation: JNDI's checked exceptions become Spring LDAP's unchecked ones.
 * <ul>
 *   <li>Every Spring LDAP exception extends {@code org.springframework.ldap.NamingException}, a
 *       {@link RuntimeException}: no {@code throws} clauses, no empty catch blocks.</li>
 *   <li>Each JNDI exception maps to a Spring exception with the same simple name, in a different package.</li>
 *   <li>The original JNDI exception is kept as the cause, with the server's result code in its message.</li>
 * </ul>
 * Mind the import: {@code javax.naming.NameNotFoundException} and {@code org.springframework.ldap.NameNotFoundException}
 * have the same simple name. Catch the Spring one.
 */
class ExceptionTranslationTest {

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

    @Test
    void aMissingEntryIsANameNotFoundException() {
        assertThatThrownBy(() -> ldapClient.search().name("uid=nobody,c=NL,ou=customers").single())
            .isInstanceOf(NameNotFoundException.class)
            .isInstanceOf(NamingException.class)                       // the root of Spring LDAP's hierarchy
            .isInstanceOf(RuntimeException.class)                      // ... which is unchecked
            .hasCauseInstanceOf(javax.naming.NameNotFoundException.class)
            .hasMessageContaining("error code 32");                    // LDAP result code 32: noSuchObject
    }

    @Test
    void aWrongPasswordIsAnAuthenticationException() {
        var badCredentials = new LdapContextSource();
        badCredentials.setUrl(directory.url());
        badCredentials.setBase(TestDirectory.BASE);
        badCredentials.setUserDn(TestDirectory.SERVICE_ACCOUNT);
        badCredentials.setPassword("not-the-password");
        badCredentials.afterPropertiesSet();

        assertThatThrownBy(() -> LdapClient.create(badCredentials).search().name("ou=customers").single())
            .isInstanceOf(AuthenticationException.class)
            .hasCauseInstanceOf(javax.naming.AuthenticationException.class)
            .hasMessageContaining("error code 49");                    // 49: invalidCredentials
    }

    @Test
    void noServerIsACommunicationException() {
        var nowhere = new LdapContextSource();
        nowhere.setUrl("ldap://localhost:1");                          // nothing listens on port 1
        nowhere.setBase(TestDirectory.BASE);
        nowhere.setAnonymousReadOnly(true);
        nowhere.afterPropertiesSet();

        assertThatThrownBy(() -> LdapClient.create(nowhere).search().name("ou=customers").single())
            .isInstanceOf(CommunicationException.class)
            .hasCauseInstanceOf(javax.naming.CommunicationException.class);
    }
}
