package com.javanibble.module_06.section_03;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.support.LdapUtils;

import com.javanibble.module_06.support.TestDirectory;
import com.javanibble.segments.Customer;
import com.javanibble.segments.CustomerGroup;
import com.javanibble.segments.OdmTemplates;
import com.javanibble.segments.SegmentService;

/**
 * Module 6.3 lab – DNs as attribute values: group membership with a {@code Set<Name>} field.
 * <ul>
 *   <li>{@code member} values are DNs; mapped to {@code Name} they compare by meaning, not by spelling.</li>
 *   <li>Members are absolute; an entity's {@code @Id} is relative. Convert with {@code LdapUtils.prepend} and
 *       {@code removeFirst}.</li>
 *   <li>Adding a member and calling {@code update} sends one ADD for the new value.</li>
 * </ul>
 * Map DN-valued attributes to {@code Name}, never to {@code String}, or equal DNs will look different.
 */
class GroupMembershipTest {

    private static TestDirectory directory;
    private static LdapTemplate ldapTemplate;
    private static SegmentService segments;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        ldapTemplate = OdmTemplates.ldapTemplate(directory.contextSource());
        segments = new SegmentService(ldapTemplate, TestDirectory.BASE);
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
    void readsMembersAsNames() {
        CustomerGroup premium = segments.group("premium");

        assertThat(premium.getMembers()).containsExactlyInAnyOrder(
            LdapUtils.newLdapName("uid=emma,c=NL,ou=customers,dc=example,dc=bank"),
            LdapUtils.newLdapName("uid=lucas,c=DE,ou=customers,dc=example,dc=bank"));
    }

    @Test
    void membershipComparesByMeaning() {
        CustomerGroup premium = segments.group("premium");

        boolean added = premium.addMember(LdapUtils.newLdapName("UID=emma, C=NL, OU=customers, DC=example, DC=bank"));

        assertThat(added).isFalse();  // the same DN, spelled differently
    }

    @Test
    void addsEmmaToTheBetaTesters() {
        boolean added = segments.addToGroup("emma", "beta-testers");

        assertThat(added).isTrue();
        assertThat(segments.membersOf("beta-testers")).extracting(Customer::getUsername)
            .containsExactlyInAnyOrder("sophie", "lucas", "emma");
    }

    @Test
    void addingAnExistingMemberChangesNothing() {
        assertThat(segments.addToGroup("lucas", "premium")).isFalse();
        assertThat(segments.group("premium").getMembers()).hasSize(2);
    }

    @Test
    void membersAreResolvedToCustomers() {
        assertThat(segments.membersOf("premium")).extracting(Customer::getFullName)
            .containsExactlyInAnyOrder("Emma de Vries", "Lucas Schmidt");
    }
}
