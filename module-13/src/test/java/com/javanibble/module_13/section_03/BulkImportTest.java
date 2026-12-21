package com.javanibble.module_13.section_03;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.javanibble.ldif.CustomerGenerator;
import com.javanibble.ldif.ImportReport;
import com.javanibble.ldif.LdifImporter;
import com.javanibble.module_13.support.TestDirectory;

/**
 * Module 13.3 lab – importing 10,000 generated customers with {@link LdifImporter}.
 * <ul>
 *   <li>The importer streams the file: one record is parsed, checked and bound at a time.</li>
 *   <li>DNs in the file are absolute; the importer removes the base, because the context source adds it.</li>
 *   <li>Records that fail {@code BasicSchemaSpecification} are skipped and reported, not imported.</li>
 * </ul>
 * For very large imports, the directory's own offline tools ({@code slapadd} for OpenLDAP) are faster than any
 * client: they skip the protocol, access control and indexing per entry.
 */
class BulkImportTest {

    private static TestDirectory directory;
    private static LdifImporter importer;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        importer = new LdifImporter(directory.ldapClient(), TestDirectory.BASE);
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @AfterEach
    void resetDirectory() {
        directory.reset();
    }

    private static ByteArrayInputStream asStream(String ldif) {
        return new ByteArrayInputStream(ldif.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void importsFiveThousandCustomersPerCountry() {
        var out = new StringWriter();
        CustomerGenerator.write(out, "NL", 5_000);
        CustomerGenerator.write(out, "DE", 5_000);

        ImportReport report = importer.importFrom(asStream(out.toString()));

        assertThat(report).isEqualTo(new ImportReport(10_000, List.of()));
        assertThat(directory.count("c=NL,ou=customers," + TestDirectory.BASE, "(uid=nl-*)")).isEqualTo(5_000);
        assertThat(directory.count("c=DE,ou=customers," + TestDirectory.BASE, "(sn=Müller)")).isEqualTo(1_000);
    }

    @Test
    void recordsWithoutAnObjectClassAreReported() {
        var report = importer.importFrom(asStream("""
            dn: uid=noah,c=NL,ou=customers,dc=example,dc=bank
            objectClass: inetOrgPerson
            uid: noah
            sn: Visser
            cn: Noah Visser

            dn: uid=ghost,c=NL,ou=customers,dc=example,dc=bank
            uid: ghost
            """));

        assertThat(report.imported()).isOne();
        assertThat(report.rejected()).containsExactly("uid=ghost,c=NL,ou=customers,dc=example,dc=bank");
    }
}
