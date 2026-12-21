package com.javanibble.ldif;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import javax.naming.Name;
import javax.naming.NamingException;

import org.springframework.ldap.core.LdapAttributes;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.ldif.parser.StrictLdifParser;
import org.springframework.ldap.schema.BasicSchemaSpecification;
import org.springframework.ldap.schema.Specification;
import org.springframework.ldap.support.LdapUtils;

/**
 * Imports the content records of an LDIF stream into the directory (Module 13.3).
 * <p>
 * Each record is read by {@link StrictLdifParser}, checked against a {@link Specification}, made relative to the
 * context source's base and bound with {@code LdapClient}. A record that fails the specification is skipped and
 * reported instead of failing the whole import; a record the parser cannot read still stops it, because what
 * follows a malformed line cannot be trusted. {@link BasicSchemaSpecification} checks only that the record has an
 * {@code objectClass} and its naming attribute: the server checks the real schema when the entry is added.
 */
public final class LdifImporter {

    private final LdapClient ldapClient;
    private final Name base;
    private final Specification<LdapAttributes> specification;

    public LdifImporter(LdapClient ldapClient, String base) {
        this(ldapClient, base, new BasicSchemaSpecification());
    }

    public LdifImporter(LdapClient ldapClient, String base, Specification<LdapAttributes> specification) {
        this.ldapClient = Objects.requireNonNull(ldapClient, "ldapClient");
        this.base = LdapUtils.newLdapName(base);
        this.specification = Objects.requireNonNull(specification, "specification");
    }

    public ImportReport importFrom(InputStream ldif) {
        int imported = 0;
        List<String> rejected = new ArrayList<>();
        try (var parser = StrictLdifParser.withInputStream(ldif).build()) {
            for (LdapAttributes record : parser) {
                if (!satisfies(record)) {
                    rejected.add(record.getName().toString());
                    continue;
                }
                Name relative = LdapUtils.removeFirst(record.getName(), base);  // the context source adds the base
                ldapClient.bind(relative).attributes(record).execute();
                imported++;
            }
        }
        return new ImportReport(imported, rejected);
    }

    private boolean satisfies(LdapAttributes record) {
        try {
            return specification.isSatisfiedBy(record);
        } catch (NamingException e) {
            throw LdapUtils.convertLdapException(e);
        }
    }
}
