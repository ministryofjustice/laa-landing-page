package uk.gov.justice.laa.portal.landingpage.service.firmsearch;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import uk.gov.justice.laa.datauserapi.contracts.dto.FirmSearchView;
import uk.gov.justice.laa.datauserapi.contracts.response.FirmResponse;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClient;
import uk.gov.justice.laa.portal.landingpage.dto.FirmDto;
import uk.gov.justice.laa.portal.landingpage.entity.FirmType;
import uk.gov.justice.laa.portal.landingpage.service.DataApiCaller;

import java.util.List;

/**
 * {@link FirmSearchProvider} backed by laa-data-user-api, used when the firm search data API
 * feature flag is on. The API scopes results to enabled firms (and, for external actors, the
 * actor's own active firm) server-side from the caller's access token, so no local
 * internal/external branching or {@code entra_user}/{@code user_profile} lookups are needed here.
 */
@Component
public class DataApiFirmSearchProvider implements FirmSearchProvider {

    private final UserDataApiClient userDataApiClient;
    private final DataApiCaller dataApiCaller;

    public DataApiFirmSearchProvider(UserDataApiClient userDataApiClient, DataApiCaller dataApiCaller) {
        this.userDataApiClient = userDataApiClient;
        this.dataApiCaller = dataApiCaller;
    }

    @Override
    public List<FirmDto> searchFirms(Authentication authentication, String query, int limit) {
        return dataApiCaller.call((token, oid, cid) -> userDataApiClient.queryFirmsSearch(token, oid, cid, query, limit))
                .items().stream()
                .map(this::toFirmDto)
                .toList();
    }

    @Override
    public FirmDto getFirm(String firmId) {
        FirmResponse firm = dataApiCaller.call((token, oid, cid) -> userDataApiClient.queryFirmById(token, oid, cid, firmId));
        return FirmDto.builder()
                .code(firm.firmId())
                .name(firm.name())
                .type(firm.type() == null ? null : FirmType.valueOf(firm.type().name()))
                .enabled(firm.enabled())
                .build();
    }

    /**
     * The API has no internal UUID concept, so {@code id} is left null here; the identifier to
     * carry forward (e.g. into a hidden form field) is the firm code.
     */
    private FirmDto toFirmDto(FirmSearchView firm) {
        return FirmDto.builder()
                .code(firm.firmId())
                .name(firm.name())
                .build();
    }
}
