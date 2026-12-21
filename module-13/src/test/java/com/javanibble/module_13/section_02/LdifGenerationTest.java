package com.javanibble.module_13.section_02;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import javax.naming.directory.BasicAttributes;

import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapAttributes;
import org.springframework.ldap.ldif.parser.StrictLdifParser;
import org.springframework.ldap.support.LdapUtils;

import com.javanibble.ldif.CustomerGenerator;
import com.javanibble.ldif.LdifWriter;

/**
 * Module 13.2 lab – writing LDIF: {@link LdifWriter} and the {@link CustomerGenerator} built on it.
 * <ul>
 *   <li>Plain ASCII values are written as {@code name: value}.</li>
 *   <li>Values with characters outside ASCII, or a leading space, are written base-64 encoded as {@code name:: ...}.</li>
 *   <li>The real test of a writer is a round trip: what it writes, the strict parser reads back unchanged.</li>
 *   <li>The generator produces any number of customers for load tests and bulk imports (Module 13.3).</li>
 * </ul>
 * {@code LdapAttributes.toString()} also produces LDIF, but it is deprecated for this use: write your own, or use
 * the LDIF classes of your directory's SDK.
 */
class LdifGenerationTest {

    private static List<LdapAttributes> parse(String ldif) {
        List<LdapAttributes> records = new ArrayList<>();
        try (var parser = StrictLdifParser.withInputStream(
                new ByteArrayInputStream(ldif.getBytes(StandardCharsets.UTF_8))).build()) {
            parser.forEach(records::add);
        }
        return records;
    }

    @Test
    void plainAndEncodedValues() {
        var attributes = new BasicAttributes(true);
        attributes.put("sn", "Weiß");
        attributes.put("description", " starts with a space");
        attributes.put("uid", "de-00003");
        var out = new StringWriter();

        new LdifWriter(out).write(LdapUtils.newLdapName("uid=de-00003,c=DE,ou=customers,dc=example,dc=bank"),
            attributes);

        assertThat(out.toString())
            .startsWith("dn: uid=de-00003,c=DE,ou=customers,dc=example,dc=bank\n")
            .endsWith("\n\n")                                    // a blank line ends the record
            .contains("uid: de-00003\n")
            .contains("sn:: V2Vpw58=\n")                         // UTF-8 bytes of "Weiß"
            .contains("description:: IHN0YXJ0cyB3aXRoIGEgc3BhY2U=\n");
    }

    @Test
    void whatIsWrittenIsReadBack() throws Exception {
        var out = new StringWriter();

        CustomerGenerator.write(out, "DE", 5);

        var records = parse(out.toString());
        assertThat(records).hasSize(5);
        assertThat(records.getFirst().getName()).hasToString("uid=de-00001,c=DE,ou=customers,dc=example,dc=bank");
        assertThat(records.getFirst().get("uid").get()).isEqualTo("de-00001");                // plain: a String
        assertThat(new String((byte[]) records.getFirst().get("sn").get(), StandardCharsets.UTF_8))
            .isEqualTo("Schäfer");                                                             // encoded: bytes
    }

    @Test
    void tenThousandCustomersInOneFile() {
        var out = new StringWriter();

        CustomerGenerator.write(out, "NL", 10_000);

        assertThat(parse(out.toString())).hasSize(10_000);
    }
}
