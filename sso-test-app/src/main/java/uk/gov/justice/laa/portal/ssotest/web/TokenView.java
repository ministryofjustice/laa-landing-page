package uk.gov.justice.laa.portal.ssotest.web;

import java.util.List;

import uk.gov.justice.laa.portal.ssotest.token.ClaimGroups;
import uk.gov.justice.laa.portal.ssotest.validation.CheckResult;

/**
 * Everything the page shows for one token. When {@code decoded} is false only {@code note} is shown.
 */
public record TokenView(String id, String title, boolean decoded, String note, List<CheckResult> checks, boolean enrichmentMissing,
                        ClaimGroups.Grouped claims, String headerJson, String payloadJson, String signature) {

    public static TokenView undecodable(String id, String title, String note) {
        return new TokenView(id, title, false, note, List.of(), false, null, null, null, null);
    }
}
