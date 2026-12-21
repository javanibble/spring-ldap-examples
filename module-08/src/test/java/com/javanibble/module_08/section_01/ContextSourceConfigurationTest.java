package com.javanibble.module_08.section_01;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.naming.Context;
import javax.naming.NamingException;
import javax.naming.directory.DirContext;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.CommunicationException;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.support.LdapContextSource;
import org.springframework.ldap.support.LdapUtils;

import com.javanibble.connectivity.DirectoryConnections;
import com.javanibble.module_08.support.TestDirectory;

/**
 * Module 8.1 lab – {@link LdapContextSource}: where the directory is, how to bind, and the JNDI settings around it.
 * <ul>
 *   <li>{@code setUrls} takes several servers; JNDI tries them in order, so a dead first server is skipped.</li>
 *   <li>{@code setBaseEnvironmentProperties} passes JNDI settings such as the connect and read timeouts.</li>
 *   <li>{@code setAnonymousReadOnly(true)} makes read-only contexts bind anonymously; writes still use the account.</li>
 *   <li>A context source is not usable until {@code afterPropertiesSet()} has run (Spring calls it for beans).</li>
 * </ul>
 * Always set timeouts: without them a dead server blocks a thread for as long as the operating system allows.
 */
class ContextSourceConfigurationTest {

    private static TestDirectory directory;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    private static Map<Object, Object> environmentOf(DirContext context) throws NamingException {
        return new HashMap<>(context.getEnvironment());  // the JNDI settings this connection was opened with
    }

    @Test
    void failsOverToTheNextUrl() {
        var contextSource = DirectoryConnections.serviceAccount(
            List.of("ldap://localhost:1", directory.url()),  // nothing listens on port 1
            TestDirectory.BASE, TestDirectory.SERVICE_ACCOUNT, TestDirectory.SERVICE_PASSWORD, Duration.ofSeconds(2));

        var emma = LdapClient.create(contextSource).search().name("uid=emma,c=NL,ou=customers").single();

        assertThat(emma.getStringAttribute("cn")).isEqualTo("Emma de Vries");
        assertThat(contextSource.getUrls()).hasSize(2);
    }

    @Test
    void noLiveUrlIsACommunicationException() {
        var contextSource = DirectoryConnections.serviceAccount(List.of("ldap://localhost:1"),
            TestDirectory.BASE, TestDirectory.SERVICE_ACCOUNT, TestDirectory.SERVICE_PASSWORD, Duration.ofSeconds(2));

        assertThatThrownBy(() -> LdapClient.create(contextSource).search().name("ou=customers").single())
            .isInstanceOf(CommunicationException.class);
    }

    @Test
    void environmentPropertiesReachJndi() throws Exception {
        var contextSource = DirectoryConnections.serviceAccount(List.of(directory.url()),
            TestDirectory.BASE, TestDirectory.SERVICE_ACCOUNT, TestDirectory.SERVICE_PASSWORD, Duration.ofSeconds(2));

        var context = contextSource.getReadOnlyContext();
        try {
            assertThat(environmentOf(context))
                .containsEntry(DirectoryConnections.CONNECT_TIMEOUT, "2000")
                .containsEntry(DirectoryConnections.READ_TIMEOUT, "2000")
                .containsEntry(Context.SECURITY_PRINCIPAL, TestDirectory.SERVICE_ACCOUNT);
        } finally {
            LdapUtils.closeContext(context);
        }
    }

    @Test
    void anonymousReadOnlyBindsReadsWithoutCredentials() throws Exception {
        var contextSource = new LdapContextSource();
        contextSource.setUrl(directory.url());
        contextSource.setBase(TestDirectory.BASE);
        contextSource.setUserDn(TestDirectory.SERVICE_ACCOUNT);
        contextSource.setPassword(TestDirectory.SERVICE_PASSWORD);
        contextSource.setAnonymousReadOnly(true);
        contextSource.afterPropertiesSet();

        var readOnly = contextSource.getReadOnlyContext();
        var readWrite = contextSource.getReadWriteContext();
        try {
            assertThat(environmentOf(readOnly)).doesNotContainKey(Context.SECURITY_PRINCIPAL);
            assertThat(environmentOf(readWrite)).containsEntry(Context.SECURITY_PRINCIPAL, TestDirectory.SERVICE_ACCOUNT);
        } finally {
            LdapUtils.closeContext(readOnly);
            LdapUtils.closeContext(readWrite);
        }
    }
}
