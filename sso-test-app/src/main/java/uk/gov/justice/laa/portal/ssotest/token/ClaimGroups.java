package uk.gov.justice.laa.portal.ssotest.token;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Groups claims into standard claims, claims added by SiLAS enrichment, and everything else.
 */
public final class ClaimGroups {

    public static final List<String> STANDARD_CLAIMS = List.of("iss", "sub", "aud", "oid", "tid", "iat", "nbf", "exp", "ver");

    public static final List<String> SILAS_CLAIMS = List.of("USER_NAME", "USER_EMAIL", "LAA_APP_ROLES", "LAA_ACCOUNTS",
            "LAA_PROFILE_ID", "LAA_CCMS_USERNAME", "FIRM_CODE", "FIRM_NAME", "CCCD_AGFS_ACCOUNTS");

    private static final Set<String> TIME_CLAIMS = Set.of("iat", "nbf", "exp");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'").withZone(ZoneOffset.UTC);

    private static final Map<String, String> SILAS_NOTES = Map.of(
            "LAA_ACCOUNTS", "Office codes",
            "CCCD_AGFS_ACCOUNTS", "Only sent for CCCD apps",
            "FIRM_CODE", "Only sent for users with a firm",
            "FIRM_NAME", "Only sent for users with a firm");

    private ClaimGroups() {
    }

    public record ClaimRow(String name, String value, boolean present, String note) {
    }

    public record Grouped(List<ClaimRow> standard, List<ClaimRow> silas, List<ClaimRow> other, int silasPresentCount) {
    }

    public static Grouped group(Map<String, Object> payload) {
        List<ClaimRow> standard = new ArrayList<>();
        for (String name : STANDARD_CLAIMS) {
            standard.add(row(name, payload, ""));
        }
        List<ClaimRow> silas = new ArrayList<>();
        int present = 0;
        for (String name : SILAS_CLAIMS) {
            ClaimRow row = row(name, payload, SILAS_NOTES.getOrDefault(name, ""));
            silas.add(row);
            if (row.present()) {
                present++;
            }
        }
        Map<String, Object> remaining = new TreeMap<>(payload);
        STANDARD_CLAIMS.forEach(remaining::remove);
        SILAS_CLAIMS.forEach(remaining::remove);
        List<ClaimRow> other = remaining.keySet().stream().map(name -> row(name, payload, "")).toList();
        return new Grouped(standard, silas, other, present);
    }

    private static ClaimRow row(String name, Map<String, Object> payload, String note) {
        if (!payload.containsKey(name)) {
            return new ClaimRow(name, "", false, note);
        }
        return new ClaimRow(name, format(name, payload.get(name)), true, note);
    }

    private static String format(String name, Object value) {
        if (TIME_CLAIMS.contains(name) && value instanceof Number number) {
            return TIME_FORMAT.format(Instant.ofEpochSecond(number.longValue())) + " (" + number.longValue() + ")";
        }
        if (value instanceof String text) {
            return text;
        }
        return TokenDecoder.toJson(value).replaceAll("\\s*\\R\\s*", " ");
    }
}
