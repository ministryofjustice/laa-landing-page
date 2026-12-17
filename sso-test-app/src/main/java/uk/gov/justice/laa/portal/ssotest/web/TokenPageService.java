package uk.gov.justice.laa.portal.ssotest.web;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

import uk.gov.justice.laa.portal.ssotest.config.SsoTestProperties;
import uk.gov.justice.laa.portal.ssotest.token.ClaimGroups;
import uk.gov.justice.laa.portal.ssotest.token.DecodedToken;
import uk.gov.justice.laa.portal.ssotest.token.TokenDecoder;
import uk.gov.justice.laa.portal.ssotest.validation.TokenKind;
import uk.gov.justice.laa.portal.ssotest.validation.TokenValidator;
import uk.gov.justice.laa.portal.ssotest.validation.ValidationOutcome;

/**
 * Builds the page model from the signed-in user's own session. Nothing is stored or logged.
 */
@Service
public class TokenPageService {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss 'UTC'").withZone(ZoneOffset.UTC);
    private static final int OID_EDGE = 4;

    private final TokenValidator validator;
    private final SsoTestProperties properties;

    public TokenPageService(TokenValidator validator, SsoTestProperties properties) {
        this.validator = validator;
        this.properties = properties;
    }

    public TokenPage build(OidcUser user, OAuth2AuthorizedClient client) {
        List<TokenView> tokens = new ArrayList<>();
        tokens.add(view("id-token", TokenKind.ID_TOKEN, user.getIdToken().getTokenValue()));
        if (client != null && client.getAccessToken() != null) {
            tokens.add(view("access-token", TokenKind.ACCESS_TOKEN, client.getAccessToken().getTokenValue()));
        }
        Instant issuedAt = user.getIdToken().getIssuedAt();
        return new TokenPage(email(user), shorten(user.getClaimAsString("oid")),
                issuedAt == null ? "unknown" : TIME_FORMAT.format(issuedAt), properties.environmentName(), tokens);
    }

    public static String email(OidcUser user) {
        String email = user.getClaimAsString("email");
        return email != null ? email : user.getClaimAsString("preferred_username");
    }

    public static String shorten(String oid) {
        if (oid == null || oid.length() <= OID_EDGE * 2) {
            return oid;
        }
        return oid.substring(0, OID_EDGE) + "…" + oid.substring(oid.length() - OID_EDGE);
    }

    private TokenView view(String id, TokenKind kind, String raw) {
        Optional<DecodedToken> decoded = TokenDecoder.decode(raw);
        if (decoded.isEmpty()) {
            return TokenView.undecodable(id, kind.getTitle(), "This token is not a JWT (it may be opaque), so it cannot be decoded or checked.");
        }
        DecodedToken token = decoded.get();
        ValidationOutcome outcome = validator.validate(kind, token);
        return new TokenView(id, kind.getTitle(), true, null, outcome.checks(), outcome.enrichmentMissing(),
                ClaimGroups.group(token.payload()), token.headerJson(), token.payloadJson(), token.signature());
    }
}
