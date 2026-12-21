package com.javanibble.operations;

import java.nio.charset.StandardCharsets;

import javax.naming.ldap.ExtendedRequest;
import javax.naming.ldap.ExtendedResponse;

/**
 * The "Who am I?" extended operation (RFC 4532, OID {@value #OID}): the server answers with the authorization
 * identity of the connection, such as {@code dn:cn=online-banking,ou=applications,dc=example,dc=bank}.
 * <p>
 * JNDI sends any extended operation through {@code LdapContext.extendedOperation}; Spring LDAP has no method for it,
 * which makes it the example for {@code ContextExecutor} in Module 15.1.
 */
public final class WhoAmIRequest implements ExtendedRequest {

    public static final String OID = "1.3.6.1.4.1.4203.1.11.3";

    @Override
    public String getID() {
        return OID;
    }

    @Override
    public byte[] getEncodedValue() {
        return null;  // the request has no value
    }

    @Override
    public ExtendedResponse createExtendedResponse(String id, byte[] berValue, int offset, int length) {
        String identity = berValue == null ? "" : new String(berValue, offset, length, StandardCharsets.UTF_8);
        return new Response(id, identity);
    }

    /** The answer: the identity as a string, empty for an anonymous connection. */
    public record Response(String id, String identity) implements ExtendedResponse {

        @Override
        public String getID() {
            return id;
        }

        @Override
        public byte[] getEncodedValue() {
            return identity.getBytes(StandardCharsets.UTF_8);
        }
    }
}
