package uk.gov.justice.laa.portal.landingpage.config.jwt;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/*
 * JWT Decoder configuration for production environment
 * Provides a secure JWT decoder that validates token signature, issuer, and audience
 */
@Slf4j
@Configuration
@Profile({"prod"})
public class ProdJwtDecoderConfig {

    @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}")
    private String issuerUri;

    @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}")
    private String jwkSetUri;

    @Value("${spring.security.oauth2.resourceserver.jwt.audience}")
    private String audience;

    @Value("${step-up.resource.issuer-uri:https://login.microsoftonline.com/${AZURE_TENANT_ID}/v2.0}")
    private String stepUpIssuerUri;

    @Value("${step-up.resource.jwk-set-uri:https://login.microsoftonline.com/${AZURE_TENANT_ID}/discovery/v2.0/keys}")
    private String stepUpJwkSetUri;

    @Value("${step-up.resource.audience:${AZURE_CLIENT_ID}}")
    private String stepUpAudience;

    @Bean
    @Primary
    public JwtDecoder jwtDecoder() {
        log.debug("JWT Configuration - Issuer URI: {}, JWK Set URI: {}, Audience: {}",
                issuerUri, jwkSetUri, audience);

        try {
            OAuth2TokenValidator<Jwt> audienceValidator = new AudienceValidator(audience);
            OAuth2TokenValidator<Jwt> timestampValidator = new JwtTimestampValidator();
            OAuth2TokenValidator<Jwt> withIssuer = JwtValidators.createDefaultWithIssuer(issuerUri);

            NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
            jwtDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                    withIssuer, audienceValidator, timestampValidator));
            return jwtDecoder;
        } catch (Exception e) {
            log.error("Failed to create JWT Decoder: {}", e.getMessage(), e);
            throw new RuntimeException("JWT Decoder configuration failed", e);
        }
    }

    @Bean("stepUpJwtDecoder")
    public JwtDecoder stepUpJwtDecoder() {
        log.debug("Step-up JWT Configuration - Issuer URI: {}, JWK Set URI: {}, Audience: {}",
                stepUpIssuerUri, stepUpJwkSetUri, stepUpAudience);

        try {
            OAuth2TokenValidator<Jwt> audienceValidator = new AudienceValidator(stepUpAudience);
            OAuth2TokenValidator<Jwt> timestampValidator = new JwtTimestampValidator();
            OAuth2TokenValidator<Jwt> withIssuer = JwtValidators.createDefaultWithIssuer(stepUpIssuerUri);

            NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder.withJwkSetUri(stepUpJwkSetUri).build();
            jwtDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                    withIssuer, audienceValidator, timestampValidator));
            return jwtDecoder;
        } catch (Exception e) {
            log.error("Failed to create step-up JWT Decoder: {}", e.getMessage(), e);
            throw new RuntimeException("Step-up JWT Decoder configuration failed", e);
        }
    }
}