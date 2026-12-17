package uk.gov.justice.laa.portal.ssotest.validation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

import uk.gov.justice.laa.portal.ssotest.TestTokens;

class NonceCheckTest {

    private final NonceCheck check = new NonceCheck();

    @Test
    void passesWhenNonceIsPresent() {
        assertThat(check.check(CheckTestSupport.idContext(TestTokens.idClaims(CheckTestSupport.NOW))).status()).isEqualTo(Status.PASS);
    }

    @Test
    void failsWhenNonceIsMissing() {
        Map<String, Object> claims = TestTokens.idClaims(CheckTestSupport.NOW);
        claims.remove("nonce");

        assertThat(check.check(CheckTestSupport.idContext(claims)).status()).isEqualTo(Status.FAIL);
    }
}
