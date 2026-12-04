package uk.gov.justice.laa.portal.ssotest.validation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import uk.gov.justice.laa.portal.ssotest.TestTokens;
import uk.gov.justice.laa.portal.ssotest.config.SsoTestProperties;

class TokenValidatorTest {

    private final SsoTestProperties properties = new SsoTestProperties(TestTokens.CLIENT_ID, "secret", TestTokens.TENANT_ID,
            "https://example.org", List.of("openid"), List.of(), "TEST", Duration.ofSeconds(60));
    private final TokenValidator validator = new TokenValidator(properties, Clock.fixed(CheckTestSupport.NOW, ZoneOffset.UTC), token -> { });

    @Test
    void idTokenRunsAllChecksAndFlagsMissingEnrichment() {
        ValidationOutcome outcome = validator.validate(TokenKind.ID_TOKEN, TestTokens.decoded(TestTokens.idClaims(CheckTestSupport.NOW)));

        assertThat(outcome.checks()).extracting(CheckResult::name)
                .containsExactly("Signature", "Issuer (iss)", "Audience (aud)", "Expiry (exp, nbf, iat)", "Nonce", "Tenant (tid)", "SiLAS enrichment");
        assertThat(outcome.enrichmentMissing()).isTrue();
    }

    @Test
    void accessTokenForThisAppSkipsNonce() {
        Map<String, Object> claims = TestTokens.withSilasClaims(TestTokens.idClaims(CheckTestSupport.NOW));
        claims.put("aud", "api://" + TestTokens.CLIENT_ID);

        ValidationOutcome outcome = validator.validate(TokenKind.ACCESS_TOKEN, TestTokens.decoded(claims));

        assertThat(outcome.checks()).extracting(CheckResult::name).doesNotContain("Nonce");
        assertThat(outcome.checks()).extracting(CheckResult::status).doesNotContain(Status.FAIL);
        assertThat(outcome.enrichmentMissing()).isFalse();
    }

    @Test
    void accessTokenForAnotherAudienceIsNotValidated() {
        Map<String, Object> claims = TestTokens.idClaims(CheckTestSupport.NOW);
        claims.put("aud", "00000003-0000-0000-c000-000000000000");

        ValidationOutcome outcome = validator.validate(TokenKind.ACCESS_TOKEN, TestTokens.decoded(claims));

        assertThat(outcome.checks()).extracting(CheckResult::status).containsExactly(Status.NOT_VALIDATED, Status.INFO);
        assertThat(outcome.enrichmentMissing()).isFalse();
    }
}
