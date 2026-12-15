package uk.gov.justice.laa.portal.landingpage.service;

import org.springframework.stereotype.Service;
import uk.gov.justice.laa.datauserapi.contracts.request.ConvertToMultiFirmRequest;
import uk.gov.justice.laa.datauserapi.contracts.response.CommandResult;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClient;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClientException;
import uk.gov.justice.laa.portal.landingpage.config.DataApiFeatureFlagService;

import java.util.UUID;

@Service
public class UserMultiFirmConversionApiService {

    private final UserDataApiClient userDataApiClient;
    private final DataApiCaller dataApiCaller;
    private final DataApiFeatureFlagService featureFlags;

    public UserMultiFirmConversionApiService(UserDataApiClient userDataApiClient,
                                             DataApiCaller dataApiCaller,
                                             DataApiFeatureFlagService featureFlags) {
        this.userDataApiClient = userDataApiClient;
        this.dataApiCaller = dataApiCaller;
        this.featureFlags = featureFlags;
    }

    public boolean isEnabled() {
        return featureFlags.isConvertUserToMultiFirmDataApiEnabled();
    }

    public void convert(UUID userEntraObjectId) {
        CommandResult result = dataApiCaller.call((token, oid, correlationId) ->
                userDataApiClient.convertUserToMultiFirm(token, oid, correlationId,
                        new ConvertToMultiFirmRequest(userEntraObjectId)));
        if (result == null || !result.success()) {
            throw new UserDataApiClientException("Data API did not confirm multi-firm conversion", 502);
        }
    }
}
