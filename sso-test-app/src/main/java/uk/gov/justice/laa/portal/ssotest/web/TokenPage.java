package uk.gov.justice.laa.portal.ssotest.web;

import java.util.List;

/**
 * Page model: who is signed in, and the tokens to display.
 */
public record TokenPage(String email, String shortOid, String issuedAt, String environmentName, List<TokenView> tokens) {
}
