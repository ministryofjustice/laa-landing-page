package uk.gov.justice.laa.portal.ssotest.validation;

/**
 * Checks the token was issued by the expected tenant.
 */
public class TenantCheck implements TokenCheck {

    static final String NAME = "Tenant (tid)";

    @Override
    public CheckResult check(TokenContext context) {
        String tid = context.token().claimAsString("tid");
        if (context.tenantId().equalsIgnoreCase(tid)) {
            return new CheckResult(NAME, Status.PASS, "Expected tenant");
        }
        return new CheckResult(NAME, Status.FAIL, "tid " + tid + " does not match the configured tenant " + context.tenantId());
    }
}
