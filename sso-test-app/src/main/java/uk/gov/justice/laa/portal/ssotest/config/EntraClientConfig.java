package uk.gov.justice.laa.portal.ssotest.config;

import java.time.Clock;
import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import uk.gov.justice.laa.portal.ssotest.validation.SignatureVerifier;

/**
 * Entra client registration and token verification beans. The registration is built in code so that startup
 * needs no network call, while still carrying the issuer so Spring validates the ID token issuer.
 */
@Configuration
public class EntraClientConfig {

    public static final String REGISTRATION_ID = "azure";

    private static final String LOGIN_BASE = "https://login.microsoftonline.com/";

    @Bean
    public ClientRegistrationRepository clientRegistrationRepository(SsoTestProperties properties) {
        String tenantBase = LOGIN_BASE + properties.tenantId();
        ClientRegistration registration = ClientRegistration.withRegistrationId(REGISTRATION_ID)
                .clientId(properties.clientId())
                .clientSecret(properties.clientSecret())
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri(redirectUri(properties.baseUrl()))
                .scope(properties.scopes())
                .authorizationUri(tenantBase + "/oauth2/v2.0/authorize")
                .tokenUri(tenantBase + "/oauth2/v2.0/token")
                .jwkSetUri(tenantBase + "/discovery/v2.0/keys")
                .issuerUri(tenantBase + "/v2.0")
                .userNameAttributeName("oid")
                .clientName("Microsoft Entra ID")
                .build();
        return new InMemoryClientRegistrationRepository(List.of(registration));
    }

    /**
     * Builds the redirect URI registered in Entra. The base URL includes any context path.
     */
    public static String redirectUri(String baseUrl) {
        String trimmed = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return trimmed + "/login/oauth2/code/" + REGISTRATION_ID;
    }

    /**
     * Verifies signatures only, against the tenant's published keys. Claim checks are reported separately so
     * each result can be shown on its own.
     */
    @Bean
    public SignatureVerifier signatureVerifier(SsoTestProperties properties) {
        JwtDecoder decoder = signatureOnlyDecoder(properties.tenantId());
        return token -> decoder.decode(token);
    }

    private static JwtDecoder signatureOnlyDecoder(String tenantId) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withJwkSetUri(LOGIN_BASE + tenantId + "/discovery/v2.0/keys")
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();
        decoder.setJwtValidator(token -> OAuth2TokenValidatorResult.success());
        return decoder;
    }

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
