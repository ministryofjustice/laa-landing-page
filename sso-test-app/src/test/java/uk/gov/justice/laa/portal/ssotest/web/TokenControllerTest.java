package uk.gov.justice.laa.portal.ssotest.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Client;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import uk.gov.justice.laa.portal.ssotest.TestTokens;
import uk.gov.justice.laa.portal.ssotest.validation.SignatureVerifier;

@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
@TestPropertySource(properties = {
    "AZURE_CLIENT_ID=" + TestTokens.CLIENT_ID,
    "AZURE_CLIENT_SECRET=test-secret",
    "AZURE_TENANT_ID=" + TestTokens.TENANT_ID,
    "BASE_URL=http://localhost",
    "ALLOWED_OIDS=" + TestTokens.OID,
    "LOG_LEVEL=DEBUG"
})
class TokenControllerTest {

    private static final String OTHER_OID = "ffffffff-0000-0000-0000-000000000000";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SignatureVerifier signatureVerifier;

    private final String idToken = TestTokens.jwt(TestTokens.withSilasClaims(TestTokens.idClaims(Instant.now())));
    private final String accessToken = TestTokens.jwt(Map.of("aud", "00000003-0000-0000-c000-000000000000", "ver", "1.0",
            "exp", Instant.now().plusSeconds(3600).getEpochSecond()));

    private RequestPostProcessor signedInAs(String oid) {
        return request -> {
            request = oidcLogin().idToken(token -> token.tokenValue(idToken).claims(claims -> {
                claims.putAll(TestTokens.withSilasClaims(TestTokens.idClaims(Instant.now())));
                claims.put("oid", oid);
                for (String name : new String[] {"iat", "nbf", "exp"}) {
                    claims.put(name, Instant.ofEpochSecond(((Number) claims.get(name)).longValue()));
                }
            })).postProcessRequest(request);
            return oauth2Client("azure").accessToken(new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, accessToken,
                    Instant.now(), Instant.now().plusSeconds(3600))).postProcessRequest(request);
        };
    }

    @Test
    void unauthenticatedUserIsSentToEntra() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/oauth2/authorization/azure"));
    }

    @Test
    void healthEndpointIsOpenForProbes() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void allowedUserSeesBothTokensAndDiagnostics() throws Exception {
        mockMvc.perform(get("/").with(signedInAs(TestTokens.OID)))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("SSO claim check")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("TESTUSER01")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("1. ID token")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("2. Access token")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("NOT VALIDATED")));
    }

    @Test
    void pageSendsRequiredSecurityHeaders() throws Exception {
        mockMvc.perform(get("/").with(signedInAs(TestTokens.OID)))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(header().string("Content-Security-Policy", org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("default-src 'none'"),
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("unsafe-inline")))))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"));
    }

    @Test
    void userNotOnTheAllowlistIsForbiddenAndSeesNoTokens() throws Exception {
        mockMvc.perform(get("/").with(signedInAs(OTHER_OID)))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/access-denied"));
    }

    @Test
    void csrfFailureReturnsForbiddenWithoutForwardingToTheUserPage() throws Exception {
        mockMvc.perform(post("/logout").with(signedInAs(TestTokens.OID)))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl(null));
    }

    @Test
    void accessDeniedPageShowsTheUsersOidButNoTokens() throws Exception {
        mockMvc.perform(get("/access-denied").with(signedInAs(TestTokens.OID)))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("You do not have access")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(TestTokens.OID)))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("TESTUSER01"))));
    }

    @Test
    void tokensAndClaimValuesAreNeverLogged(CapturedOutput output) throws Exception {
        mockMvc.perform(get("/").with(signedInAs(TestTokens.OID))).andExpect(status().isOk());
        mockMvc.perform(get("/").with(signedInAs(OTHER_OID))).andExpect(status().isForbidden());

        assertThat(output.getAll())
                .doesNotContain(idToken, accessToken, idToken.split("\\.")[1], "TESTUSER01", "test.user@example.org", "SSO_TEST_VIEWER", TestTokens.OID);
    }
}
