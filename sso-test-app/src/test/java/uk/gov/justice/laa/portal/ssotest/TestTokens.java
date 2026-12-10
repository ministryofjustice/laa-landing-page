package uk.gov.justice.laa.portal.ssotest;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

import tools.jackson.databind.json.JsonMapper;

import uk.gov.justice.laa.portal.ssotest.token.DecodedToken;
import uk.gov.justice.laa.portal.ssotest.token.TokenDecoder;

/**
 * Builds unsigned JWTs with synthetic claims for tests.
 */
public final class TestTokens {

    public static final String CLIENT_ID = "11111111-2222-3333-4444-555555555555";
    public static final String TENANT_ID = "99999999-8888-7777-6666-555555555555";
    public static final String OID = "3f2a0e11-0000-0000-0000-0000000091c4";
    public static final String KID = "test-kid-1";

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private TestTokens() {
    }

    public static Map<String, Object> idClaims(Instant now) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", "https://login.microsoftonline.com/" + TENANT_ID + "/v2.0");
        claims.put("aud", CLIENT_ID);
        claims.put("sub", "subject-123");
        claims.put("oid", OID);
        claims.put("tid", TENANT_ID);
        claims.put("ver", "2.0");
        claims.put("nonce", "hashed-nonce");
        claims.put("iat", now.getEpochSecond());
        claims.put("nbf", now.getEpochSecond());
        claims.put("exp", now.plusSeconds(3600).getEpochSecond());
        claims.put("email", "test.user@example.org");
        return claims;
    }

    public static Map<String, Object> withSilasClaims(Map<String, Object> claims) {
        Map<String, Object> enriched = new LinkedHashMap<>(claims);
        enriched.put("USER_NAME", "TESTUSER01");
        enriched.put("LAA_APP_ROLES", java.util.List.of("SSO_TEST_VIEWER"));
        enriched.put("LAA_ACCOUNTS", java.util.List.of("0A001A", "0A002B"));
        return enriched;
    }

    public static String jwt(Map<String, Object> claims) {
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("typ", "JWT");
        header.put("alg", "RS256");
        header.put("kid", KID);
        return encode(header) + "." + encode(claims) + ".c2lnbmF0dXJl";
    }

    public static DecodedToken decoded(Map<String, Object> claims) {
        return TokenDecoder.decode(jwt(claims)).orElseThrow();
    }

    private static String encode(Map<String, Object> json) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(MAPPER.writeValueAsString(json).getBytes(StandardCharsets.UTF_8));
    }
}
