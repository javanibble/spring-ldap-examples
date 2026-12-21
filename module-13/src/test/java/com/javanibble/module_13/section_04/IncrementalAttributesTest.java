package com.javanibble.module_13.section_04;

import static org.assertj.core.api.Assertions.assertThat;

import com.unboundid.ldap.sdk.Attribute;
import com.unboundid.ldap.sdk.Entry;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.core.support.DefaultIncrementalAttributesMapper;

import com.javanibble.module_13.support.TestDirectory;

/**
 * Module 13.4 lab – reading a very large multi-valued attribute with {@link DefaultIncrementalAttributesMapper}.
 * <ul>
 *   <li>Active Directory returns at most 1,500 values of an attribute per request (the {@code MaxValRange} limit)
 *       and expects the client to ask for the rest with range options: {@code member;range=1500-*}.</li>
 *   <li>{@code DefaultIncrementalAttributesMapper.lookupAttributeValues} repeats the lookup with the next range
 *       until the server reports the last one, and returns all values in one list.</li>
 *   <li>A server without range retrieval, like this one, returns every value at once: the mapper then needs a
 *       single lookup, so the same code works against both kinds of server.</li>
 * </ul>
 * Use it for group members in Active Directory; a plain lookup there silently returns only the first 1,500.
 */
class IncrementalAttributesTest {

    private static TestDirectory directory;

    @BeforeAll
    static void startDirectory() throws Exception {
        directory = TestDirectory.start();
        var members = new String[2_500];
        for (int i = 0; i < members.length; i++) {
            members[i] = "uid=nl-%05d,c=NL,ou=customers,dc=example,dc=bank".formatted(i + 1);
        }
        directory.server().add(new Entry("cn=newsletter,ou=groups," + TestDirectory.BASE,
            new Attribute("objectClass", "top", "groupOfNames"),
            new Attribute("cn", "newsletter"),
            new Attribute("member", members)));
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void readsEveryMember() {
        var ldapTemplate = new LdapTemplate(directory.contextSource());

        var members = DefaultIncrementalAttributesMapper.lookupAttributeValues(ldapTemplate, "cn=newsletter,ou=groups",
            "member");

        assertThat(members).hasSize(2_500).contains("uid=nl-02500,c=NL,ou=customers,dc=example,dc=bank");
    }
}
