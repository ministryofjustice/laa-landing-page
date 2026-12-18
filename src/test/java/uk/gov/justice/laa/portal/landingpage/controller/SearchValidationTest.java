package uk.gov.justice.laa.portal.landingpage.controller;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import uk.gov.justice.laa.portal.landingpage.config.DataApiFeatureFlagService;
import uk.gov.justice.laa.portal.landingpage.dto.FirmDto;
import uk.gov.justice.laa.portal.landingpage.service.CreateUserApiService;
import uk.gov.justice.laa.portal.landingpage.service.firmsearch.FirmSearchProvider;
import uk.gov.justice.laa.portal.landingpage.service.firmsearch.FirmSearchProviderResolver;

/**
 * Unit tests to verify that search validation is working correctly
 * across all endpoints that implement minimum search length requirements.
 * Tests the 1-character minimum search requirement.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Search Validation Unit Tests")
public class SearchValidationTest {

    @InjectMocks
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
        // Reset mocks between tests to avoid cross-test interference
        reset(firmSearchProvider, firmSearchProviderResolver);
        lenient().when(firmSearchProviderResolver.resolve()).thenReturn(firmSearchProvider);
    }

    @Test
    @DisplayName("Should return empty results only for empty queries in firm search endpoints")
    void testMinimumSearchLengthValidationForFirmEndpoints() {
        // Test /admin/user/firms/search endpoint
        lenient().when(firmSearchProvider.searchFirms(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyInt()))
                .thenReturn(List.of());

        // Test with empty query - should not call provider
        List<Map<String, String>> result1 = firmSearchController.getFirms(authentication, "");
        assertThat(result1).isEmpty();

        // Test with whitespace only - should not call provider
        List<Map<String, String>> result4 = firmSearchController.getFirms(authentication, "   ");
        assertThat(result4).isEmpty();

        // Verify that provider was not resolved for empty queries
        verify(firmSearchProviderResolver, never()).resolve();

        // Test with single character - should now call provider (1-character minimum)
        List<Map<String, String>> result2 = firmSearchController.getFirms(authentication, "a");
        assertThat(result2).isEmpty(); // Empty result but provider was called

        // Test with two characters - should call provider
        List<Map<String, String>> result3 = firmSearchController.getFirms(authentication, "ab");
        assertThat(result3).isEmpty(); // Empty result but provider was called

        // Verify that provider was called for valid queries (1+ characters)
        verify(firmSearchProvider).searchFirms(authentication, "a", 100);
        verify(firmSearchProvider).searchFirms(authentication, "ab", 100);

        // Test /admin/user/create/firm/search endpoint
        // Empty query - should not call provider
        List<Map<String, String>> searchResult1 = firmSearchController.searchFirms(authentication, "", 10);
        assertThat(searchResult1).isEmpty();

        // Single character - should call provider
        List<Map<String, String>> searchResult2 = firmSearchController.searchFirms(authentication, "x", 10);
        assertThat(searchResult2).isEmpty(); // Empty result but provider was called

        // Two characters - should call provider
        List<Map<String, String>> searchResult3 = firmSearchController.searchFirms(authentication, "xy", 10);
        assertThat(searchResult3).isEmpty(); // Empty result but provider was called

        // Verify provider calls for searchFirms
        verify(firmSearchProvider).searchFirms(authentication, "x", 10);
        verify(firmSearchProvider).searchFirms(authentication, "xy", 10);
    }

    @Test
    @DisplayName("Should process queries that meet the 1 character minimum requirement")
    void testValidQueriesProcessedCorrectly() {
        // Arrange
        FirmDto testFirm = FirmDto.builder()
                .id(UUID.randomUUID())
                .name("Test Firm")
                .code("TF001")
                .build();

        when(firmSearchProvider.searchFirms(authentication, "a", 100)).thenReturn(List.of(testFirm));
        when(firmSearchProvider.searchFirms(authentication, "b", 10)).thenReturn(List.of(testFirm));

        // Test /admin/user/firms/search endpoint with single character (now valid)
        List<Map<String, String>> result1 = firmSearchController.getFirms(authentication, "a");
        assertThat(result1).hasSize(1);
        assertThat(result1.get(0).get("name")).isEqualTo("Test Firm");

        // Test /admin/user/create/firm/search endpoint with single character (now valid)
        List<Map<String, String>> result2 = firmSearchController.searchFirms(authentication, "b", 10);
        assertThat(result2).hasSize(1);
        assertThat(result2.get(0).get("name")).isEqualTo("Test Firm");

        // Verify provider was called for valid queries
        verify(firmSearchProvider).searchFirms(authentication, "a", 100);
        verify(firmSearchProvider).searchFirms(authentication, "b", 10);
    }

    @Test
    @DisplayName("Should handle edge cases correctly")
    void testEdgeCases() {
        // Test exactly 1 character (should be processed)
        when(firmSearchProvider.searchFirms(authentication, "1", 100)).thenReturn(List.of());
        when(firmSearchProvider.searchFirms(authentication, "2", 10)).thenReturn(List.of());

        List<Map<String, String>> result1 = firmSearchController.getFirms(authentication, "1");
        assertThat(result1).isEmpty(); // Empty but provider was called

        List<Map<String, String>> result2 = firmSearchController.searchFirms(authentication, "2", 10);
        assertThat(result2).isEmpty(); // Empty but provider was called

        verify(firmSearchProvider).searchFirms(authentication, "1", 100);

        // Test query with leading/trailing spaces
        // Both getFirms and searchFirms trim the query before calling the provider
        when(firmSearchProvider.searchFirms(authentication, "a", 100)).thenReturn(List.of());
        when(firmSearchProvider.searchFirms(authentication, "b", 10)).thenReturn(List.of());

        List<Map<String, String>> result3 = firmSearchController.getFirms(authentication, "  a  ");
        assertThat(result3).isEmpty(); // Empty but provider was called (with trimmed "a")

        List<Map<String, String>> result4 = firmSearchController.searchFirms(authentication, "  b  ", 10);
        assertThat(result4).isEmpty(); // Empty but provider was called (with trimmed "b")

        // Verify the provider was called - both endpoints trim before calling the provider
        verify(firmSearchProvider).searchFirms(authentication, "a", 100);
        verify(firmSearchProvider).searchFirms(authentication, "b", 10);
    }

    @Test
    @DisplayName("Should delegate firm search to the resolved provider")
    void testSearchFirmsDelegatesToProvider() {
        // Given
        FirmDto firm = FirmDto.builder()
                .id(UUID.randomUUID())
                .name("Internal Firm")
                .code("IF001")
                .build();

        when(firmSearchProvider.searchFirms(authentication, "test", 10)).thenReturn(List.of(firm));

        // When
        List<Map<String, String>> result = firmSearchController.searchFirms(authentication, "test", 10);

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("name"))
                .isEqualTo("Internal Firm");

        verify(firmSearchProvider).searchFirms(authentication, "test", 10);
    }

    @Test
    @DisplayName("Should trim search query before delegating to provider")
    void testSearchFirmsTrimsQuery() {
        // Given
        when(firmSearchProvider.searchFirms(authentication, "test", 10)).thenReturn(List.of());

        // When
        firmSearchController.searchFirms(authentication, "  test  ", 10);

        // Then
        verify(firmSearchProvider).searchFirms(authentication, "test", 10);
        verify(firmSearchProvider, never()).searchFirms(authentication, "  test  ", 10);
    }
}
