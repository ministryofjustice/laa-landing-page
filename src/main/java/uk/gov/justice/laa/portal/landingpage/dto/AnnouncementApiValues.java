package uk.gov.justice.laa.portal.landingpage.dto;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import tools.jackson.databind.JsonNode;
import uk.gov.justice.laa.portal.landingpage.entity.AnnouncementLevel;

final class AnnouncementApiValues {
    private AnnouncementApiValues() {
    }

    static AnnouncementLevel level(JsonNode value) {
        if (value == null || !value.isString()) {
            throw new AnnouncementInputException("level must be INFO, WARNING or CRITICAL");
        }
        try {
            return AnnouncementLevel.valueOf(value.stringValue().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new AnnouncementInputException("level must be INFO, WARNING or CRITICAL", ex);
        }
    }

    static LocalDateTime dateTime(JsonNode value, String field) {
        if (value == null || !value.isString()) {
            throw new AnnouncementInputException(field + " must be a valid ISO 8601 date-time");
        }
        String text = value.stringValue();
        try {
            return LocalDateTime.parse(text);
        } catch (DateTimeParseException localException) {
            try {
                return OffsetDateTime.parse(text).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
            } catch (DateTimeParseException offsetException) {
                throw new AnnouncementInputException(field + " must be a valid ISO 8601 date-time", offsetException);
            }
        }
    }
}
