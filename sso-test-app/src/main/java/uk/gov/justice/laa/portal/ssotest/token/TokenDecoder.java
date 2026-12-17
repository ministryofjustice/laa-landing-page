package uk.gov.justice.laa.portal.ssotest.token;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Splits and decodes a JWT without verifying it. Verification is a separate step so that decoding still works
 * for tokens that fail validation.
 */
public final class TokenDecoder {

    private static final JsonMapper MAPPER = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() { };

    private TokenDecoder() {
    }

    /**
     * Returns empty when the value is not a three-part JWT with JSON header and payload, for example an opaque token.
     */
    public static Optional<DecodedToken> decode(String token) {
        if (token == null) {
            return Optional.empty();
        }
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3) {
            return Optional.empty();
        }
        try {
            Map<String, Object> header = readJson(parts[0]);
            Map<String, Object> payload = readJson(parts[1]);
            return Optional.of(new DecodedToken(token, header, payload, MAPPER.writeValueAsString(header),
                    MAPPER.writeValueAsString(payload), parts[2]));
        } catch (IllegalArgumentException | tools.jackson.core.JacksonException e) {
            return Optional.empty();
        }
    }

    public static String toJson(Object value) {
        return MAPPER.writeValueAsString(value);
    }

    private static Map<String, Object> readJson(String base64Url) {
        byte[] bytes = Base64.getUrlDecoder().decode(base64Url);
        return MAPPER.readValue(new String(bytes, StandardCharsets.UTF_8), MAP_TYPE);
    }
}
