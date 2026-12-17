package uk.gov.justice.laa.portal.ssotest.token;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import uk.gov.justice.laa.portal.ssotest.TestTokens;

class TokenDecoderTest {

    @Test
    void splitsHeaderPayloadAndSignature() {
        DecodedToken token = TestTokens.decoded(TestTokens.idClaims(Instant.now()));

        assertThat(token.headerValue("kid")).isEqualTo(TestTokens.KID);
        assertThat(token.claimAsString("oid")).isEqualTo(TestTokens.OID);
        assertThat(token.signature()).isEqualTo("c2lnbmF0dXJl");
        assertThat(token.payloadJson()).contains("\"oid\"");
    }

    @Test
    void returnsEmptyForOpaqueOrMalformedTokens() {
        assertThat(TokenDecoder.decode("opaque-token")).isEmpty();
        assertThat(TokenDecoder.decode("a.b.c")).isEmpty();
        assertThat(TokenDecoder.decode(null)).isEmpty();
    }

    @Test
    void groupsClaimsIntoStandardSilasAndOther() {
        Map<String, Object> claims = TestTokens.withSilasClaims(TestTokens.idClaims(Instant.now()));

        ClaimGroups.Grouped grouped = ClaimGroups.group(claims);

        assertThat(grouped.silasPresentCount()).isEqualTo(3);
        assertThat(grouped.silas()).filteredOn(ClaimGroups.ClaimRow::present).extracting(ClaimGroups.ClaimRow::name)
                .containsExactly("USER_NAME", "LAA_APP_ROLES", "LAA_ACCOUNTS");
        assertThat(grouped.silas()).filteredOn(row -> row.name().equals("CCCD_AGFS_ACCOUNTS")).singleElement()
                .satisfies(row -> assertThat(row.present()).isFalse());
        assertThat(grouped.other()).extracting(ClaimGroups.ClaimRow::name).containsExactlyInAnyOrder("nonce", "email");
        assertThat(grouped.standard()).filteredOn(row -> row.name().equals("exp")).singleElement()
                .satisfies(row -> assertThat(row.value()).endsWith("UTC (" + claims.get("exp") + ")"));
    }

    @Test
    void decodeReturnsOptionalOfDecodedToken() {
        Optional<DecodedToken> decoded = TokenDecoder.decode(TestTokens.jwt(Map.of("a", "b")));
        assertThat(decoded).isPresent();
    }
}
