package com.javanibble.module_05.section_04;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.ArrayList;
import java.util.List;

import javax.naming.directory.Attributes;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.DirContextOperations;
import org.springframework.ldap.core.LdapClient;

import com.javanibble.module_05.support.Modifications;
import com.javanibble.module_05.support.TestDirectory;

/**
 * Module 5.4 – {@code LdapClient.Builder#dirContextPostProcessor}, new in Spring LDAP 4.2.
 * <ul>
 *   <li>A post-processor is a {@code Consumer<DirContextAdapter>} the client runs on every adapter it creates,
 *       before your mapper sees it.</li>
 *   <li>It is the one place to configure every adapter, for example {@code setMayRemoveByValue} for the whole client.</li>
 *   <li>It runs for {@code ContextMapper}s and mapper-less {@code single()}/{@code list()}, but not for an
 *       {@code AttributesMapper}, which never sees an adapter.</li>
 *   <li>{@code mutate()} copies a client's settings into a builder, so a variant does not change the original.</li>
 * </ul>
 * Configure behaviour once on the client instead of in every mapper and service.
 */
class DirContextPostProcessorTest {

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

    @BeforeEach
    void resetDirectory() {
        directory.reset();
    }

    @Test
    void runsOnEveryAdapterTheClientCreates() {
        List<String> seen = new ArrayList<>();
        LdapClient recording = ldapClient.mutate()
            .dirContextPostProcessor((adapter) -> seen.add(adapter.getDn().toString()))
            .build();

        recording.search().query(query().base("c=DE,ou=customers").where("objectClass").is("inetOrgPerson")).list();

        assertThat(seen).containsExactlyInAnyOrder(
            "uid=lucas,c=DE,ou=customers", "uid=mia,c=DE,ou=customers", "uid=finn,c=DE,ou=customers");
    }

    @Test
    void configuresRemoveByValueForTheWholeClient() {
        LdapClient replacing = ldapClient.mutate()
            .dirContextPostProcessor((adapter) -> adapter.setMayRemoveByValue((original, updated) -> false))
            .build();

        DirContextOperations liam = replacing.search().name("uid=liam,c=NL,ou=customers").single();
        liam.setAttributeValues("mail", new String[] {"liam@example.nl", "liam@home.example"});

        assertThat(Modifications.describe(liam.getModificationItems()))
            .containsExactly("REPLACE mail [liam@example.nl, liam@home.example]");
    }

    @Test
    void anAttributesMapperIsNotPostProcessed() {
        List<String> seen = new ArrayList<>();
        LdapClient recording = ldapClient.mutate()
            .dirContextPostProcessor((adapter) -> seen.add(adapter.getDn().toString()))
            .build();

        recording.search()
            .query(query().base("c=DE,ou=customers").where("objectClass").is("inetOrgPerson"))
            .map((Attributes attributes) -> attributes.get("uid").get())
            .list();

        assertThat(seen).isEmpty();
    }

    @Test
    void mutateLeavesTheOriginalClientAlone() {
        ldapClient.mutate().dirContextPostProcessor((adapter) -> adapter.setMayRemoveByValue((o, u) -> false)).build();

        DirContextOperations liam = ldapClient.search().name("uid=liam,c=NL,ou=customers").single();
        liam.setAttributeValues("mail", new String[] {"liam@example.nl", "liam@home.example"});

        assertThat(Modifications.describe(liam.getModificationItems())).hasSize(2);  // still REMOVE + ADD
    }
}
