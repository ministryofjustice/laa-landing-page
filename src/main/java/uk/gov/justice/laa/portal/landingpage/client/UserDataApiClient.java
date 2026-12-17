package uk.gov.justice.laa.portal.landingpage.client;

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
 * Client for calling laa-data-user-api on behalf of the signed-in user.
 *
 * <p>Implementations must acquire an OBO access token scoped for laa-data-user-api
 * (grant type {@code urn:ietf:params:oauth2:grant-type:jwt-bearer}) and propagate
 * the {@code X-Correlation-ID} header on every outbound request.
 *
 * <p>The data API identifies the caller solely from the validated JWT {@code oid} claim —
 * no Graph lookup is performed.
 */
public interface UserDataApiClient {

    /**
     * Calls {@code GET /api/v1/me} on laa-data-user-api using an OBO token
     * derived from the supplied {@code userAccessToken}.
     *
     * @param userAccessToken  the signed-in user's OAuth2 access token (used in OBO exchange)
     * @param userOid          the user's Entra OID — used as the OBO token cache key
     * @param correlationId    value to pass as {@code X-Correlation-ID}; generate one if null
     * @return {@link UserProfileDetailView} for the signed-in user
     * @throws UserDataApiClientException on 4xx or 5xx response
     */
    UserProfileDetailView me(String userAccessToken, String userOid, String correlationId);

    CurrentUserPermissions currentUserPermissions(String userAccessToken, String userOid, String correlationId);

    UserProfileQueryPage queryUserProfiles(String userAccessToken, String userOid, String correlationId, UserProfileQuery query);

    UserProfileDetailView queryUserProfileById(String userAccessToken, String userOid, String correlationId, UUID profileId);

    UserView queryUserAccount(String userAccessToken, String userOid, String correlationId, UUID entraObjectId);

    CommandResult updateUserDetails(String userAccessToken, String userOid, String correlationId,
                                    UpdateUserDetailsRequest request);

    RoleAssignmentContract.Options queryAssignableRoles(String userAccessToken, String userOid, String correlationId, UUID profileId);

    CommandResult assignAppRoles(String userAccessToken, String userOid, String correlationId,
                                  RoleAssignmentContract.Command command);

    /**
     * Calls {@code POST /api/v1/commands/user-profiles/update-app-roles}. Unlike
     * {@link #assignAppRoles}, this replaces the complete role set for each app listed in the
     * command — an empty role set removes all roles for that app — while any app omitted from the
     * command is left untouched.
     */
    CommandResult updateAppRoles(String userAccessToken, String userOid, String correlationId,
                                  RoleAssignmentContract.UpdateCommand command);

    /**
     * Calls {@code GET /api/v1/queries/firms}. {@code pageNumber} is zero-indexed.
     * {@code sortBy} uses the API format {@code field,direction}, e.g. {@code name,asc}.
     *
     * @param firm     optional free-text firm filter; may be null
     * @param firmType optional firm type filter, sent as the {@code firm_type} query param using the
     *                 enum name (e.g. {@code LEGAL_SERVICES_PROVIDER}); may be null
     * @throws UserDataApiClientException on 4xx or 5xx response
     */
    FirmPageResponse queryFirms(String userAccessToken, String userOid, String correlationId,
                                String firm, String firmType, int pageNumber, int pageSize, String sortBy);

    /**
     * Calls {@code GET /api/v1/queries/firms/search} (type-ahead).
     *
     * @throws UserDataApiClientException on 4xx or 5xx response
     */
    FirmSearchResponse queryFirmsSearch(String userAccessToken, String userOid, String correlationId,
                                        String query, int limit);

    /**
     * Calls {@code GET /api/v1/queries/firms/{firmId}}.
     *
     * @throws UserDataApiClientException on 4xx or 5xx response
     */
    FirmResponse queryFirmById(String userAccessToken, String userOid, String correlationId, String firmId);

    /**
     * Calls {@code GET /api/v1/queries/firms/{firmId}/offices}.
     *
     * @throws UserDataApiClientException on 4xx or 5xx response
     */
    FirmOfficesResponse queryFirmOffices(String userAccessToken, String userOid, String correlationId, String firmId);

    /**
     * Calls {@code POST /api/v1/commands/firms/bulk-deactivate-users}.
     *
     * @throws UserDataApiClientException on 4xx or 5xx response
     */
    CommandResult bulkDeactivateFirmUsers(String userAccessToken, String userOid, String correlationId,
                                          BulkDeactivateFirmUsersRequest request);

    /**
     * Calls {@code GET /api/v1/queries/users} filtered by {@code email_query}, which the API
     * matches as a case-insensitive substring. {@code pageNumber} is zero-indexed.
     *
     * @throws UserDataApiClientException on 4xx or 5xx response
     */
    UserAccountSummaryPage queryUsersByEmail(String userAccessToken, String userOid, String correlationId,
                                             String emailQuery, int pageNumber, int pageSize);

    /**
     * Calls {@code POST /api/v1/commands/users/create}. Returns the created account on 201.
     *
     * @throws UserDataApiClientException on 4xx or 5xx response, including 409 for an existing account
     */
    CreateUserAccountResponse createUser(String userAccessToken, String userOid, String correlationId,
                                         CreateUserAccountRequest request);

    /**
     * Calls {@code POST /api/v1/commands/users/delete}.
     *
     * @throws UserDataApiClientException on 4xx or 5xx response
     */
    CommandResult deleteUser(String userAccessToken, String userOid, String correlationId,
                             DeleteUserRequest request);

    /**
     * Calls {@code POST /api/v1/commands/users/deactivate}. The data API performs the
     * downstream Entra/tech-services deactivation itself.
     *
     * @throws UserDataApiClientException on 4xx or 5xx response
     */
    CommandResult deactivateUser(String userAccessToken, String userOid, String correlationId,
                                 DeactivateUserRequest request);

    /**
     * Calls {@code POST /api/v1/commands/users/reactivate}. The data API performs the
     * downstream Entra/tech-services reactivation itself.
     *
     * @throws UserDataApiClientException on 4xx or 5xx response
     */
    CommandResult reactivateUser(String userAccessToken, String userOid, String correlationId,
                                 ReactivateUserRequest request);
}
