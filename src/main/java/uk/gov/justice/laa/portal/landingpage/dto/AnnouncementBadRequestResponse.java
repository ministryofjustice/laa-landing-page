package uk.gov.justice.laa.portal.landingpage.dto;

public record AnnouncementBadRequestResponse(boolean success, String code, String message) {
    public static AnnouncementBadRequestResponse of(String message) {
        return new AnnouncementBadRequestResponse(false, "BAD_REQUEST", message);
    }
}
