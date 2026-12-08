package uk.gov.justice.laa.portal.landingpage.config;

import java.nio.charset.StandardCharsets;
import org.springframework.web.util.UriUtils;

public final class Reauthentication {

    private Reauthentication() {
    }

    public static String path(String registrationId) {
        return "/reauthenticate/" + UriUtils.encodePathSegment(registrationId, StandardCharsets.UTF_8);
    }
}
