package uk.gov.justice.laa.portal.landingpage.dto;

public record AnnouncementNotFoundResponse(boolean success, String code, String message) {
    public static AnnouncementNotFoundResponse announcementNotFound() {
        return new AnnouncementNotFoundResponse(false, "NOT_FOUND", "Announcement not found");
    }
}
