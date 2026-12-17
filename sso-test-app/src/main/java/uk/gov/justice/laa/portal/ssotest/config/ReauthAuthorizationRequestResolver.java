package uk.gov.justice.laa.portal.ssotest.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Always asks Entra to show the sign-in prompt ({@code prompt=login}), so a tester can switch account.
 * When the request carries {@code reauth}, it also sets {@code max_age=0} to force a fresh authentication.
 */
public class ReauthAuthorizationRequestResolver implements OAuth2AuthorizationRequestResolver {

    public static final String REAUTH_PARAMETER = "reauth";

    private final DefaultOAuth2AuthorizationRequestResolver delegate;

    public ReauthAuthorizationRequestResolver(ClientRegistrationRepository repository, String authorizationRequestBaseUri) {
        this.delegate = new DefaultOAuth2AuthorizationRequestResolver(repository, authorizationRequestBaseUri);
    }

    @Override
    public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
        return customise(delegate.resolve(request), request);
    }

    @Override
    public OAuth2AuthorizationRequest resolve(HttpServletRequest request, String clientRegistrationId) {
        return customise(delegate.resolve(request, clientRegistrationId), request);
    }

    private OAuth2AuthorizationRequest customise(OAuth2AuthorizationRequest authorizationRequest, HttpServletRequest request) {
        if (authorizationRequest == null) {
            return null;
        }
        Map<String, Object> parameters = new LinkedHashMap<>(authorizationRequest.getAdditionalParameters());
        parameters.put("prompt", "login");
        if (request.getParameter(REAUTH_PARAMETER) != null) {
            parameters.put("max_age", "0");
        }
        return OAuth2AuthorizationRequest.from(authorizationRequest)
                .additionalParameters(parameters)
                .build();
    }
}
