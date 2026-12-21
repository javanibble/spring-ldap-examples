package com.javanibble.export;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import javax.naming.directory.DirContext;
import javax.naming.ldap.BasicControl;
import javax.naming.ldap.Control;

import org.springframework.ldap.control.AbstractRequestControlDirContextProcessor;

/**
 * A home-made {@code DirContextProcessor} for the LDAP Assertion control (RFC 4528, OID {@value #OID}): the server
 * performs the operation only if the target entry matches {@code (attribute=value)}, and fails it otherwise with
 * result code 122 (assertionFailed). It is checked atomically, on the server, so nothing can change in between.
 * <p>
 * Spring LDAP ships processors for paging and sorting only; this class shows how to add any other control
 * (Module 11.4). {@link AbstractRequestControlDirContextProcessor} adds the control in {@code preProcess}; the
 * value is the filter in BER, the binary encoding LDAP uses on the wire, written out by hand for this one case.
 */
public final class AssertionControlDirContextProcessor extends AbstractRequestControlDirContextProcessor {

    public static final String OID = "1.3.6.1.1.12";

    private final String attribute;
    private final String value;

    public AssertionControlDirContextProcessor(String attribute, String value) {
        this.attribute = Objects.requireNonNull(attribute, "attribute");
        this.value = Objects.requireNonNull(value, "value");
    }

    @Override
    public Control createRequestControl() {
        return new BasicControl(OID, true, equalityFilter(attribute, value));  // critical: never ignore it
    }

    @Override
    public void postProcess(DirContext ctx) {
        // The assertion control has no response control: a failed assertion is an error result instead.
    }

    /** BER for the filter {@code (attribute=value)}: [3] { OCTET STRING attribute, OCTET STRING value }. */
    static byte[] equalityFilter(String attribute, String value) {
        byte[] type = octetString(attribute.getBytes(StandardCharsets.UTF_8));
        byte[] assertion = octetString(value.getBytes(StandardCharsets.UTF_8));
        return tagged(0xA3, concat(type, assertion));  // 0xA3 = context-specific, constructed, tag 3 (equalityMatch)
    }

    private static byte[] octetString(byte[] content) {
        return tagged(0x04, content);
    }

    private static byte[] tagged(int tag, byte[] content) {
        if (content.length > 127) {
            throw new IllegalArgumentException("Filters longer than 127 bytes need the long length form");
        }
        var out = new ByteArrayOutputStream();
        out.write(tag);
        out.write(content.length);  // the short length form: one byte
        out.writeBytes(content);
        return out.toByteArray();
    }

    private static byte[] concat(byte[] first, byte[] second) {
        var out = new ByteArrayOutputStream();
        out.writeBytes(first);
        out.writeBytes(second);
        return out.toByteArray();
    }
}
