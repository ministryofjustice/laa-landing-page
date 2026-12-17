package uk.gov.justice.laa.portal.landingpage.config.jwt;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * JWT Decoder configuration for development environments
 * Provides a permissive JWT decoder that accepts any token for easier local testing
 */
@Configuration
@Profile({"dev", "local", "test", "playwright"})
public class DevJwtDecoderConfig {

    /**
     * For development and testing environments, provide a JwtDecoder that accepts any token
     * This should NOT be used in production
     */
    @Bean("testJwtDecoder")
    @Primary
    public JwtDecoder jwtDecoder() {
        return token -> {
            try {
                System.out.println("Using development JWT decoder with token: " + token.substring(0, Math.min(10, token.length())) + "...");
                // Create a dummy JWT with some standard claims
                return Jwt.withTokenValue(token)
                    .header("alg", "none")
                    .claim("sub", "user")
                    .claim("roles", "USER")
                    .claim("scope", "read")
                    .issuedAt(Instant.now())
                    .expiresAt(Instant.now().plusSeconds(3600))
                    .build();
            } catch (Exception e) {
                System.err.println("Error in development JWT decoder: " + e.getMessage());
                throw new RuntimeException("Error creating JWT", e);
            }
        };
    }

    @Bean("stepUpJwtDecoder")
    public JwtDecoder stepUpJwtDecoder() {
        ObjectMapper objectMapper = new ObjectMapper();
        return token -> {
            try {
                Object acrs = extractAcrs(token, objectMapper);
                Jwt.Builder builder = Jwt.withTokenValue(token)
                        .header("alg", "none")
                        .issuedAt(Instant.now())
                        .expiresAt(Instant.now().plusSeconds(3600));
                builder.claim("acrs", acrs == null ? List.of("c1") : acrs);
                return builder.build();
            } catch (Exception e) {
                throw new RuntimeException("Error creating step-up JWT", e);
            }
        };
    }

    private Object extractAcrs(String token, ObjectMapper objectMapper) {
        if (token == null) {
            throw new IllegalArgumentException("Token must not be null");
        }
        try {
            String[] segments = token.split("\\.");
            if (segments.length < 2) {
                return null;
            }
            byte[] payload = Base64.getUrlDecoder().decode(segments[1]);
            Map<String, Object> claims = objectMapper.readValue(
                    new String(payload, StandardCharsets.UTF_8),
                    new TypeReference<Map<String, Object>>() { });
            return claims.get("acrs");
        } catch (Exception ignored) {
            return null;
        }
    }
}