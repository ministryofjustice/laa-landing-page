package uk.gov.justice.laa.portal.ssotest.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

import uk.gov.justice.laa.portal.ssotest.TestTokens;

class EntraClientConfigTest {

    @Test
    void redirectUriWithoutContextPath() {
        assertThat(EntraClientConfig.redirectUri("https://sso-test.example.org"))
                .isEqualTo("https://sso-test.example.org/login/oauth2/code/azure");
    }

    @Test
    void redirectUriKeepsContextPathAndIgnoresTrailingSlash() {
        assertThat(EntraClientConfig.redirectUri("https://silas.example.org/sso-test/"))
                .isEqualTo("https://silas.example.org/sso-test/login/oauth2/code/azure");
    }

    @Test
    void registrationUsesTenantEndpointsAndIssuer() {
        var properties = new SsoTestProperties(TestTokens.CLIENT_ID, "secret", TestTokens.TENANT_ID, "https://silas.example.org/sso-test",
                List.of("openid", "profile"), List.of(), "TEST", Duration.ofSeconds(60));

        var registration = new EntraClientConfig().clientRegistrationRepository(properties).findByRegistrationId("azure");

        assertThat(registration.getRedirectUri()).isEqualTo("https://silas.example.org/sso-test/login/oauth2/code/azure");
        assertThat(registration.getProviderDetails().getAuthorizationUri())
                .isEqualTo("https://login.microsoftonline.com/" + TestTokens.TENANT_ID + "/oauth2/v2.0/authorize");
        assertThat(registration.getProviderDetails().getIssuerUri())
                .isEqualTo("https://login.microsoftonline.com/" + TestTokens.TENANT_ID + "/v2.0");
        assertThat(registration.getScopes()).containsExactlyInAnyOrder("openid", "profile");
    }

    @Test
    void sign_inAlwaysPromptsForLoginAndReauthForcesFreshAuthentication() {
        var properties = new SsoTestProperties(TestTokens.CLIENT_ID, "secret", TestTokens.TENANT_ID, "https://silas.example.org",
                List.of("openid"), List.of(), "TEST", Duration.ofSeconds(60));
        ClientRegistrationRepository repository = new EntraClientConfig().clientRegistrationRepository(properties);
        var resolver = new ReauthAuthorizationRequestResolver(repository, "/oauth2/authorization");

        OAuth2AuthorizationRequest plain = resolver.resolve(request(false));
        OAuth2AuthorizationRequest reauth = resolver.resolve(request(true));

        assertThat(plain.getAdditionalParameters()).containsEntry("prompt", "login").doesNotContainKey("max_age");
        assertThat(reauth.getAdditionalParameters()).containsEntry("prompt", "login").containsEntry("max_age", "0");
        assertThat(plain.getAuthorizationRequestUri()).contains("prompt=login").doesNotContain("max_age");
        assertThat(reauth.getAuthorizationRequestUri()).contains("prompt=login").contains("max_age=0");
    }

    private static MockHttpServletRequest request(boolean reauth) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth2/authorization/azure");
        request.setServletPath("/oauth2/authorization/azure");
        if (reauth) {
            request.setParameter(ReauthAuthorizationRequestResolver.REAUTH_PARAMETER, "true");
        }
        return request;
    }
}
