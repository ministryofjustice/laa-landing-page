package uk.gov.justice.laa.portal.landingpage.service.firmsearch;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import uk.gov.justice.laa.portal.landingpage.config.DataApiFeatureFlagService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FirmSearchProviderResolverTest {

    @Mock
    private LocalFirmSearchProvider localFirmSearchProvider;

    @Mock
    private DataApiFirmSearchProvider dataApiFirmSearchProvider;

    @Mock
    private DataApiFeatureFlagService dataApiFeatureFlagService;

    private FirmSearchProviderResolver resolver;

    @BeforeEach
    void setUp() {
        resolver = new FirmSearchProviderResolver(localFirmSearchProvider, dataApiFirmSearchProvider,
                dataApiFeatureFlagService);
    }

    @Test
    void resolveReturnsDataApiProviderWhenFlagIsOn() {
        when(dataApiFeatureFlagService.isFirmSearchDataApiEnabled()).thenReturn(true);

        assertThat(resolver.resolve()).isSameAs(dataApiFirmSearchProvider);
    }

    @Test
    void resolveReturnsLocalProviderWhenFlagIsOff() {
        when(dataApiFeatureFlagService.isFirmSearchDataApiEnabled()).thenReturn(false);

        assertThat(resolver.resolve()).isSameAs(localFirmSearchProvider);
    }
}
