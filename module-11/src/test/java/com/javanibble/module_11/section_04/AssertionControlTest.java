package com.javanibble.module_11.section_04;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import javax.naming.directory.Attributes;
import javax.naming.directory.SearchControls;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.UncategorizedLdapException;
import org.springframework.ldap.core.AttributesMapper;
import org.springframework.ldap.core.LdapTemplate;

import com.javanibble.export.AssertionControlDirContextProcessor;
import com.javanibble.module_11.support.TestDirectory;

/**
 * Module 11.4 lab – writing your own {@code DirContextProcessor} for a control Spring LDAP does not ship.
 * <ul>
 *   <li>{@code preProcess} runs before the operation: {@code AbstractRequestControlDirContextProcessor} adds the
 *       control returned by {@code createRequestControl()} to the connection's request controls.</li>
 *   <li>{@code postProcess} runs after it, to read response controls; the assertion control has none.</li>
 *   <li>A critical control the server does not support makes the operation fail instead of being ignored.</li>
 *   <li>The assertion is checked by the server, atomically: the entry is returned only if it matches.</li>
 * </ul>
 * Check the root DSE's {@code supportedControl} values before you rely on a control.
 */
class AssertionControlTest {

    private static final AttributesMapper<String> CN = (Attributes attributes) -> (String) attributes.get("cn").get();

    private static TestDirectory directory;
    private static LdapTemplate ldapTemplate;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        ldapTemplate = new LdapTemplate(directory.contextSource());
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    private static SearchControls baseObject() {
        var controls = new SearchControls();
        controls.setSearchScope(SearchControls.OBJECT_SCOPE);
        return controls;
    }

    @Test
    void theServerSupportsTheControl() throws Exception {
        assertThat(directory.server().getRootDSE().getAttributeValues("supportedControl"))
            .contains(AssertionControlDirContextProcessor.OID, "1.2.840.113556.1.4.319", "1.2.840.113556.1.4.473");
    }

    @Test
    void aMatchingAssertionReturnsTheEntry() {
        var assertion = new AssertionControlDirContextProcessor("preferredLanguage", "en");

        var names = ldapTemplate.search("uid=liam,c=NL,ou=customers", "(objectClass=*)", baseObject(), CN, assertion);

        assertThat(names).containsExactly("Liam Bakker");
    }

    @Test
    void aFailedAssertionIsAnError() {
        var assertion = new AssertionControlDirContextProcessor("preferredLanguage", "nl");

        assertThatThrownBy(() -> ldapTemplate.search("uid=liam,c=NL,ou=customers", "(objectClass=*)", baseObject(),
            CN, assertion))
            .isInstanceOf(UncategorizedLdapException.class)  // Spring LDAP has no class for result code 122
            .rootCause()
            .hasMessageContaining("error code 122");         // assertionFailed
    }

    @Test
    void theFilterIsEncodedInBer() {
        var processor = new AssertionControlDirContextProcessor("c", "NL");

        assertThat(processor.createRequestControl().getEncodedValue())
            .containsExactly(0xA3, 0x07, 0x04, 0x01, 'c', 0x04, 0x02, 'N', 'L');
    }
}
