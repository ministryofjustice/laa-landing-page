package uk.gov.justice.laa.portal.ssotest.validation;

import java.util.List;

import uk.gov.justice.laa.portal.ssotest.token.DecodedToken;

/**
 * Checks the audience is this app. Access tokens for an app's own API may use the {@code api://} form.
 */
public class AudienceCheck implements TokenCheck {

    static final String NAME = "Audience (aud)";

    @Override
    public CheckResult check(TokenContext context) {
        List<String> audiences = audiences(context.token());
        if (isForThisApp(context.token(), context.clientId())) {
            return new CheckResult(NAME, Status.PASS, "Matches this app's client ID");
        }
        return new CheckResult(NAME, Status.FAIL, "aud " + audiences + " does not match this app's client ID " + context.clientId());
    }

    public static boolean isForThisApp(DecodedToken token, String clientId) {
        List<String> audiences = audiences(token);
        return audiences.contains(clientId) || audiences.contains("api://" + clientId);
    }

    private static List<String> audiences(DecodedToken token) {
        Object aud = token.payload().get("aud");
        if (aud instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return aud == null ? List.of() : List.of(aud.toString());
    }
}
