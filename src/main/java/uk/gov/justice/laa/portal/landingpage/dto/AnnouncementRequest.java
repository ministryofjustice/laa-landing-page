package uk.gov.justice.laa.portal.landingpage.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import lombok.Getter;
import tools.jackson.databind.JsonNode;
import uk.gov.justice.laa.portal.landingpage.entity.AnnouncementLevel;

@Getter
public class AnnouncementRequest {
    @NotBlank(message = "title is required and must be a non-empty string")
    @Size(max = 40, message = "title must be no longer than 40 characters")
    private String title;
    @NotBlank(message = "message is required and must be a non-empty string")
    @Size(max = 280, message = "message must be no longer than 280 characters")
    private String message;
    @NotNull(message = "level is required and must be INFO, WARNING or CRITICAL")
    private AnnouncementLevel level;
    private LocalDateTime startsAt;
    private LocalDateTime expiresAt;

    @JsonSetter("title")
    public void setTitle(JsonNode value) {
        title = text(value, "title");
    }

    @JsonSetter("message")
    public void setMessage(JsonNode value) {
        message = text(value, "message");
    }

    @JsonSetter("level")
    public void setLevel(JsonNode value) {
        level = value == null || value.isNull() ? null : AnnouncementApiValues.level(value);
    }

    @JsonSetter("starts_at")
    public void setStartsAt(JsonNode value) {
        startsAt = value == null || value.isNull() ? null : AnnouncementApiValues.dateTime(value, "starts_at");
    }

    @JsonSetter("expires_at")
    public void setExpiresAt(JsonNode value) {
        expiresAt = value == null || value.isNull() ? null : AnnouncementApiValues.dateTime(value, "expires_at");
    }

    @JsonSetter("expiresAt")
    public void rejectExpiresAt(JsonNode value) {
        throw new AnnouncementInputException("use expires_at instead of expiresAt");
    }

    @JsonSetter("startsAt")
    public void rejectStartsAt(JsonNode value) {
        throw new AnnouncementInputException("use starts_at instead of startsAt");
    }

    private static String text(JsonNode value, String field) {
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isString()) {
            throw new AnnouncementInputException(field + " is required and must be a non-empty string");
        }
        return value.stringValue();
    }
}
