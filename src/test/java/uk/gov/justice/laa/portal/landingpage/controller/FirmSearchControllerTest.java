package uk.gov.justice.laa.portal.landingpage.controller;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import org.mockito.Mock;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClientException;
import uk.gov.justice.laa.portal.landingpage.config.DataApiFeatureFlagService;
import uk.gov.justice.laa.portal.landingpage.dto.FirmDto;
import uk.gov.justice.laa.portal.landingpage.service.CreateUserApiService;
import uk.gov.justice.laa.portal.landingpage.service.firmsearch.FirmSearchProvider;
import uk.gov.justice.laa.portal.landingpage.service.firmsearch.FirmSearchProviderResolver;

/**
 * Tests the controller's delegation to {@link FirmSearchProviderResolver}, suggestion mapping and
 * the type-ahead endpoints' error handling. Provider-specific behaviour (local vs data API) is
 * covered by {@code LocalFirmSearchProviderTest} / {@code DataApiFirmSearchProviderTest}.
 */
@ExtendWith(MockitoExtension.class)
class FirmSearchControllerTest {

    private FirmSearchController firmSearchController;

    @Mock
    private FirmSearchProviderResolver firmSearchProviderResolver;
    @Mock
    private FirmSearchProvider firmSearchProvider;
    @Mock
    private Authentication authentication;
    @Mock
    private DataApiFeatureFlagService dataApiFeatureFlagService;
    @Mock
    private CreateUserApiService createUserApiService;

    @BeforeEach
    void setUp() {
        firmSearchController = new FirmSearchController(firmSearchProviderResolver,
                dataApiFeatureFlagService, createUserApiService);
        authentication = mock(Authentication.class);
    }

    @Test
    void getFirms_WithSearchQuery_ReturnsSuggestions() {
        String searchQuery = "Firm 1";
        FirmDto firm1 = new FirmDto(UUID.randomUUID(), "Test Firm 1", "F1", null, false, false, false);

        when(firmSearchProviderResolver.resolve()).thenReturn(firmSearchProvider);
        when(firmSearchProvider.searchFirms(authentication, searchQuery, 100)).thenReturn(List.of(firm1));

        List<Map<String, String>> result = firmSearchController.getFirms(authentication, searchQuery);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("id")).isEqualTo(firm1.getId().toString());
        assertThat(result.get(0).get("name")).isEqualTo("Test Firm 1");
        assertThat(result.get(0).get("code")).isEqualTo("F1");
    }

    @Test
    void getFirms_WithSearchQuery_FallsBackToCodeWhenIdIsNull() {
        String searchQuery = "F2";
        FirmDto firm2 = FirmDto.builder().name("Test Firm 2").code("F2").build();

        when(firmSearchProviderResolver.resolve()).thenReturn(firmSearchProvider);
        when(firmSearchProvider.searchFirms(authentication, searchQuery, 100)).thenReturn(List.of(firm2));

        List<Map<String, String>> result = firmSearchController.getFirms(authentication, searchQuery);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("id")).isEqualTo("F2");
        assertThat(result.get(0).get("code")).isEqualTo("F2");
    }

    @Test
    void getFirms_WithoutSearchQuery_ReturnsEmptyWithoutCallingProvider() {
        List<Map<String, String>> result = firmSearchController.getFirms(authentication, "");

        assertThat(result).isEmpty();
        verify(firmSearchProviderResolver, never()).resolve();
    }

    @Test
    void getFirms_WhenProviderThrowsDataApiException_ReturnsEmptyList() {
        String searchQuery = "Firm";
        when(firmSearchProviderResolver.resolve()).thenReturn(firmSearchProvider);
        when(firmSearchProvider.searchFirms(eq(authentication), eq(searchQuery), anyInt()))
                .thenThrow(new UserDataApiClientException("boom", 503));

        List<Map<String, String>> result = firmSearchController.getFirms(authentication, searchQuery);

        assertThat(result).isEmpty();
    }

    @Test
    void searchFirms_ShouldReturnFirmList() {
        String query = "Test Firm";
        List<FirmDto> mockFirms = List.of(
                FirmDto.builder().id(UUID.randomUUID()).name("Test Firm 1").code("TF001").build(),
                FirmDto.builder().id(UUID.randomUUID()).name("Test Firm 2").code("TF002").build());

        when(firmSearchProviderResolver.resolve()).thenReturn(firmSearchProvider);
        when(firmSearchProvider.searchFirms(authentication, query, 10)).thenReturn(mockFirms);

        List<Map<String, String>> result = firmSearchController.searchFirms(authentication, query, 10);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).get("name")).isEqualTo("Test Firm 1");
        assertThat(result.get(0).get("code")).isEqualTo("TF001");
        assertThat(result.get(1).get("name")).isEqualTo("Test Firm 2");
        assertThat(result.get(1).get("code")).isEqualTo("TF002");
    }

    @Test
    void searchFirms_CountIsClampedToMinimumOfTen() {
        String query = "Test Firm";
        List<FirmDto> mockFirms = IntStream.rangeClosed(1, 20)
                .mapToObj(i -> FirmDto.builder().id(UUID.randomUUID()).name("Test Firm " + i)
                        .code(String.format("TF%03d", i)).build())
                .collect(Collectors.toList());

        when(firmSearchProviderResolver.resolve()).thenReturn(firmSearchProvider);
        when(firmSearchProvider.searchFirms(authentication, query, 10)).thenReturn(mockFirms);

        List<Map<String, String>> result = firmSearchController.searchFirms(authentication, query, 5);

        assertThat(result).hasSize(10);
        verify(firmSearchProvider).searchFirms(authentication, query, 10);
    }

    @Test
    void searchFirms_CountIsClampedToMaximumOfOneHundred() {
        String query = "Test Firm";

        when(firmSearchProviderResolver.resolve()).thenReturn(firmSearchProvider);
        when(firmSearchProvider.searchFirms(authentication, query, 100)).thenReturn(List.of());

        firmSearchController.searchFirms(authentication, query, 500);

        verify(firmSearchProvider).searchFirms(authentication, query, 100);
    }

    @Test
    void searchFirms_WithEmptyQuery_ShouldReturnEmptyWithoutCallingProvider() {
        List<Map<String, String>> result = firmSearchController.searchFirms(authentication, "", 10);

        assertThat(result).isEmpty();
        verify(firmSearchProviderResolver, never()).resolve();
    }

    @Test
    void searchFirms_WhenProviderThrowsDataApiException_ReturnsEmptyList() {
        String query = "Test Firm";
        when(firmSearchProviderResolver.resolve()).thenReturn(firmSearchProvider);
        when(firmSearchProvider.searchFirms(authentication, query, 10))
                .thenThrow(new UserDataApiClientException("boom", 403));

        List<Map<String, String>> result = firmSearchController.searchFirms(authentication, query, 10);

        assertThat(result).isEmpty();
    }

    @Test
    void searchFirmsViaApi_usesApiSearchOnly() {
        UUID firmId = UUID.randomUUID();
        when(dataApiFeatureFlagService.isCreateUserDataApiEnabled()).thenReturn(true);
        when(createUserApiService.searchFirms("Firm", 10))
                .thenReturn(List.of(FirmDto.builder().id(firmId).name("Firm A").code("111").build()));

        List<Map<String, String>> result = firmSearchController.searchFirmsViaApi(" Firm ", 10);

        assertThat(result).containsExactly(Map.of("id", firmId.toString(), "name", "Firm A", "code", "111"));
        verify(firmSearchProviderResolver, never()).resolve();
    }

    @Test
    void searchFirmsViaApi_isNotFoundWhenFlagOff() {
        when(dataApiFeatureFlagService.isCreateUserDataApiEnabled()).thenReturn(false);

        assertThatThrownBy(() -> firmSearchController.searchFirmsViaApi("Firm", 10))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode().value()).isEqualTo(404));
        verify(createUserApiService, never()).searchFirms(anyString(), anyInt());
    }

    @Test
    void handleDataApiException_mapsStatusWithoutBody() {
        assertThat(firmSearchController.handleDataApiException(new UserDataApiClientException("x", 403))
                .getStatusCode().value()).isEqualTo(403);
        assertThat(firmSearchController.handleDataApiException(new UserDataApiClientException("x", 404))
                .getStatusCode().value()).isEqualTo(404);
        assertThat(firmSearchController.handleDataApiException(new UserDataApiClientException("x", 503))
                .getStatusCode().value()).isEqualTo(502);
    }

    @Test
    void handleClientAuthorizationRequired_returnsSignInUrl() {
        var response = firmSearchController.handleClientAuthorizationRequired(
                new org.springframework.security.oauth2.client.ClientAuthorizationRequiredException("azure"));

        assertThat(response.getStatusCode().value()).isEqualTo(401);
        assertThat(response.getBody()).containsEntry("redirectUrl", "/oauth2/authorization/azure");
    }
}
