package uk.gov.justice.laa.portal.landingpage.service;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import uk.gov.justice.laa.datauserapi.contracts.response.UserProfileDetailView;
import uk.gov.justice.laa.datauserapi.contracts.response.UserAccountSummaryView;
import uk.gov.justice.laa.datauserapi.contracts.request.UpdateUserDetailsRequest;
import uk.gov.justice.laa.portal.landingpage.client.RoleAssignmentContract;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClient;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClientException;
import uk.gov.justice.laa.portal.landingpage.client.UserProfileQuery;
import uk.gov.justice.laa.portal.landingpage.client.UserProfileQueryPage;
import uk.gov.justice.laa.portal.landingpage.dto.UserSearchResultsDto;
import uk.gov.justice.laa.portal.landingpage.entity.UserProfileSilasStatus;
import uk.gov.justice.laa.portal.landingpage.entity.UserType;
import uk.gov.justice.laa.portal.landingpage.model.PaginatedUsers;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserProfileQueryService {

    private static final Logger log = LoggerFactory.getLogger(UserProfileQueryService.class);

    private final UserDataApiClient userDataApiClient;
    private final OAuth2AuthorizedClientRepository authorizedClients;
    private final ObjectProvider<HttpServletRequest> requests;

    public PaginatedUsers search(UserProfileQuery query) {
        var result = call((token, oid, cid) -> userDataApiClient.queryUserProfiles(token, oid, cid, query));
        if (result == null || result.page() == null || result.items() == null
                || result.page().pageSize() < 1 || result.page().totalPages() < 0 || result.page().totalElements() < 0) {
            throw unavailable();
        }
        PaginatedUsers page = new PaginatedUsers();
        page.setUsers(result.items().stream().map(this::toSearchResult).toList());
        page.setTotalUsers(result.page().totalElements());
        page.setTotalPages(result.page().totalPages());
        return page;
    }

    public UserProfileDetailView getProfile(UUID profileId) {
        var profile = call((token, oid, cid) -> userDataApiClient.queryUserProfileById(token, oid, cid, profileId));
        if (profile == null || !profileId.equals(profile.userProfileId()) || profile.fullName() == null
                || profile.email() == null || profile.userType() == null || profile.profileStatus() == null
                || profile.roles() == null || profile.roles().stream().anyMatch(Objects::isNull)
                || (profile.offices() != null && profile.offices().stream().anyMatch(Objects::isNull))) {
            throw unavailable();
        }
        return profile;
    }

    public UserAccountSummaryView getAccount(UUID entraObjectId) {
        var result = call((token, oid, cid) -> userDataApiClient.queryUserAccount(token, oid, cid, entraObjectId));
        if (result == null || result.userAccount() == null
                || !entraObjectId.toString().equalsIgnoreCase(result.userAccount().userEntraObjectId())
                || result.userAccount().firstName() == null || result.userAccount().lastName() == null
                || result.userAccount().email() == null) {
            throw unavailable();
        }
        return result.userAccount();
    }

    public boolean updateDetails(UpdateUserDetailsRequest request) {
        var result = call((token, oid, cid) -> userDataApiClient.updateUserDetails(token, oid, cid, request));
        if (result == null) {
            throw unavailable();
        }
        return result.success();
    }

    public List<RoleAssignmentContract.Role> assignableRoles(UUID profileId) {
        var result = call((token, oid, cid) -> userDataApiClient.queryAssignableRoles(token, oid, cid, profileId));
        if (result == null) {
            log.warn("Assignable-roles response was null for profileId={}", profileId);
            throw unavailable();
        }
        if (!validRoles(result.items())) {
            log.warn("Assignable-roles response failed validation for profileId={}: items={}", profileId, result.items());
            throw unavailable();
        }
        return result.items();
    }

    public void assignRoles(UUID profileId, List<UUID> roleIds) {
        var command = new RoleAssignmentContract.Command(profileId, roleIds);
        var result = call((token, oid, cid) -> userDataApiClient.assignAppRoles(token, oid, cid, command));
        // assign-app-roles returns the shared CommandResult{success, message} shape, not an echo of
        // the roles granted - there's no role list to cross-check the request against.
        if (result == null || !result.success()) {
            log.warn("Assign-app-roles failed for profileId={}, roleIds={}: result={}", profileId, roleIds, result);
            throw unavailable();
        }
    }

    /**
     * Replaces the complete role set for each app in {@code appsAndRoles} - an empty role set
     * removes all roles for that app - leaving any app omitted from the map untouched.
     * Unlike {@link #assignRoles}, this can both grant and revoke roles in a single call.
     */
    public void updateRoles(UUID profileId, Map<UUID, Set<UUID>> appsAndRoles) {
        var appRoleSelections = appsAndRoles.entrySet().stream()
                .map(entry -> new RoleAssignmentContract.AppRoleSelection(entry.getKey(), entry.getValue()))
                .toList();
        var command = new RoleAssignmentContract.UpdateCommand(profileId, appRoleSelections);
        var result = call((token, oid, cid) -> userDataApiClient.updateAppRoles(token, oid, cid, command));
        // update-app-roles returns the shared CommandResult{success, message} shape (plus an
        // appRoles field we don't need), same as assign-app-roles.
        if (result == null || !result.success()) {
            log.warn("Update-app-roles failed for profileId={}, appsAndRoles={}: result={}", profileId, appsAndRoles, result);
            throw unavailable();
        }
    }

    private boolean validRoles(List<RoleAssignmentContract.Role> roles) {
        var ids = new HashSet<UUID>();
        return roles != null && roles.stream().allMatch(role -> role != null && role.appRoleId() != null
                && role.name() != null && !role.name().isBlank() && ids.add(role.appRoleId()));
    }

    private UserSearchResultsDto toSearchResult(UserProfileQueryPage.Profile profile) {
        if (profile == null || profile.fullName() == null || profile.email() == null) {
            throw unavailable();
        }
        // userProfileId and userType are legitimately null for accounts that have not yet had a
        // profile activated (e.g. invited users awaiting sign-up), so they're carried through as
        // null; profileStatus defaults to UNKNOWN since the table always renders a status tag.
        UserType userType = profile.userType() == null ? null : UserType.valueOf(profile.userType().name());
        UserProfileSilasStatus silasStatus = profile.profileStatus() == null ? UserProfileSilasStatus.UNKNOWN
                : UserProfileSilasStatus.valueOf(profile.profileStatus().name());
        return new UserSearchResultsDto(profile.userProfileId(), Boolean.TRUE.equals(profile.activeProfile()),
                userType, null, null, silasStatus,
                Boolean.TRUE.equals(profile.multiFirmUser()), null, null,
                profile.fullName(), profile.email(), null, profile.firmName(), null, false, Boolean.TRUE.equals(profile.hasAppRoles()));
    }

    private <T> T call(UserDataApiSession.ApiCall<T> query) {
        try {
            return UserDataApiSession.call(authorizedClients, requests.getObject(), query);
        } catch (RestClientException e) {
            // Response-body deserialization failures (e.g. a contract mismatch with the data API)
            // surface here as RestClientException with no onStatus log, so log it explicitly.
            log.warn("Data API call failed: {}", e.toString(), e);
            throw unavailable();
        }
    }

    private UserDataApiClientException unavailable() {
        return new UserDataApiClientException("User profile operation unavailable", 503);
    }
}
