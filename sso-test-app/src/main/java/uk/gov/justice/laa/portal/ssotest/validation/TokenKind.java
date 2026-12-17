package uk.gov.justice.laa.portal.ssotest.validation;

/**
 * Which token is being checked.
 */
public enum TokenKind {
    ID_TOKEN("ID token"),
    ACCESS_TOKEN("Access token");

    private final String title;

    TokenKind(String title) {
        this.title = title;
    }

    public String getTitle() {
        return title;
    }
}
