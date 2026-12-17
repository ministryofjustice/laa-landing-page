package uk.gov.justice.laa.portal.ssotest.validation;

import org.springframework.security.oauth2.jwt.JwtException;

/**
 * Verifies a token signature against the published signing keys. Implementations must throw when the
 * signature or key is invalid, and must not check any claims.
 */
@FunctionalInterface
public interface SignatureVerifier {

    void verify(String token) throws JwtException;
}
