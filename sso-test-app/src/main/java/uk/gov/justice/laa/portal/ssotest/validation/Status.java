package uk.gov.justice.laa.portal.ssotest.validation;

/**
 * Outcome of a check, with the label and CSS class used to display it.
 */
public enum Status {
    PASS("PASS", "pass"),
    FAIL("FAIL", "fail"),
    WARN("WARN", "warn"),
    INFO("INFO", "info"),
    PRESENT("PRESENT", "pass"),
    MISSING("MISSING", "warn"),
    NOT_VALIDATED("NOT VALIDATED", "info");

    private final String label;
    private final String cssClass;

    Status(String label, String cssClass) {
        this.label = label;
        this.cssClass = cssClass;
    }

    public String getLabel() {
        return label;
    }

    public String getCssClass() {
        return cssClass;
    }
}
