package uk.gov.justice.laa.portal.landingpage.config;

import jakarta.servlet.http.HttpServletRequest;

public class StepUpRouteMatcher {

    public boolean matches(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (uri.startsWith("/admin/silas-administration")) {
            return true;
        }
        return uri.matches("/admin/firmDirectory/[^/]+/confirmation/?");
    }
}
