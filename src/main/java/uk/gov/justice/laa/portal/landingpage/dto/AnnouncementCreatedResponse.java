package uk.gov.justice.laa.portal.landingpage.dto;

import java.util.UUID;

public record AnnouncementCreatedResponse(boolean success, String message, UUID id) {
}
