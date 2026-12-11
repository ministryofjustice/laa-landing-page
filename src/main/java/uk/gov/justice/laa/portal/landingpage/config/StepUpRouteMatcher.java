package uk.gov.justice.laa.portal.landingpage.config;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.util.UrlPathHelper;

public class StepUpRouteMatcher {

    public boolean matches(HttpServletRequest request) {
        String path = getApplicationPath(request);
        if (path.startsWith("/admin/silas-administration")) {
            return true;
        }
        return path.matches("/admin/firmDirectory/[^/]+/confirmation/?");
    }

    static String getApplicationPath(HttpServletRequest request) {
        if (request.getContextPath() != null) {
            try {
                String path = UrlPathHelper.defaultInstance.getPathWithinApplication(request);
                if (path != null) {
                    return path;
                }
            } catch (RuntimeException ignored) {
                // Fall back to decoding the URI below for minimal servlet implementations.
            }
        }

        String uri = request.getRequestURI();
        if (uri == null) {
            return "";
        }
        return URLDecoder.decode(uri, StandardCharsets.UTF_8);
    }
}