package uk.gov.justice.laa.portal.landingpage.dto;

public class AnnouncementInputException extends IllegalArgumentException {
    public AnnouncementInputException(String message) {
        super(message);
    }

    public AnnouncementInputException(String message, Throwable cause) {
        super(message, cause);
    }
}
