package uk.gov.justice.laa.portal.ssotest.validation;

/**
 * Result of one validation check. The detail must not contain whole tokens.
 */
public record CheckResult(String name, Status status, String detail) {
}
