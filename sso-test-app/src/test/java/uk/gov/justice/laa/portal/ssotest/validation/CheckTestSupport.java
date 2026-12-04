package uk.gov.justice.laa.portal.ssotest.validation;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import uk.gov.justice.laa.portal.ssotest.TestTokens;

final class CheckTestSupport {

    static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    private CheckTestSupport() {
    }

    static TokenContext context(TokenKind kind, Map<String, Object> claims) {
        return new TokenContext(kind, TestTokens.decoded(claims), TestTokens.CLIENT_ID, TestTokens.TENANT_ID, Duration.ofSeconds(60), NOW);
    }

    static TokenContext idContext(Map<String, Object> claims) {
        return context(TokenKind.ID_TOKEN, claims);
    }
}
