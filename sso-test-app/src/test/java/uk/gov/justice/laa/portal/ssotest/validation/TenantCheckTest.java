package uk.gov.justice.laa.portal.ssotest.validation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

import uk.gov.justice.laa.portal.ssotest.TestTokens;

class TenantCheckTest {

    private final TenantCheck check = new TenantCheck();

    @Test
    void passesForExpectedTenant() {
        assertThat(check.check(CheckTestSupport.idContext(TestTokens.idClaims(CheckTestSupport.NOW))).status()).isEqualTo(Status.PASS);
    }

    @Test
    void failsForAnotherTenant() {
        Map<String, Object> claims = TestTokens.idClaims(CheckTestSupport.NOW);
        claims.put("tid", "another-tenant");

        assertThat(check.check(CheckTestSupport.idContext(claims)).status()).isEqualTo(Status.FAIL);
    }
}
