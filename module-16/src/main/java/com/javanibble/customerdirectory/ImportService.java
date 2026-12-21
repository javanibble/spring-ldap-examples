package com.javanibble.customerdirectory;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.springframework.ldap.core.LdapAttributes;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.core.support.BaseLdapPathContextSource;
import org.springframework.ldap.ldif.parser.StrictLdifParser;
import org.springframework.ldap.support.LdapUtils;
import org.springframework.stereotype.Service;

/**
 * Bulk import of customers from LDIF (Module 13.3): only entries below {@code ou=customers} are accepted.
 */
@Service
public class ImportService {

    /** How many records were imported, and the DNs that were refused. */
    public record Report(int imported, List<String> rejected) {
    }

    private final LdapClient ldapClient;
    private final BaseLdapPathContextSource contextSource;

    public ImportService(LdapClient ldapClient, BaseLdapPathContextSource contextSource) {
        this.ldapClient = Objects.requireNonNull(ldapClient, "ldapClient");
        this.contextSource = Objects.requireNonNull(contextSource, "contextSource");
    }

    public Report importLdif(InputStream ldif) {
        var customers = LdapUtils.prepend(LdapUtils.newLdapName("ou=customers"), contextSource.getBaseLdapName());
        int imported = 0;
        List<String> rejected = new ArrayList<>();
        try (var parser = StrictLdifParser.withInputStream(ldif).build()) {
            for (LdapAttributes record : parser) {
                if (!record.getName().startsWith(customers) || record.get("objectClass") == null) {
                    rejected.add(record.getName().toString());  // nothing outside ou=customers, e.g. no new admins
                    continue;
                }
                ldapClient.bind(LdapUtils.removeFirst(record.getName(), contextSource.getBaseLdapName()))
                    .attributes(record).execute();
                imported++;
            }
        }
        return new Report(imported, List.copyOf(rejected));
    }
}
