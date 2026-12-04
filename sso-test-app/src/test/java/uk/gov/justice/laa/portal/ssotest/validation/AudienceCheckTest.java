package uk.gov.justice.laa.portal.ssotest.validation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import uk.gov.justice.laa.portal.ssotest.TestTokens;

class AudienceCheckTest {

    private final AudienceCheck check = new AudienceCheck();

    @Test
    void passesWhenAudienceIsTheClientId() {
        assertThat(check.check(CheckTestSupport.idContext(TestTokens.idClaims(CheckTestSupport.NOW))).status()).isEqualTo(Status.PASS);
    }

    @Test
    void passesForApiUriAndArrayAudiences() {
        Map<String, Object> claims = TestTokens.idClaims(CheckTestSupport.NOW);
        claims.put("aud", List.of("other", "api://" + TestTokens.CLIENT_ID));

        assertThat(check.check(CheckTestSupport.context(TokenKind.ACCESS_TOKEN, claims)).status()).isEqualTo(Status.PASS);
    }

    @Test
    void failsForAnotherAudience() {
        Map<String, Object> claims = TestTokens.idClaims(CheckTestSupport.NOW);
        claims.put("aud", "00000003-0000-0000-c000-000000000000");

        assertThat(check.check(CheckTestSupport.idContext(claims)).status()).isEqualTo(Status.FAIL);
    }
}
