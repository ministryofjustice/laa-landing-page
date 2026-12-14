package uk.gov.justice.laa.portal.landingpage.service.firmsearch;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import uk.gov.justice.laa.datauserapi.contracts.domain.FirmType;
import uk.gov.justice.laa.datauserapi.contracts.dto.FirmSearchView;
import uk.gov.justice.laa.datauserapi.contracts.response.FirmResponse;
import uk.gov.justice.laa.datauserapi.contracts.response.FirmSearchResponse;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClient;
import uk.gov.justice.laa.portal.landingpage.dto.FirmDto;
import uk.gov.justice.laa.portal.landingpage.service.DataApiCaller;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DataApiFirmSearchProviderTest {

    @Mock
    private UserDataApiClient userDataApiClient;

    @Mock
    private DataApiCaller dataApiCaller;

    @Mock
    private Authentication authentication;

    private DataApiFirmSearchProvider provider;

    @BeforeEach
    void setUp() {
        provider = new DataApiFirmSearchProvider(userDataApiClient, dataApiCaller);
    }

    @Test
    void searchFirmsMapsApiItemsToFirmDtosWithNoIdAndCodeAsIdentifier() {
        FirmSearchResponse response = new FirmSearchResponse(List.of(
                new FirmSearchView("25966", "Firm A"),
                new FirmSearchView("30001", "Firm B")));
        when(dataApiCaller.call(any())).thenAnswer(invocation -> {
            DataApiCaller.ApiCall<FirmSearchResponse> call = invocation.getArgument(0);
            return call.apply("token", "oid", "cid");
        });
        when(userDataApiClient.queryFirmsSearch("token", "oid", "cid", "Firm", 100)).thenReturn(response);

        List<FirmDto> result = provider.searchFirms(authentication, "Firm", 100);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getId()).isNull();
        assertThat(result.get(0).getCode()).isEqualTo("25966");
        assertThat(result.get(0).getName()).isEqualTo("Firm A");
        assertThat(result.get(1).getCode()).isEqualTo("30001");
    }

    @Test
    void getFirmMapsApiResponseToFirmDtoWithCodeAsIdentifier() {
        FirmResponse response = new FirmResponse("25966", "Firm A", FirmType.LEGAL_SERVICES_PROVIDER, null, true);
        when(dataApiCaller.call(any())).thenAnswer(invocation -> {
            DataApiCaller.ApiCall<FirmResponse> call = invocation.getArgument(0);
            return call.apply("token", "oid", "cid");
        });
        when(userDataApiClient.queryFirmById("token", "oid", "cid", "25966")).thenReturn(response);

        FirmDto result = provider.getFirm("25966");

        assertThat(result.getId()).isNull();
        assertThat(result.getCode()).isEqualTo("25966");
        assertThat(result.getName()).isEqualTo("Firm A");
        assertThat(result.isEnabled()).isTrue();
        assertThat(result.getType()).isEqualTo(uk.gov.justice.laa.portal.landingpage.entity.FirmType.LEGAL_SERVICES_PROVIDER);
    }

    @Test
    void getFirmHandlesNullType() {
        FirmResponse response = new FirmResponse("25966", "Firm A", null, null, true);
        when(dataApiCaller.call(any())).thenAnswer(invocation -> {
            DataApiCaller.ApiCall<FirmResponse> call = invocation.getArgument(0);
            return call.apply("token", "oid", "cid");
        });
        when(userDataApiClient.queryFirmById("token", "oid", "cid", "25966")).thenReturn(response);

        FirmDto result = provider.getFirm("25966");

        assertThat(result.getType()).isNull();
    }
}
