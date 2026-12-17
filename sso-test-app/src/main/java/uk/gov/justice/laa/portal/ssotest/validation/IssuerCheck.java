package uk.gov.justice.laa.portal.ssotest.validation;

/**
 * Checks the issuer against the configured tenant. Entra v1 tokens use sts.windows.net and v2 tokens use
 * login.microsoftonline.com, so the expected value depends on {@code ver}.
 */
public class IssuerCheck implements TokenCheck {

    static final String NAME = "Issuer (iss)";

    @Override
    public CheckResult check(TokenContext context) {
        String iss = context.token().claimAsString("iss");
        String ver = context.token().claimAsString("ver");
        boolean v1 = "1.0".equals(ver);
        String expected = v1
                ? "https://sts.windows.net/" + context.tenantId() + "/"
                : "https://login.microsoftonline.com/" + context.tenantId() + "/v2.0";
        String shown = "iss " + iss + ", ver " + ver;
        if (expected.equalsIgnoreCase(iss)) {
            return new CheckResult(NAME, Status.PASS, shown + (v1 ? " (v1 issuer, as the SiLAS enrich endpoint expects)" : ""));
        }
        return new CheckResult(NAME, Status.FAIL, shown + ". Expected " + expected);
    }
}
