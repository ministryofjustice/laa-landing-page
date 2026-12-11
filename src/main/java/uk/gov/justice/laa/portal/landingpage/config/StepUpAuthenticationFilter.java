package uk.gov.justice.laa.portal.landingpage.config;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.filter.OncePerRequestFilter;

public class StepUpAuthenticationFilter extends OncePerRequestFilter {

    public static final String STEP_UP_CLAIMS = "stepUpClaims";
    public static final String STEP_UP_RETURN_TO = "stepUpReturnTo";
    public static final String STEP_UP_ATTEMPTED = "stepUpAttempted";
    public static final String STEP_UP_CHALLENGE_PENDING = "stepUpChallengePending";

    private final AcrsContextChecker acrsContextChecker;
    private final StepUpRouteMatcher routeMatcher;
    private final boolean enabled;
    private final String authenticationContext;

    public StepUpAuthenticationFilter(AcrsContextChecker acrsContextChecker,
                                      StepUpRouteMatcher routeMatcher,
                                      boolean enabled,
                                      String authenticationContext) {
        this.acrsContextChecker = acrsContextChecker;
        this.routeMatcher = routeMatcher;
        this.enabled = enabled;
        this.authenticationContext = authenticationContext;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (!enabled || !routeMatcher.matches(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        HttpSession session = request.getSession(false);
        if (session != null && accessTokenHasContext(session)) {
            clearStepUpSession(session);
            filterChain.doFilter(request, response);
            return;
        }

        if (session != null && Boolean.TRUE.equals(session.getAttribute(STEP_UP_ATTEMPTED))) {
            clearStepUpSession(session);
            response.sendRedirect("/step-up-failed");
            return;
        }

        if (session != null
                && Boolean.TRUE.equals(session.getAttribute(STEP_UP_CHALLENGE_PENDING))) {
            response.sendRedirect("/oauth2/authorization/azure");
            return;
        }

        HttpSession stepUpSession = request.getSession(true);
        stepUpSession.setAttribute(STEP_UP_CHALLENGE_PENDING, Boolean.TRUE);
        stepUpSession.setAttribute(STEP_UP_RETURN_TO, getReturnTo(request));
        stepUpSession.setAttribute(STEP_UP_CLAIMS,
                "{\"access_token\":{\"acrs\":{\"essential\":true,\"value\":\""
                        + authenticationContext + "\"}}}");

        response.sendRedirect("/oauth2/authorization/azure");
    }

    boolean requiresStepUp(HttpServletRequest request) {
        return routeMatcher.matches(request);
    }

    boolean accessTokenHasContext(HttpSession session) {
        Object tokenValue = session.getAttribute("accessToken");
        return tokenValue instanceof String accessToken
                && acrsContextChecker.hasContext(accessToken, authenticationContext);
    }

    private String getReturnTo(HttpServletRequest request) {
        String uri = StepUpRouteMatcher.getApplicationPath(request);

        if (!"GET".equalsIgnoreCase(request.getMethod())
                && !"HEAD".equalsIgnoreCase(request.getMethod())) {
            if (uri.matches("/admin/silas-administration/apps/reorder/check-answers/?")) {
                return "/admin/silas-administration/apps/reorder";
            }
            if (uri.matches("/admin/firmDirectory/[^/]+/confirmation/?")) {
                return uri.endsWith("/") ? uri.substring(0, uri.length() - 1) : uri;
            }
            if (uri.startsWith("/admin/silas-administration")) {
                return "/admin/silas-administration";
            }
            if (uri.startsWith("/admin/firmDirectory")) {
                return "/admin/firmDirectory";
            }
        }

        if (uri.matches("/admin/firmDirectory/[^/]+/confirmation/?")) {
            return uri.endsWith("/") ? uri.substring(0, uri.length() - 1) : uri;
        }

        String queryString = request.getQueryString();
        return queryString == null || queryString.isBlank()
                ? uri
                : uri + "?" + queryString;
    }

    private void clearStepUpSession(HttpSession session) {
        session.removeAttribute(STEP_UP_ATTEMPTED);
        session.removeAttribute(STEP_UP_CHALLENGE_PENDING);
        session.removeAttribute(STEP_UP_CLAIMS);
        session.removeAttribute(STEP_UP_RETURN_TO);
    }
}