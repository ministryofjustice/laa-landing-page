package uk.gov.justice.laa.portal.landingpage.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import uk.gov.justice.laa.datauserapi.contracts.domain.UserAccountStatus;
import uk.gov.justice.laa.datauserapi.contracts.domain.UserProfileSilasStatus;
import uk.gov.justice.laa.datauserapi.contracts.domain.UserType;
import uk.gov.justice.laa.datauserapi.contracts.request.BulkDeactivateFirmUsersRequest;
import uk.gov.justice.laa.datauserapi.contracts.request.CreateUserAccountRequest;
import uk.gov.justice.laa.datauserapi.contracts.request.DeactivateUserRequest;
import uk.gov.justice.laa.datauserapi.contracts.request.DeleteUserRequest;
import uk.gov.justice.laa.datauserapi.contracts.request.ReactivateUserRequest;
import uk.gov.justice.laa.datauserapi.contracts.request.UpdateUserDetailsRequest;
import uk.gov.justice.laa.datauserapi.contracts.response.CommandResult;
import uk.gov.justice.laa.datauserapi.contracts.response.CreateUserAccountResponse;
import uk.gov.justice.laa.datauserapi.contracts.response.FirmOfficesResponse;
import uk.gov.justice.laa.datauserapi.contracts.response.FirmPageResponse;
import uk.gov.justice.laa.datauserapi.contracts.response.FirmResponse;
import uk.gov.justice.laa.datauserapi.contracts.response.FirmSearchResponse;
import uk.gov.justice.laa.datauserapi.contracts.response.UserAccountSummaryPage;
import uk.gov.justice.laa.datauserapi.contracts.response.UserProfileDetailView;
import uk.gov.justice.laa.datauserapi.contracts.response.UserView;
import uk.gov.justice.laa.portal.landingpage.dto.CurrentUserPermissions;

import java.util.UUID;

/**
 * No-op implementation of {@link UserDataApiClient}.
 *
 * <p>Active when {@code app.enable.user.data.api.call=false}.
 * Use this in local development environments where laa-data-user-api is not reachable.
 * Set {@code USER_DATA_API_CALLS_ENABLED=false} to activate.
 */
@Service
@ConditionalOnProperty(name = "app.enable.user.data.api.call", havingValue = "false")
public class DoNothingUserDataApiClient implements UserDataApiClient {

    private final Logger logger = LoggerFactory.getLogger(getClass());

    @Override
    public UserProfileDetailView me(String userAccessToken, String userOid, String correlationId) {
        logger.debug("DoNothing: skipping data API /me call (USER_DATA_API_CALLS_ENABLED=false)");
        return new UserProfileDetailView(
                UUID.fromString(userOid.isBlank() ? "00000000-0000-0000-0000-000000000000" : userOid), true,
                UserType.EXTERNAL, "", "", "", "", false, UserAccountStatus.ACTIVE, UserProfileSilasStatus.COMPLETE,
                false, UUID.randomUUID(), false, false, null, null);
    }

    @Override
    public CurrentUserPermissions currentUserPermissions(String userAccessToken, String userOid, String correlationId) {
        throw disabled();
    }

    @Override
    public UserProfileQueryPage queryUserProfiles(String userAccessToken, String userOid, String correlationId, UserProfileQuery query) {
        throw disabled();
    }

    @Override
    public UserProfileDetailView queryUserProfileById(String userAccessToken, String userOid, String correlationId, UUID profileId) {
        throw disabled();
    }

    @Override
    public UserView queryUserAccount(String userAccessToken, String userOid, String correlationId, UUID entraObjectId) {
        throw disabled();
    }

    @Override
    public CommandResult updateUserDetails(String userAccessToken, String userOid, String correlationId,
                                           UpdateUserDetailsRequest request) {
        throw disabled();
    }

    @Override
    public FirmPageResponse queryFirms(String userAccessToken, String userOid, String correlationId,
                                       String firm, String firmType, int pageNumber, int pageSize, String sortBy) {
        throw disabled();
    }

    @Override
    public FirmResponse queryFirmById(String userAccessToken, String userOid, String correlationId, String firmId) {
        throw disabled();
    }

    @Override
    public FirmSearchResponse queryFirmsSearch(String userAccessToken, String userOid, String correlationId,
                                               String query, int limit) {
        throw disabled();
    }

    @Override
    public FirmOfficesResponse queryFirmOffices(String userAccessToken, String userOid, String correlationId,
                                                String firmId) {
        throw disabled();
    }

    @Override
    public CommandResult bulkDeactivateFirmUsers(String userAccessToken, String userOid, String correlationId,
                                                 BulkDeactivateFirmUsersRequest request) {
        throw disabled();
    }

    @Override
    public UserAccountSummaryPage queryUsersByEmail(String userAccessToken, String userOid, String correlationId,
                                                    String emailQuery, int pageNumber, int pageSize) {
        throw disabled();
    }

    @Override
    public CreateUserAccountResponse createUser(String userAccessToken, String userOid, String correlationId,
                                                CreateUserAccountRequest request) {
        throw disabled();
    }

    @Override
    public CommandResult deleteUser(String userAccessToken, String userOid, String correlationId,
                                    DeleteUserRequest request) {
        throw disabled();
    }

    @Override
    public CommandResult deactivateUser(String userAccessToken, String userOid, String correlationId,
                                        DeactivateUserRequest request) {
        throw disabled();
    }

    @Override
    public CommandResult reactivateUser(String userAccessToken, String userOid, String correlationId,
                                        ReactivateUserRequest request) {
        throw disabled();
    }

    private UserDataApiClientException disabled() {
        logger.error("Data API call requested but USER_DATA_API_CALLS_ENABLED=false");
        return new UserDataApiClientException("Data API calls are disabled", 503);
    }

    @Override
    public RoleAssignmentContract.Options queryAssignableRoles(String userAccessToken, String userOid, String correlationId, UUID profileId) {
        throw disabled();
    }

    @Override
    public CommandResult assignAppRoles(String userAccessToken, String userOid, String correlationId,
                                         RoleAssignmentContract.Command command) {
        throw disabled();
    }

    @Override
    public CommandResult updateAppRoles(String userAccessToken, String userOid, String correlationId,
                                         RoleAssignmentContract.UpdateCommand command) {
        throw disabled();
    }
}
