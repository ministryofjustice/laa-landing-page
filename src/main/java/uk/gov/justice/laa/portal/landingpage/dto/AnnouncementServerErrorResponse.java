package uk.gov.justice.laa.portal.landingpage.dto;

public record AnnouncementServerErrorResponse(boolean success, String code, String message) {
    public static AnnouncementServerErrorResponse creationFailed() {
        return new AnnouncementServerErrorResponse(false, "INTERNAL_SERVER_ERROR", "Failed to create announcement");
    }

    public static AnnouncementServerErrorResponse actionFailed(String action) {
        return new AnnouncementServerErrorResponse(false, "INTERNAL_SERVER_ERROR", "Error " + action + " announcement");
    }
}
