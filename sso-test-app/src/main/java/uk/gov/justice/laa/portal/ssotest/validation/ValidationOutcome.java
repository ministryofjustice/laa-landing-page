package uk.gov.justice.laa.portal.ssotest.validation;

import java.util.List;

/**
 * Check results for one token. {@code enrichmentMissing} is true only when the token is for this app and
 * has no SiLAS claims, which is when the likely-causes help is shown.
 */
public record ValidationOutcome(List<CheckResult> checks, boolean enrichmentMissing) {
}
