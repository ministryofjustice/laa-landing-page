package uk.gov.justice.laa.portal.landingpage.config;

import java.time.Instant;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StepUpAuthenticationFilterTest {

    private JwtDecoder jwtDecoder;
    private StepUpAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        jwtDecoder = mock(JwtDecoder.class);
        filter = new StepUpAuthenticationFilter(
                new AcrsContextChecker(jwtDecoder),
                new StepUpRouteMatcher(),
                true,
                "c1");
    }

    @Test
    void protectsSilasAdministrationPaths() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/admin/silas-administration/app/123");
        assertTrue(filter.requiresStepUp(request));
    }

    @Test
    void protectsBulkDisableConfirmationPath() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/admin/firmDirectory/firm-123/confirmation");
        assertTrue(filter.requiresStepUp(request));
    }

    @Test
    void allowsRequestWhenAccessTokenContainsC1() {
        HttpSession session = mock(HttpSession.class);
        when(session.getAttribute("accessToken")).thenReturn("valid-token");
        Jwt jwt = Jwt.withTokenValue("valid-token")
                .header("alg", "RS256")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim("acrs", List.of("c1"))
                .build();
        when(jwtDecoder.decode("valid-token")).thenReturn(jwt);
        assertTrue(filter.accessTokenHasContext(session));
    }

    @Test
    void rejectsRequestWithoutC1() {
        HttpSession session = mock(HttpSession.class);
        when(session.getAttribute("accessToken")).thenReturn("valid-token");
        Jwt jwt = Jwt.withTokenValue("valid-token")
                .header("alg", "RS256")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim("acrs", List.of("other"))
                .build();
        when(jwtDecoder.decode("valid-token")).thenReturn(jwt);
        assertFalse(filter.accessTokenHasContext(session));
    }

    @Test
    void startsStepUpOnProtectedRouteWithoutContext() throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpSession session = mock(HttpSession.class);
        when(request.getRequestURI()).thenReturn("/admin/silas-administration");
        when(request.getSession(false)).thenReturn(session);
        when(request.getSession(true)).thenReturn(session);
        HttpServletResponse response = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        filter.doFilter(request, response, chain);
        verify(response).sendRedirect("/oauth2/authorization/azure");
    }

    @Test
    void protectsEncodedSilasAdministrationPath() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/admin/silas%2Dadministration/app/123");
        assertTrue(filter.requiresStepUp(request));
    }

    @Test
    void protectsEncodedBulkDisableConfirmationPath() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/admin/firmDirectory/firm-123/conf%69rmation");
        assertTrue(filter.requiresStepUp(request));
    }

    @Test
    void pendingChallengeDoesNotTriggerFailedAuthentication() throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpSession session = mock(HttpSession.class);

        when(request.getRequestURI()).thenReturn("/admin/silas-administration");
        when(request.getSession(false)).thenReturn(session);
        when(request.getSession(true)).thenReturn(session);
        when(session.getAttribute(StepUpAuthenticationFilter.STEP_UP_CHALLENGE_PENDING))
                .thenReturn(Boolean.TRUE);

        HttpServletResponse response = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(response).sendRedirect("/oauth2/authorization/azure");
        verify(session, org.mockito.Mockito.never())
                .removeAttribute(StepUpAuthenticationFilter.STEP_UP_CLAIMS);
    }

    @Test
    void postReorderCheckAnswersContinuesAtGetReorderPage() throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpSession session = mock(HttpSession.class);

        when(request.getMethod()).thenReturn("POST");
        when(request.getRequestURI())
                .thenReturn("/admin/silas-administration/apps/reorder/check-answers");
        when(request.getSession(false)).thenReturn(null);
        when(request.getSession(true)).thenReturn(session);

        HttpServletResponse response = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(session).setAttribute(
                StepUpAuthenticationFilter.STEP_UP_RETURN_TO,
                "/admin/silas-administration/apps/reorder");
    }
}