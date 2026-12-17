package uk.gov.justice.laa.portal.ssotest.validation;

import uk.gov.justice.laa.portal.ssotest.token.ClaimGroups;

/**
 * Reports whether SiLAS claim enrichment added any claims to the token.
 */
public class EnrichmentCheck implements TokenCheck {

    static final String NAME = "SiLAS enrichment";

    @Override
    public CheckResult check(TokenContext context) {
        int count = ClaimGroups.group(context.token().payload()).silasPresentCount();
        if (count == 0) {
            return new CheckResult(NAME, Status.MISSING, "No SiLAS claims found in this token");
        }
        return new CheckResult(NAME, Status.PRESENT, count + " SiLAS claims found");
    }
}
