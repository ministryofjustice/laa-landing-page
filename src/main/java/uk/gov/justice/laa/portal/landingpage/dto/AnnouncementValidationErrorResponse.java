package uk.gov.justice.laa.portal.landingpage.dto;

import java.util.List;

public record AnnouncementValidationErrorResponse(boolean success, String code, String message, List<String> errors) {
    public static AnnouncementValidationErrorResponse of(List<String> errors) {
        return new AnnouncementValidationErrorResponse(false, "BAD_REQUEST", "Validation failed", errors);
    }
}
