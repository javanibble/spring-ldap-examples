package com.javanibble.module_15.section_02;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import javax.naming.directory.BasicAttribute;
import javax.naming.directory.BasicAttributes;
import javax.naming.directory.DirContext;
import javax.naming.directory.ModificationItem;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.AttributeInUseException;
import org.springframework.ldap.AuthenticationException;
import org.springframework.ldap.ContextNotEmptyException;
import org.springframework.ldap.NameAlreadyBoundException;
import org.springframework.ldap.NameNotFoundException;
import org.springframework.ldap.NamingException;
import org.springframework.ldap.NoSuchAttributeException;
import org.springframework.ldap.SchemaViolationException;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.support.LdapUtils;

import com.javanibble.module_15.support.TestDirectory;

/**
 * Module 15.2 lab – Spring LDAP's exception hierarchy: one unchecked class per JNDI exception.
 * <ul>
 *   <li>Every JNDI {@code javax.naming.NamingException} is translated to a subclass of
 *       {@code org.springframework.ldap.NamingException}, an unchecked exception with the same simple name.</li>
 *   <li>Catch the specific class for the cases you handle; let the rest reach the global error handler.</li>
 *   <li>The original JNDI exception is kept as the cause, with the server's diagnostic message.</li>
 *   <li>{@code LdapUtils.convertLdapException} does the translation in your own callbacks.</li>
 * </ul>
 * The result code is in the message ("error code 68"); the class is easier to match than the text.
 */
class ExceptionHierarchyTest {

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

    @AfterEach
    void resetDirectory() {
        directory.reset();
    }

    private static BasicAttributes customer(String username) {
        var attributes = new BasicAttributes(true);
        var objectClass = new BasicAttribute("objectClass");
        objectClass.add("top");
        objectClass.add("inetOrgPerson");
        attributes.put(objectClass);
        attributes.put("uid", username);
        attributes.put("cn", "Some One");
        attributes.put("sn", "One");
        return attributes;
    }

    @Test
    void aMissingEntry() {
        assertThatThrownBy(() -> ldapClient.search().name("uid=nobody,c=NL,ou=customers").single())
            .isInstanceOf(NameNotFoundException.class)
            .hasMessageContaining("error code 32");  // noSuchObject
    }

    @Test
    void anEntryThatExistsAlready() {
        assertThatThrownBy(() -> ldapClient.bind("uid=emma,c=NL,ou=customers").attributes(customer("emma")).execute())
            .isInstanceOf(NameAlreadyBoundException.class)
            .hasMessageContaining("error code 68");  // entryAlreadyExists
    }

    @Test
    void anEntryWithoutItsRequiredAttributes() {
        var withoutSurname = customer("noah");
        withoutSurname.remove("sn");

        assertThatThrownBy(() -> ldapClient.bind("uid=noah,c=NL,ou=customers").attributes(withoutSurname).execute())
            .isInstanceOf(SchemaViolationException.class)
            .hasMessageContaining("error code 65");  // objectClassViolation
    }

    @Test
    void aBranchThatStillHasChildren() {
        assertThatThrownBy(() -> ldapClient.unbind("c=DE,ou=customers").execute())
            .isInstanceOf(ContextNotEmptyException.class)
            .hasMessageContaining("error code 66");  // notAllowedOnNonLeaf
    }

    @Test
    void addingAValueTwiceOrRemovingOneThatIsNotThere() {
        var duplicate = new ModificationItem(DirContext.ADD_ATTRIBUTE, new BasicAttribute("mail", "emma@example.nl"));
        var missing = new ModificationItem(DirContext.REMOVE_ATTRIBUTE, new BasicAttribute("mail", "x@example.nl"));

        assertThatThrownBy(() -> ldapClient.modify("uid=emma,c=NL,ou=customers").attributes(duplicate).execute())
            .isInstanceOf(AttributeInUseException.class);
        assertThatThrownBy(() -> ldapClient.modify("uid=emma,c=NL,ou=customers").attributes(missing).execute())
            .isInstanceOf(NoSuchAttributeException.class);
    }

    @Test
    void aWrongPassword() {
        assertThatThrownBy(() -> ldapClient.authenticate()
            .query(query().base("ou=customers").where("uid").is("emma")).password("wrong").execute())
            .isInstanceOf(AuthenticationException.class)
            .hasMessageContaining("error code 49");  // invalidCredentials
    }

    @Test
    void allOfThemShareOneRootAndKeepTheJndiCause() {
        NamingException translated = LdapUtils.convertLdapException(
            new javax.naming.NameNotFoundException("[LDAP: error code 32 - No Such Object]"));

        assertThat(translated).isInstanceOf(NameNotFoundException.class).isInstanceOf(RuntimeException.class);
        assertThat(translated.getCause()).isInstanceOf(javax.naming.NameNotFoundException.class);
    }
}
