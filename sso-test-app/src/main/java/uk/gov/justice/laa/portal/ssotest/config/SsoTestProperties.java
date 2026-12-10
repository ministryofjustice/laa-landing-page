package uk.gov.justice.laa.portal.ssotest.config;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Application settings. Allowed OIDs are normalised to lower case so comparisons are case-insensitive.
 */
@ConfigurationProperties(prefix = "sso-test")
public record SsoTestProperties(
        String clientId,
        String clientSecret,
        String tenantId,
        String baseUrl,
        @DefaultValue({"openid", "profile", "email"}) List<String> scopes,
        @DefaultValue List<String> allowedOids,
        @DefaultValue("LOCAL") String environmentName,
        @DefaultValue("60s") Duration clockSkew) {

    public SsoTestProperties {
        allowedOids = allowedOids.stream()
                .map(oid -> oid.trim().toLowerCase(Locale.ROOT))
                .filter(oid -> !oid.isEmpty())
                .toList();
    }

    public Set<String> allowedOidSet() {
        return Set.copyOf(allowedOids);
    }
}
