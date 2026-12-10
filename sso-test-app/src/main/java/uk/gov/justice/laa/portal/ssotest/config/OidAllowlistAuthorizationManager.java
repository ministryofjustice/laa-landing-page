package uk.gov.justice.laa.portal.ssotest.config;

import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

/**
 * Mandatory access gate: only signed-in users whose {@code oid} claim is on the allowlist may view tokens.
 * It does not depend on SiLAS enrichment, so testers can still see why enrichment failed. An empty allowlist
 * denies everyone.
 */
public class OidAllowlistAuthorizationManager implements AuthorizationManager<RequestAuthorizationContext> {

    private final Set<String> allowedOids;

    public OidAllowlistAuthorizationManager(Set<String> allowedOids) {
        this.allowedOids = allowedOids;
    }

    @Override
    public AuthorizationResult authorize(Supplier<? extends Authentication> authentication, RequestAuthorizationContext context) {
        Authentication current = authentication.get();
        if (current == null || current instanceof AnonymousAuthenticationToken || !current.isAuthenticated()) {
            return new AuthorizationDecision(false);
        }
        return new AuthorizationDecision(isAllowed(current));
    }

    public boolean isAllowed(Authentication authentication) {
        if (!(authentication.getPrincipal() instanceof OidcUser user)) {
            return false;
        }
        String oid = user.getClaimAsString("oid");
        return oid != null && allowedOids.contains(oid.trim().toLowerCase(Locale.ROOT));
    }
}
