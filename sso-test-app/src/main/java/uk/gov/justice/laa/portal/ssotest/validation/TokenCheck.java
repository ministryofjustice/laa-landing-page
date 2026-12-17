package uk.gov.justice.laa.portal.ssotest.validation;

/**
 * A single validation check on a decoded token.
 */
public interface TokenCheck {

    CheckResult check(TokenContext context);
}
