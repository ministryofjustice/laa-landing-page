package uk.gov.justice.laa.portal.ssotest.validation;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * Checks {@code exp}, {@code nbf} and {@code iat} against the current time, allowing for clock skew.
 */
public class TimeCheck implements TokenCheck {

    static final String NAME = "Expiry (exp, nbf, iat)";

    @Override
    public CheckResult check(TokenContext context) {
        Map<String, Object> payload = context.token().payload();
        Instant now = context.now();
        Duration skew = context.clockSkew();
        Instant exp = instant(payload.get("exp"));
        if (exp == null) {
            return new CheckResult(NAME, Status.FAIL, "No exp claim");
        }
        if (now.minus(skew).isAfter(exp)) {
            return new CheckResult(NAME, Status.FAIL, "Expired " + minutes(Duration.between(exp, now)) + " ago");
        }
        Instant nbf = instant(payload.get("nbf"));
        if (nbf != null && now.plus(skew).isBefore(nbf)) {
            return new CheckResult(NAME, Status.FAIL, "Not valid yet. nbf is " + Duration.between(now, nbf).toSeconds() + " s in the future");
        }
        Instant iat = instant(payload.get("iat"));
        if (iat != null && now.plus(skew).isBefore(iat)) {
            return new CheckResult(NAME, Status.FAIL, "Issued in the future. iat is " + Duration.between(now, iat).toSeconds() + " s ahead");
        }
        if (exp.isBefore(now)) {
            return new CheckResult(NAME, Status.WARN, "Expired " + minutes(Duration.between(exp, now)) + " ago, accepted only because of the "
                    + skew.toSeconds() + " s clock skew allowance. Sign in again for a fresh token");
        }
        String detail = "Valid for another " + minutes(Duration.between(now, exp)) + ". Allowed clock skew " + skew.toSeconds() + " s";
        return new CheckResult(NAME, Status.PASS, detail);
    }

    private static Instant instant(Object value) {
        return value instanceof Number number ? Instant.ofEpochSecond(number.longValue()) : null;
    }

    private static String minutes(Duration duration) {
        long seconds = Math.max(duration.toSeconds(), 0);
        return seconds < 120 ? seconds + " s" : seconds / 60 + " min";
    }
}
