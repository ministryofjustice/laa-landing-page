package uk.gov.justice.laa.portal.landingpage.service.firmsearch;

import org.springframework.security.core.Authentication;
import uk.gov.justice.laa.portal.landingpage.dto.FirmDto;

import java.util.List;

/**
 * Strategy for the shared firm type-ahead search and the Reassign Firm firm lookup. Implementations
 * provide the firm data from a particular source (e.g. the local database or laa-data-user-api),
 * selected at runtime by {@link FirmSearchProviderResolver}.
 *
 * <p>The local implementation identifies firms by their internal UUID ({@link FirmDto#getId()});
 * the data API implementation has no UUID concept and identifies firms only by their code
 * ({@link FirmDto#getCode()}), leaving {@code id} null. Callers that need to carry the identifier
 * forward (e.g. in a hidden form field) should prefer {@code id} when present and fall back to
 * {@code code} otherwise.
 */
public interface FirmSearchProvider {

    /**
     * Type-ahead suggestions for a firm search box.
     *
     * @param authentication the signed-in user, used by the local provider to scope results to the
     *                       actor's own firm(s) when external; ignored by the data API provider,
     *                       which is scoped server-side from the caller's access token
     * @param query the (already non-blank) search term
     * @param limit the maximum number of results to return
     */
    List<FirmDto> searchFirms(Authentication authentication, String query, int limit);

    /**
     * Looks up a single firm by the identifier produced by {@link #searchFirms}
     * (a UUID string locally, a firm code on the data API).
     *
     * @throws RuntimeException (an implementation-specific unchecked exception) if the firm cannot
     *                           be found; callers should catch and map this rather than expecting
     *                           a {@code null} return
     */
    FirmDto getFirm(String firmId);
}
