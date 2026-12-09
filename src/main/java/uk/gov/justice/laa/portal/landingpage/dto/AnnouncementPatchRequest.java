package uk.gov.justice.laa.portal.landingpage.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonSetter;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import tools.jackson.databind.JsonNode;
import uk.gov.justice.laa.portal.landingpage.entity.AnnouncementLevel;

@Getter
public class AnnouncementPatchRequest {
    private String title;
    private String message;
    private AnnouncementLevel level;
    private LocalDateTime startsAt;
    private LocalDateTime expiresAt;
    @Getter(AccessLevel.NONE) private boolean titlePresent;
    @Getter(AccessLevel.NONE) private boolean messagePresent;
    @Getter(AccessLevel.NONE) private boolean levelPresent;
    @Getter(AccessLevel.NONE) private boolean startsAtPresent;
    @Getter(AccessLevel.NONE) private boolean expiresAtPresent;

    public boolean titlePresent() {
        return titlePresent;
    }

    public boolean messagePresent() {
        return messagePresent;
    }

    public boolean levelPresent() {
        return levelPresent;
    }

    public boolean startsAtPresent() {
        return startsAtPresent;
    }

    public boolean expiresAtPresent() {
        return expiresAtPresent;
    }

    public boolean hasFields() {
        return titlePresent || messagePresent || levelPresent || startsAtPresent || expiresAtPresent;
    }

    @JsonSetter("title")
    public void setTitle(JsonNode value) {
        title = requiredText(value, "title", 40);
        titlePresent = true;
    }

    @JsonSetter("message")
    public void setMessage(JsonNode value) {
        message = requiredText(value, "message", 280);
        messagePresent = true;
    }

    @JsonSetter("level")
    public void setLevel(JsonNode value) {
        level = AnnouncementApiValues.level(value);
        levelPresent = true;
    }

    @JsonSetter("starts_at")
    public void setStartsAt(JsonNode value) {
        startsAt = AnnouncementApiValues.dateTime(value, "starts_at");
        startsAtPresent = true;
    }

    @JsonSetter("expires_at")
    public void setExpiresAt(JsonNode value) {
        expiresAt = value == null || value.isNull() ? null : AnnouncementApiValues.dateTime(value, "expires_at");
        expiresAtPresent = true;
    }

    @JsonAnySetter
    public void rejectUnknownField(String field, JsonNode value) {
        throw new IllegalArgumentException("Unsupported field: " + field);
    }

    private static String requiredText(JsonNode value, String field, int maxLength) {
        if (value == null || !value.isString() || value.stringValue().isBlank()
                || value.stringValue().length() > maxLength) {
            throw new AnnouncementInputException(field + " must be non-blank text no longer than " + maxLength + " characters.");
        }
        return value.stringValue();
    }

}
