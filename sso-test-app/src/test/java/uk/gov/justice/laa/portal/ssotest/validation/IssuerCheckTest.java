package uk.gov.justice.laa.portal.ssotest.validation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

import uk.gov.justice.laa.portal.ssotest.TestTokens;

class IssuerCheckTest {

    private final IssuerCheck check = new IssuerCheck();

    @Test
    void passesForV2Issuer() {
        assertThat(check.check(CheckTestSupport.idContext(TestTokens.idClaims(CheckTestSupport.NOW))).status()).isEqualTo(Status.PASS);
    }

    @Test
    void passesForV1IssuerOnV1Token() {
        Map<String, Object> claims = TestTokens.idClaims(CheckTestSupport.NOW);
        claims.put("ver", "1.0");
        claims.put("iss", "https://sts.windows.net/" + TestTokens.TENANT_ID + "/");

        assertThat(check.check(CheckTestSupport.context(TokenKind.ACCESS_TOKEN, claims)).status()).isEqualTo(Status.PASS);
    }

    @Test
    void failsWhenV2IssuerIsUsedOnV1Token() {
        Map<String, Object> claims = TestTokens.idClaims(CheckTestSupport.NOW);
        claims.put("ver", "1.0");

        CheckResult result = check.check(CheckTestSupport.context(TokenKind.ACCESS_TOKEN, claims));

        assertThat(result.status()).isEqualTo(Status.FAIL);
        assertThat(result.detail()).contains("https://sts.windows.net/" + TestTokens.TENANT_ID + "/");
    }

    @Test
    void failsForAnotherTenant() {
        Map<String, Object> claims = TestTokens.idClaims(CheckTestSupport.NOW);
        claims.put("iss", "https://login.microsoftonline.com/other/v2.0");

        assertThat(check.check(CheckTestSupport.idContext(claims)).status()).isEqualTo(Status.FAIL);
    }
}
