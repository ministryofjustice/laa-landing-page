package uk.gov.justice.laa.portal.ssotest.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.BadJwtException;

import uk.gov.justice.laa.portal.ssotest.TestTokens;

class SignatureCheckTest {

    @Test
    void passesWhenVerifierAcceptsTheToken() {
        CheckResult result = new SignatureCheck(token -> { }).check(CheckTestSupport.idContext(TestTokens.idClaims(CheckTestSupport.NOW)));

        assertThat(result.status()).isEqualTo(Status.PASS);
        assertThat(result.detail()).contains("kid=" + TestTokens.KID);
    }

    @Test
    void failsWhenVerifierRejectsTheToken() {
        SignatureVerifier rejecting = token -> {
            throw new BadJwtException("Signed JWT rejected: Invalid signature");
        };

        CheckResult result = new SignatureCheck(rejecting).check(CheckTestSupport.idContext(TestTokens.idClaims(CheckTestSupport.NOW)));

        assertThat(result.status()).isEqualTo(Status.FAIL);
        assertThat(result.detail()).contains("Invalid signature");
    }

    @Test
    void failureDetailDoesNotContainTheToken() {
        var context = CheckTestSupport.idContext(TestTokens.idClaims(CheckTestSupport.NOW));
        SignatureVerifier rejecting = token -> {
            throw new BadJwtException("bad");
        };

        assertThat(new SignatureCheck(rejecting).check(context).detail()).doesNotContain(context.token().raw());
    }
}
