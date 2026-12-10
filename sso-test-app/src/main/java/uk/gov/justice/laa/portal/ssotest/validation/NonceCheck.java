package uk.gov.justice.laa.portal.ssotest.validation;

/**
 * Checks the ID token carries a nonce. Spring Security compares it with the sign-in request before the
 * user is authenticated, so a token that reaches this page has already matched.
 */
public class NonceCheck implements TokenCheck {

    static final String NAME = "Nonce";

    @Override
    public CheckResult check(TokenContext context) {
        if (context.token().claimAsString("nonce") == null) {
            return new CheckResult(NAME, Status.FAIL, "No nonce claim, so the token is not bound to the sign-in request");
        }
        return new CheckResult(NAME, Status.PASS, "Present, and matched to the sign-in request by Spring Security");
    }
}
