package uk.gov.justice.laa.portal.ssotest.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import uk.gov.justice.laa.portal.ssotest.TestTokens;

class EnrichmentCheckTest {

    private final EnrichmentCheck check = new EnrichmentCheck();

    @Test
    void reportsPresentWhenSilasClaimsExist() {
        var claims = TestTokens.withSilasClaims(TestTokens.idClaims(CheckTestSupport.NOW));

        CheckResult result = check.check(CheckTestSupport.idContext(claims));

        assertThat(result.status()).isEqualTo(Status.PRESENT);
        assertThat(result.detail()).startsWith("3 SiLAS claims");
    }

    @Test
    void reportsMissingWhenNoSilasClaimsExist() {
        assertThat(check.check(CheckTestSupport.idContext(TestTokens.idClaims(CheckTestSupport.NOW))).status()).isEqualTo(Status.MISSING);
    }
}
