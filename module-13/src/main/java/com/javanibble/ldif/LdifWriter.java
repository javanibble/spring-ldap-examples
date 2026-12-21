package com.javanibble.ldif;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Objects;

import javax.naming.Name;
import javax.naming.NamingException;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;

import org.springframework.ldap.support.LdapUtils;

/**
 * Writes LDIF content records (RFC 2849) with the encoding rules {@code StrictLdifParser} reads back (Module 13.2).
 * <p>
 * Spring LDAP 4 has no LDIF writer: {@code LdapAttributes.toString()} produced LDIF once but is deprecated since
 * 4.0.8 for exactly this use. The rule that matters is when to base-64 encode: a value is written as
 * {@code name:: base64} when it is not a "SAFE-STRING", which here means it has characters outside ASCII (such as the
 * {@code ü} in Müller), control characters, starts with a space, a colon or a {@code <}, or ends with a space.
 */
public final class LdifWriter {

    private final Writer out;

    public LdifWriter(Writer out) {
        this.out = Objects.requireNonNull(out, "out");
    }

    /** Writes one record: the {@code dn} line, then one line per value, then a blank line to end it. */
    public void write(Name dn, Attributes attributes) {
        try {
            line("dn", dn.toString());
            var all = attributes.getAll();
            while (all.hasMore()) {
                Attribute attribute = all.next();
                var values = attribute.getAll();
                while (values.hasMore()) {
                    Object value = values.next();
                    if (value instanceof byte[] bytes) {
                        out.write(attribute.getID() + ":: " + Base64.getEncoder().encodeToString(bytes) + "\n");
                    } else {
                        line(attribute.getID(), String.valueOf(value));
                    }
                }
            }
            out.write('\n');  // the blank line: output of several writers can simply be concatenated
        } catch (NamingException e) {
            throw LdapUtils.convertLdapException(e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void line(String name, String value) throws IOException {
        if (isSafe(value)) {
            out.write(name + ": " + value + "\n");
        } else {
            out.write(name + ":: " + Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8)) + "\n");
        }
    }

    /** RFC 2849 SAFE-STRING, plus the parser's rule that a plain value cannot end with a space. */
    static boolean isSafe(String value) {
        if (value.isEmpty()) {
            return true;
        }
        char first = value.charAt(0);
        if (first == ' ' || first == ':' || first == '<' || value.endsWith(" ")) {
            return false;
        }
        return value.chars().allMatch((c) -> c >= 0x20 && c < 0x7F);
    }
}
