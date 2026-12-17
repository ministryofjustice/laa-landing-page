package uk.gov.justice.laa.portal.ssotest.validation;

import org.springframework.security.oauth2.jwt.JwtException;

/**
 * Checks the signature using the key named by the header {@code kid}.
 */
public class SignatureCheck implements TokenCheck {

    static final String NAME = "Signature";
    private static final int MAX_MESSAGE_LENGTH = 200;

    private final SignatureVerifier verifier;

    public SignatureCheck(SignatureVerifier verifier) {
        this.verifier = verifier;
    }

    @Override
    public CheckResult check(TokenContext context) {
        String kid = context.token().headerValue("kid");
        String keyText = kid == null ? "no kid in header" : "kid=" + kid;
        try {
            verifier.verify(context.token().raw());
            return new CheckResult(NAME, Status.PASS, "Key (" + keyText + ") found in Entra published keys and signature is valid");
        } catch (JwtException | IllegalStateException e) {
            return new CheckResult(NAME, Status.FAIL, "Signature could not be verified (" + keyText + "): " + shorten(e.getMessage()));
        }
    }

    private static String shorten(String message) {
        if (message == null) {
            return "no detail";
        }
        return message.length() > MAX_MESSAGE_LENGTH ? message.substring(0, MAX_MESSAGE_LENGTH) + "..." : message;
    }
}
