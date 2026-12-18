package uk.gov.justice.laa.portal.landingpage.entity;

import lombok.Getter;

@Getter
public enum AnnouncementLevel {
    INFO(0, "Info"),
    WARNING(1, "Warning"),
    CRITICAL(2, "Critical");

    private final int level;
    private final String value;

    AnnouncementLevel(int level, String value) {
        this.level = level;
        this.value = value;
    }
}
