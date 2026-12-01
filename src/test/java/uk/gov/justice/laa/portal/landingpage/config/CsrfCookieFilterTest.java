package uk.gov.justice.laa.portal.landingpage.config;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfToken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsrfCookieFilterTest {

    private final CsrfFilter csrfFilter = new CsrfFilter(CookieCsrfTokenRepository.withHttpOnlyFalse());
    private final CsrfCookieFilter cookieFilter = new CsrfCookieFilter();

    @Test
    void issuesCookieBeforeRenderingCommitsResponseAndAcceptsFormSubmission() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/form");
        MockHttpServletResponse response = new MockHttpServletResponse();
        String[] formToken = new String[1];

        csrfFilter.doFilter(request, response, (csrfRequest, csrfResponse) ->
                cookieFilter.doFilter(csrfRequest, csrfResponse, (viewRequest, viewResponse) -> {
                    assertThat(response.getCookie("XSRF-TOKEN")).isNotNull();
                    assertThat(response.isCommitted()).isFalse();
                    viewResponse.getWriter().write("x".repeat(16384));
                    viewResponse.flushBuffer();
                    formToken[0] = ((CsrfToken) viewRequest.getAttribute(CsrfToken.class.getName())).getToken();
                }));

        assertThat(response.isCommitted()).isTrue();
        MockHttpServletRequest post = new MockHttpServletRequest("POST", "/form");
        post.setCookies(response.getCookie("XSRF-TOKEN"));
        post.setParameter("_csrf", formToken[0]);
        boolean[] submitted = new boolean[1];
        csrfFilter.doFilter(post, new MockHttpServletResponse(), (req, res) -> submitted[0] = true);
        assertTrue(submitted[0]);
    }

    @Test
    void preservesExistingCookie() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/form");
        request.setCookies(new Cookie("XSRF-TOKEN", "existing-token"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        csrfFilter.doFilter(request, response, (req, res) ->
                cookieFilter.doFilter(req, res, (viewRequest, viewResponse) -> { }));

        assertThat(response.getCookie("XSRF-TOKEN")).isNull();
    }

    @Test
    void rejectsSubmissionWithoutCsrfCookie() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/form");
        request.setParameter("_csrf", "untrusted-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        csrfFilter.doFilter(request, response, (req, res) -> {
            throw new AssertionError("Invalid submission must not reach the application");
        });

        assertThat(response.getStatus()).isEqualTo(403);
    }
}
