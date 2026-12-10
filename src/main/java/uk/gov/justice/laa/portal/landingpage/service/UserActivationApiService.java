package uk.gov.justice.laa.portal.landingpage.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import uk.gov.justice.laa.datauserapi.contracts.request.DeactivateUserRequest;
import uk.gov.justice.laa.datauserapi.contracts.request.ReactivateUserRequest;
import uk.gov.justice.laa.datauserapi.contracts.response.CommandResult;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClient;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClientException;
import uk.gov.justice.laa.portal.landingpage.config.DataApiFeatureFlagService;

import java.util.UUID;

/**
 * Deactivates/reactivates a user account through laa-data-user-api when the activation
 * migration flag is enabled. The data API performs the downstream Entra/tech-services
 * call itself; this application only calls {@code TechServicesClient} directly when disabled.
 */
@Service
public class UserActivationApiService {

    private static final Logger LOGGER = LoggerFactory.getLogger(UserActivationApiService.class);

    private final UserDataApiClient userDataApiClient;
    private final DataApiCaller dataApiCaller;
    private final DataApiFeatureFlagService featureFlags;

    public UserActivationApiService(UserDataApiClient userDataApiClient,
                                    DataApiCaller dataApiCaller,
                                    DataApiFeatureFlagService featureFlags) {
        this.userDataApiClient = userDataApiClient;
        this.dataApiCaller = dataApiCaller;
        this.featureFlags = featureFlags;
    }

    public boolean isEnabled() {
        return featureFlags.isUserActivationDataApiEnabled();
    }

    public void deactivateUser(String userEntraObjectId, String deactivateReason) {
        CommandResult result = dataApiCaller.call((token, oid, correlationId) ->
                userDataApiClient.deactivateUser(token, oid, correlationId, new DeactivateUserRequest(
                        UUID.fromString(userEntraObjectId), deactivateReason)));

        if (result == null || !result.success()) {
            LOGGER.error("Data API did not confirm user deactivation: status=502");
            throw new UserDataApiClientException("Data API did not confirm user deactivation", 502);
        }
    }

    public void reactivateUser(String userEntraObjectId, String comments) {
        CommandResult result = dataApiCaller.call((token, oid, correlationId) ->
                userDataApiClient.reactivateUser(token, oid, correlationId, new ReactivateUserRequest(
                        UUID.fromString(userEntraObjectId), comments)));

        if (result == null || !result.success()) {
            LOGGER.error("Data API did not confirm user reactivation: status=502");
            throw new UserDataApiClientException("Data API did not confirm user reactivation", 502);
        }
    }
}
