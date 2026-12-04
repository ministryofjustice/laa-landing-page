package uk.gov.justice.laa.portal.ssotest.validation;

import java.time.Duration;
import java.time.Instant;

import uk.gov.justice.laa.portal.ssotest.token.DecodedToken;

/**
 * Everything a check needs: the token and what it is expected to match.
 */
public record TokenContext(TokenKind kind, DecodedToken token, String clientId, String tenantId, Duration clockSkew, Instant now) {
}
