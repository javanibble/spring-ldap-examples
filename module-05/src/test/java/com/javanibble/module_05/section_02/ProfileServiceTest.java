package com.javanibble.module_05.section_02;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import javax.naming.Name;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.support.LdapUtils;

import com.javanibble.module_05.support.Modifications;
import com.javanibble.module_05.support.TestDirectory;
import com.javanibble.profile.ProfileChanges;
import com.javanibble.profile.ProfileService;

/**
 * Module 5.2 – {@link ProfileService#update}: a profile form that only sends the attributes that changed.
 * <ul>
 *   <li>The form posts every field; the service sends a modify for the changed ones only.</li>
 *   <li>Submitting the form unchanged sends nothing at all.</li>
 *   <li>A blank phone number removes the attribute.</li>
 * </ul>
 * The returned modification items are what went over the wire, which makes the behaviour easy to test.
 */
class ProfileServiceTest {

    private static final Name EMMA = LdapUtils.newLdapName("uid=emma,c=NL,ou=customers");

    private static TestDirectory directory;
    private static ProfileService profiles;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        profiles = new ProfileService(directory.ldapClient());
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @BeforeEach
    void resetDirectory() {
        directory.reset();
    }

    @Test
    void anUnchangedFormSendsNothing() {
        var form = ProfileChanges.from(profiles.profile(EMMA));

        assertThat(profiles.update(EMMA, form)).isEmpty();
    }

    @Test
    void onlyTheChangedFieldIsSent() {
        var form = ProfileChanges.from(profiles.profile(EMMA)).withLanguage("en");

        var sent = profiles.update(EMMA, form);

        assertThat(Modifications.describe(sent)).containsExactly("REPLACE preferredLanguage [en]");
        assertThat(profiles.profile(EMMA).language()).isEqualTo("en");
    }

    @Test
    void anExtraEmailIsAnAdd() {
        var form = ProfileChanges.from(profiles.profile(EMMA)).withEmails(List.of("emma@example.nl", "emma@home.example"));

        var sent = profiles.update(EMMA, form);

        assertThat(Modifications.describe(sent)).containsExactly("ADD mail [emma@home.example]");
        assertThat(profiles.profile(EMMA).emails()).containsExactly("emma@example.nl", "emma@home.example");
    }

    @Test
    void aBlankPhoneRemovesIt() {
        var form = ProfileChanges.from(profiles.profile(EMMA)).withPhone("");

        var sent = profiles.update(EMMA, form);

        assertThat(Modifications.describe(sent)).containsExactly("REMOVE telephoneNumber []");
        assertThat(profiles.profile(EMMA).phone()).isNull();
    }
}
