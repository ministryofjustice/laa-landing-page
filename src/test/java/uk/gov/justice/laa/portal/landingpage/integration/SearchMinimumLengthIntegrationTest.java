package uk.gov.justice.laa.portal.landingpage.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import uk.gov.justice.laa.portal.landingpage.config.DataApiFeatureFlagService;
import uk.gov.justice.laa.portal.landingpage.controller.FirmSearchController;
import uk.gov.justice.laa.portal.landingpage.service.CreateUserApiService;
import uk.gov.justice.laa.portal.landingpage.service.firmsearch.FirmSearchProvider;
import uk.gov.justice.laa.portal.landingpage.service.firmsearch.FirmSearchProviderResolver;

/**
 * Unit tests to verify search minimum length validation works correctly.
 * Tests that 1-character searches are now processed (not blocked by minimum length validation).
 */
@ExtendWith(MockitoExtension.class)
public class SearchMinimumLengthIntegrationTest {

    private FirmSearchController firmSearchController;

    @Mock private FirmSearchProviderResolver firmSearchProviderResolver;
    @Mock private FirmSearchProvider firmSearchProvider;
    @Mock private Authentication authentication;
    @Mock private DataApiFeatureFlagService dataApiFeatureFlagService;
    @Mock private CreateUserApiService createUserApiService;

    @BeforeEach
    void setUp() {
        firmSearchController = new FirmSearchController(
            firmSearchProviderResolver, dataApiFeatureFlagService, createUserApiService
        );
    }

    @Test
    public void testEmptyQueriesReturnEmpty() {
        // Empty queries should return empty lists (due to validation)
        List<Map<String, String>> result1 = firmSearchController.searchFirms(authentication, "", 10);
        assertThat(result1).isEmpty();

        List<Map<String, String>> result2 = firmSearchController.searchFirms(authentication, "   ", 10);
        assertThat(result2).isEmpty();

        // Verify that the provider was not resolved for empty queries
        verify(firmSearchProviderResolver, never()).resolve();
    }

    @Test
    public void testSingleCharacterQueriesWorkInternal() {
        // Setup mocks
        when(firmSearchProviderResolver.resolve()).thenReturn(firmSearchProvider);
        when(firmSearchProvider.searchFirms(authentication, "A", 10)).thenReturn(List.of());

        // Single character queries should now work (not return empty due to minimum length restriction)
        List<Map<String, String>> result = firmSearchController.searchFirms(authentication, "A", 10);
        assertThat(result).isNotNull();

        // Verify that the provider was called for single character queries
        verify(firmSearchProvider).searchFirms(authentication, "A", 10);
    }

    @Test
    public void testSingleCharacterQueriesWorkExternal() {
        // Setup mocks
        when(firmSearchProviderResolver.resolve()).thenReturn(firmSearchProvider);
        when(firmSearchProvider.searchFirms(authentication, "B", 100)).thenReturn(List.of());

        // Single character queries should now work (not return empty due to minimum length restriction)
        List<Map<String, String>> result = firmSearchController.getFirms(authentication, "B");
        assertThat(result).isNotNull();

        // Verify that the provider was called for single character queries
        verify(firmSearchProvider).searchFirms(authentication, "B", 100);
    }
}
