package com.javanibble.ldif;

import java.io.Writer;

import javax.naming.directory.BasicAttribute;
import javax.naming.directory.BasicAttributes;

import org.springframework.ldap.support.LdapNameBuilder;

/**
 * Generates test customers as LDIF, so a large directory can be loaded from a file (Module 13.2 and 13.3).
 * <p>
 * Names cycle through short lists per country. The German surnames include {@code Müller}, {@code Schäfer} and
 * {@code Weiß}, which must be base-64 encoded in LDIF: the generated files exercise that rule on every fifth entry.
 * Usernames are {@code nl-00001}, {@code de-00001}, ... so they never collide with the seed customers.
 */
public final class CustomerGenerator {

    public static final String BASE = "dc=example,dc=bank";

    private static final String[] GIVEN_NAMES = { "Anna", "Bram", "Clara", "Daan", "Eva", "Jonas", "Lena", "Noah" };
    private static final String[] NL_SURNAMES = { "de Jong", "Jansen", "van Dijk", "Bakker", "Visser" };
    private static final String[] DE_SURNAMES = { "Müller", "Schäfer", "Weiß", "Schmidt", "Fischer" };

    private CustomerGenerator() {
    }

    /** Writes {@code count} customers of {@code country} ({@code NL} or {@code DE}) to {@code out}. */
    public static void write(Writer out, String country, int count) {
        var writer = new LdifWriter(out);
        String[] surnames = "DE".equals(country) ? DE_SURNAMES : NL_SURNAMES;
        for (int i = 1; i <= count; i++) {
            var username = "%s-%05d".formatted(country.toLowerCase(), i);
            var givenName = GIVEN_NAMES[i % GIVEN_NAMES.length];
            var surname = surnames[i % surnames.length];

            var objectClass = new BasicAttribute("objectClass");
            for (String value : new String[] { "top", "person", "organizationalPerson", "inetOrgPerson" }) {
                objectClass.add(value);
            }
            var attributes = new BasicAttributes(true);
            attributes.put(objectClass);
            attributes.put("uid", username);
            attributes.put("givenName", givenName);
            attributes.put("sn", surname);
            attributes.put("cn", givenName + " " + surname);
            attributes.put("mail", username + "@example.bank");
            attributes.put("preferredLanguage", country.toLowerCase());

            writer.write(LdapNameBuilder.newInstance(BASE).add("ou", "customers").add("c", country).add("uid", username)
                .build(), attributes);
        }
    }
}
