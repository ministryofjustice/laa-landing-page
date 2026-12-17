package uk.gov.justice.laa.portal.landingpage.config;

import java.util.Collection;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

public class AcrsContextChecker {

    private final JwtDecoder jwtDecoder;

    public AcrsContextChecker(JwtDecoder jwtDecoder) {
        this.jwtDecoder = jwtDecoder;
    }

    public boolean hasContext(String accessToken, String requiredContext) {
        if (accessToken == null || accessToken.isBlank() || requiredContext == null) {
            return false;
        }

        try {
            Jwt jwt = jwtDecoder.decode(accessToken);
            Object acrs = jwt.getClaim("acrs");
            if (acrs instanceof Collection<?> contexts) {
                return contexts.stream().anyMatch(requiredContext::equals);
            }
            return requiredContext.equals(acrs);
        } catch (Exception ex) {
            return false;
        }
    }
}

