package uk.gov.justice.laa.portal.landingpage.dto;

import java.util.UUID;

/** UI data needed by the convert-to-multi-firm form when its profile is API-backed. */
public final class MultiFirmConversionUser {

    private final UUID id;
    private final String fullName;

    public MultiFirmConversionUser(UUID id, String fullName) {
        this.id = id;
        this.fullName = fullName;
    }

    public UUID getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }
}
