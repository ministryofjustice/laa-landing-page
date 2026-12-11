package uk.gov.justice.laa.portal.landingpage.config;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import uk.gov.justice.laa.portal.landingpage.service.CurrentUserPermissionsService;
import uk.gov.justice.laa.portal.landingpage.service.LoginService;

/**
 * Custom OAuth2 authentication success handler that records the last successful SiLAS login
 * timestamp immediately after successful OAuth2 authentication.
 *
 * <p>The handler delegates to LoginService.recordSuccessfulLogin() which applies eligibility
 * checks before recording the timestamp.</p>
 */
@Component
@Slf4j
public class CustomAuthenticationSuccessHandler implements AuthenticationSuccessHandler {

    private final LoginService loginService;
    private final OAuth2AuthorizedClientRepository authorizedClientRepository;

    public CustomAuthenticationSuccessHandler(LoginService loginService,
                                               OAuth2AuthorizedClientRepository authorizedClientRepository) {
        this.loginService = loginService;
        this.authorizedClientRepository = authorizedClientRepository;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        HttpSession session = request.getSession(false);
        CurrentUserPermissionsService.clearPermissions(session);

        try {
            loginService.recordSuccessfulLogin(authentication);
        } catch (Exception ex) {
            log.error("Failed to record login timestamp", ex);
        }

        if (session != null && authentication instanceof OAuth2AuthenticationToken oauthToken) {
            OAuth2AuthorizedClient authorizedClient = authorizedClientRepository.loadAuthorizedClient(
                    oauthToken.getAuthorizedClientRegistrationId(), oauthToken, request);
            if (authorizedClient != null) {
                session.setAttribute("accessToken", authorizedClient.getAccessToken().getTokenValue());

                if (Boolean.TRUE.equals(session.getAttribute(
                        StepUpAuthenticationFilter.STEP_UP_CHALLENGE_PENDING))) {
                    session.removeAttribute(StepUpAuthenticationFilter.STEP_UP_CHALLENGE_PENDING);
                    session.setAttribute(StepUpAuthenticationFilter.STEP_UP_ATTEMPTED, Boolean.TRUE);
                }
            }
        }

        if (session != null) {
            Object returnTo = session.getAttribute(StepUpAuthenticationFilter.STEP_UP_RETURN_TO);
            if (returnTo instanceof String redirectUrl
                    && redirectUrl.startsWith("/")
                    && !redirectUrl.startsWith("//")) {
                response.sendRedirect(redirectUrl);
                return;
            }
        }

        response.sendRedirect("/home");
    }
}