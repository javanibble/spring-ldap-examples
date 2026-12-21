package com.javanibble.module_13.section_01;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapAttributes;
import org.springframework.ldap.ldif.InvalidAttributeFormatException;
import org.springframework.ldap.ldif.InvalidRecordFormatException;
import org.springframework.ldap.ldif.parser.StrictLdifParser;

/**
 * Module 13.1 lab – reading LDIF with {@link StrictLdifParser}.
 * <ul>
 *   <li>Build it with {@code withInputStream(..).build()}, close it with try-with-resources, and iterate it with a
 *       {@code for} loop: each record is an {@link LdapAttributes} with its DN in {@code getName()}.</li>
 *   <li>A multi-valued attribute is one attribute with several values; {@code ::} values are base-64 decoded to
 *       {@code byte[]}, never to {@code String}: decode text yourself.</li>
 *   <li>"Strict" means it never guesses: ambiguous input is an exception that names the line.</li>
 *   <li>It reads content records only: a {@code changetype:} record is rejected.</li>
 *   <li>{@code recordValidator} adds your own check to every record.</li>
 * </ul>
 * {@code StrictLdifParser} replaced {@code LdifParser} in Spring LDAP 4.0.8; see {@code LegacyLdifParserTest}.
 */
class StrictLdifParserTest {

    private static InputStream ldif(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }

    private static List<LdapAttributes> readAll(InputStream in) {
        List<LdapAttributes> records = new ArrayList<>();
        try (var parser = StrictLdifParser.withInputStream(in).build()) {
            for (LdapAttributes record : parser) {
                records.add(record);
            }
        }
        return records;
    }

    @Test
    void readsTheSeedFile() {
        var records = readAll(StrictLdifParserTest.class.getResourceAsStream("/example-bank.ldif"));

        assertThat(records).hasSize(17);
        assertThat(records.getFirst().getName()).hasToString("dc=example,dc=bank");
    }

    @Test
    void aMultiValuedAttributeIsOneAttribute() throws Exception {
        var liam = readAll(StrictLdifParserTest.class.getResourceAsStream("/example-bank.ldif")).stream()
            .filter((record) -> record.getName().toString().startsWith("uid=liam"))
            .findFirst().orElseThrow();

        assertThat(liam.get("mail").size()).isEqualTo(2);
        assertThat(liam.get("mail").get(1)).isEqualTo("liam.bakker@work.example");
    }

    @Test
    void base64ValuesAreDecodedToBytes() throws Exception {
        var records = readAll(ldif("""
            dn: uid=de-00001,c=DE,ou=customers,dc=example,dc=bank
            objectClass: inetOrgPerson
            uid: de-00001
            sn:: TcO8bGxlcg==
            cn: Anna Mueller
            """));

        var surname = records.getFirst().get("sn").get();
        assertThat(surname).isInstanceOf(byte[].class);  // base-64 may hold text or binary: the parser cannot tell
        assertThat(new String((byte[]) surname, StandardCharsets.UTF_8)).isEqualTo("Müller");
    }

    @Test
    void aValueEndingInASpaceIsRejected() {
        assertThatThrownBy(() -> readAll(ldif("dn: uid=emma,dc=example,dc=bank\nuid: emma \n")))
            .isInstanceOf(InvalidAttributeFormatException.class)
            .hasMessage("Line 2: A value cannot end with a space unless it is encoded");
    }

    @Test
    void changeRecordsAreRejected() {
        assertThatThrownBy(() -> readAll(ldif("""
            dn: uid=emma,c=NL,ou=customers,dc=example,dc=bank
            changetype: delete
            """)))
            .isInstanceOf(InvalidRecordFormatException.class)
            .hasMessageContaining("A change record is not supported");
    }

    @Test
    void aRecordValidatorChecksEveryRecord() {
        var input = ldif("""
            dn: uid=emma,c=NL,ou=customers,dc=example,dc=bank
            objectClass: inetOrgPerson
            uid: emma

            dn: uid=ghost,c=NL,ou=customers,dc=example,dc=bank
            uid: ghost
            """);

        assertThatThrownBy(() -> {
            try (var parser = StrictLdifParser.withInputStream(input)
                    .recordValidator((record) -> record.get("objectClass") != null)
                    .build()) {
                parser.forEach((record) -> { });
            }
        })
            .isInstanceOf(InvalidRecordFormatException.class)
            .hasMessageEndingWith("The record that starts on line 5 is not valid");
    }
}
