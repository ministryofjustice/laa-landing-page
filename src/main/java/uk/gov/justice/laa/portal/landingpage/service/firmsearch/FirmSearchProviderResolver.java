package uk.gov.justice.laa.portal.landingpage.service.firmsearch;

import org.springframework.stereotype.Component;
import uk.gov.justice.laa.portal.landingpage.config.DataApiFeatureFlagService;

/**
 * Resolves the {@link FirmSearchProvider} using the configured feature flag.
 */
@Component
public class FirmSearchProviderResolver {

    private final LocalFirmSearchProvider localProvider;
    private final DataApiFirmSearchProvider dataApiProvider;
    private final DataApiFeatureFlagService dataApiFeatureFlagService;

    public FirmSearchProviderResolver(LocalFirmSearchProvider localProvider,
                                      DataApiFirmSearchProvider dataApiProvider,
                                      DataApiFeatureFlagService dataApiFeatureFlagService) {
        this.localProvider = localProvider;
        this.dataApiProvider = dataApiProvider;
        this.dataApiFeatureFlagService = dataApiFeatureFlagService;
    }

    public FirmSearchProvider resolve() {
        return dataApiFeatureFlagService.isFirmSearchDataApiEnabled() ? dataApiProvider : localProvider;
    }
}
