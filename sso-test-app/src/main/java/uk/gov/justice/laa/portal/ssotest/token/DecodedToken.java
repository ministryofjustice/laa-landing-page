package uk.gov.justice.laa.portal.ssotest.token;

import java.util.Map;

/**
 * A JWT split into its three parts. The signature is kept as the original base64url text.
 */
public record DecodedToken(String raw, Map<String, Object> header, Map<String, Object> payload,
                           String headerJson, String payloadJson, String signature) {

    public String headerValue(String name) {
        Object value = header.get(name);
        return value == null ? null : value.toString();
    }

    public String claimAsString(String name) {
        Object value = payload.get(name);
        return value == null ? null : value.toString();
    }
}
