package uk.gov.justice.laa.portal.ssotest.validation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

import uk.gov.justice.laa.portal.ssotest.TestTokens;

class TimeCheckTest {

    private final TimeCheck check = new TimeCheck();

    @Test
    void passesForCurrentToken() {
        CheckResult result = check.check(CheckTestSupport.idContext(TestTokens.idClaims(CheckTestSupport.NOW)));

        assertThat(result.status()).isEqualTo(Status.PASS);
        assertThat(result.detail()).contains("60 min").contains("skew 60 s");
    }

    @Test
    void failsWhenExpiredBeyondSkew() {
        Map<String, Object> claims = TestTokens.idClaims(CheckTestSupport.NOW.minusSeconds(7200));

        CheckResult result = check.check(CheckTestSupport.idContext(claims));

        assertThat(result.status()).isEqualTo(Status.FAIL);
        assertThat(result.detail()).startsWith("Expired");
    }

    @Test
    void warnsWhenExpiredButWithinSkew() {
        Map<String, Object> claims = TestTokens.idClaims(CheckTestSupport.NOW);
        claims.put("exp", CheckTestSupport.NOW.minusSeconds(30).getEpochSecond());

        CheckResult result = check.check(CheckTestSupport.idContext(claims));

        assertThat(result.status()).isEqualTo(Status.WARN);
        assertThat(result.detail()).startsWith("Expired 30 s ago").contains("Sign in again");
    }

    @Test
    void failsWhenNotValidYet() {
        Map<String, Object> claims = TestTokens.idClaims(CheckTestSupport.NOW);
        claims.put("nbf", CheckTestSupport.NOW.plusSeconds(600).getEpochSecond());

        assertThat(check.check(CheckTestSupport.idContext(claims)).detail()).startsWith("Not valid yet");
    }

    @Test
    void failsWhenIssuedInTheFuture() {
        Map<String, Object> claims = TestTokens.idClaims(CheckTestSupport.NOW);
        claims.put("iat", CheckTestSupport.NOW.plusSeconds(600).getEpochSecond());
        claims.remove("nbf");

        assertThat(check.check(CheckTestSupport.idContext(claims)).detail()).startsWith("Issued in the future");
    }

    @Test
    void failsWithoutExpiry() {
        Map<String, Object> claims = TestTokens.idClaims(CheckTestSupport.NOW);
        claims.remove("exp");

        assertThat(check.check(CheckTestSupport.idContext(claims)).status()).isEqualTo(Status.FAIL);
    }
}
