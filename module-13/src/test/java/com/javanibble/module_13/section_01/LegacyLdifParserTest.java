package com.javanibble.module_13.section_01;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ldap.core.LdapAttributes;
import org.springframework.ldap.ldif.parser.LdifParser;
import org.springframework.ldap.ldif.support.DefaultAttributeValidationPolicy;
import org.springframework.ldap.schema.DefaultSchemaSpecification;

/**
 * Module 13.1 – the deprecated {@link LdifParser}, which you will still find in existing code.
 * <ul>
 *   <li>It is configured like a bean: a {@code Resource}, an {@code AttributeValidationPolicy} and a record
 *       {@code Specification}, then {@code open()}, {@code hasMoreRecords()}, {@code getRecord()} and {@code close()}.</li>
 *   <li>{@code DefaultSchemaSpecification} accepts every record; {@code DefaultAttributeValidationPolicy} parses
 *       each attribute line.</li>
 *   <li>It is deprecated since Spring LDAP 4.0.8 in favour of {@code StrictLdifParser}.</li>
 * </ul>
 * Move to {@code StrictLdifParser} when you touch this code: it rejects the input this parser silently accepts.
 */
class LegacyLdifParserTest {

    @Test
    @SuppressWarnings("deprecation")
    void readsTheSameRecords() throws Exception {
        var parser = new LdifParser(new ClassPathResource("example-bank.ldif"));
        parser.setAttributeValidationPolicy(new DefaultAttributeValidationPolicy());
        parser.setRecordSpecification(new DefaultSchemaSpecification());
        List<LdapAttributes> records = new ArrayList<>();

        parser.open();
        try {
            while (parser.hasMoreRecords()) {
                records.add(parser.getRecord());
            }
        } finally {
            parser.close();
        }

        assertThat(records).hasSize(17);
        assertThat(records.getLast().getName()).hasToString("uid=olivia,ou=closed,dc=example,dc=bank");
    }
}
