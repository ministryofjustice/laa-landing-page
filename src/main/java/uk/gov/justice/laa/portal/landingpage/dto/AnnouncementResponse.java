package uk.gov.justice.laa.portal.landingpage.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;
import java.util.UUID;
import uk.gov.justice.laa.portal.landingpage.entity.Announcement;

public record AnnouncementResponse(
        UUID id,
        String title,
        String message,
        String level,
        @JsonProperty("created_at") Instant createdAt,
        @JsonProperty("starts_at") Instant startsAt,
        @JsonProperty("expires_at") Instant expiresAt) {

    public static AnnouncementResponse from(Announcement announcement) {
        return new AnnouncementResponse(
                announcement.getId(),
                announcement.getTitle(),
                announcement.getMessage(),
                announcement.getLevel().name().toLowerCase(Locale.ROOT),
                toInstant(announcement.getCreatedAt()),
                toInstant(announcement.getStartsAt()),
                toInstant(announcement.getExpiresAt()));
    }

    private static Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.atZone(ZoneId.systemDefault()).toInstant();
    }
}
