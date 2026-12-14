package uk.gov.justice.laa.portal.landingpage.controller;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import uk.gov.justice.laa.portal.landingpage.auth.AuthenticatedUser;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClientException;
import uk.gov.justice.laa.portal.landingpage.config.UiLabelsProperties;
import uk.gov.justice.laa.portal.landingpage.constants.ModelAttributes;
import uk.gov.justice.laa.portal.landingpage.dto.AccountStatusHistoryDto;
import uk.gov.justice.laa.portal.landingpage.dto.AppDto;
import uk.gov.justice.laa.portal.landingpage.dto.AppRoleDto;
import uk.gov.justice.laa.portal.landingpage.dto.AuditTableSearchCriteria;
import uk.gov.justice.laa.portal.landingpage.dto.AuditUserDetailDto;
import uk.gov.justice.laa.portal.landingpage.dto.AuditUserDto;
import uk.gov.justice.laa.portal.landingpage.dto.CurrentUserDto;
import uk.gov.justice.laa.portal.landingpage.dto.DeleteUserAttemptAuditEvent;
import uk.gov.justice.laa.portal.landingpage.dto.DeleteUserSuccessAuditEvent;
import uk.gov.justice.laa.portal.landingpage.dto.EntraUserDto;
import uk.gov.justice.laa.portal.landingpage.dto.FirmDto;
import uk.gov.justice.laa.portal.landingpage.dto.PaginatedAuditUsers;
import uk.gov.justice.laa.portal.landingpage.dto.ReinviteUserAuditEvent;
import uk.gov.justice.laa.portal.landingpage.entity.DeleteUserReason;
import uk.gov.justice.laa.portal.landingpage.entity.EntraUser;
import static uk.gov.justice.laa.portal.landingpage.entity.InvitationStatus.VERIFICATION_SUCCESS;

import uk.gov.justice.laa.portal.landingpage.entity.InvitationStatus;
import uk.gov.justice.laa.portal.landingpage.entity.Permission;
import uk.gov.justice.laa.portal.landingpage.entity.UserProfile;
import uk.gov.justice.laa.portal.landingpage.entity.UserActivationRequest;
import uk.gov.justice.laa.portal.landingpage.forms.FirmSearchForm;
import uk.gov.justice.laa.portal.landingpage.forms.UserTypeForm;
import uk.gov.justice.laa.portal.landingpage.model.DeletedUser;
import uk.gov.justice.laa.portal.landingpage.model.ReactivationRequestStatus;
import uk.gov.justice.laa.portal.landingpage.repository.EntraUserRepository;
import uk.gov.justice.laa.portal.landingpage.service.AccessControlService;
import uk.gov.justice.laa.portal.landingpage.service.AuditExportService;
import uk.gov.justice.laa.portal.landingpage.service.AuditExportService.AuditCsvExport;
import uk.gov.justice.laa.portal.landingpage.service.EventService;
import uk.gov.justice.laa.portal.landingpage.service.ExternalUserPollingService;
import uk.gov.justice.laa.portal.landingpage.service.FirmService;
import uk.gov.justice.laa.portal.landingpage.service.LoginService;
import uk.gov.justice.laa.portal.landingpage.service.TechServicesClient;
import uk.gov.justice.laa.portal.landingpage.service.UserAccountStatusService;
import uk.gov.justice.laa.portal.landingpage.service.UserDeletionApiService;
import uk.gov.justice.laa.portal.landingpage.service.UserReactivationRequestService;
import uk.gov.justice.laa.portal.landingpage.service.UserService;
import uk.gov.justice.laa.portal.landingpage.techservices.GetUserResponse;
import uk.gov.justice.laa.portal.landingpage.techservices.SendUserVerificationEmailResponse;
import uk.gov.justice.laa.portal.landingpage.techservices.TechServicesApiResponse;
import uk.gov.justice.laa.portal.landingpage.techservices.TechServicesUser;
import uk.gov.justice.laa.portal.landingpage.utils.StatusTagClassUtil;
import uk.gov.justice.laa.portal.landingpage.viewmodel.DeleteUserReasonViewModel;

@Slf4j
@Controller
@RequiredArgsConstructor
@RequestMapping("/admin")
public class AuditController {
    private static final int ACCOUNT_STATUS_HISTORY_PAGE_SIZE = 10;

    private final UserService userService;
    private final LoginService loginService;
    private final EventService eventService;
    private final AccessControlService accessControlService;
    private final AuditExportService auditExportService;
    private final FirmService firmService;
    private final AuthenticatedUser authenticatedUser;
    private final TechServicesClient techServicesClient;
    private final UserAccountStatusService userAccountStatusService;
    private final ExternalUserPollingService externalUserPollingService;
    private final EntraUserRepository entraUserRepository;
    private final UserReactivationRequestService userReactivationRequestService;
    private final UiLabelsProperties uiLabelsProperties;
    private final StatusTagClassUtil statusTagClassUtil;
    private final UserDeletionApiService userDeletionApiService;

    @Value("${feature.flag.disable.user}")
    private boolean disableUserFeatureEnabled;

    /**
     * Display the User Access Audit Table
     * Shows all registered users including those without firm profiles
     */
    @GetMapping("/users/audit")
    @PreAuthorize("@accessControlService.authenticatedUserHasAnyGivenPermissions("
            + "T(uk.gov.justice.laa.portal.landingpage.entity.Permission).VIEW_AUDIT_TABLE)")
    public String displayAuditTable(
            @ModelAttribute AuditTableSearchCriteria criteria,
            Model model, Authentication authentication) {

        log.debug("AuditController.displayAuditTable - {}", criteria);

        // Apply user type filtering based on authenticated user's permissions (same logic as UserController)
        EntraUser entraUser = loginService.getCurrentEntraUser(authentication);
        boolean canSeeExternalUsers = accessControlService.authenticatedUserHasPermission(Permission.VIEW_EXTERNAL_USER);
        boolean canSeeInternalUsers = accessControlService.authenticatedUserHasPermission(Permission.VIEW_INTERNAL_USER);
        boolean canSeeAllUsers = canSeeExternalUsers && canSeeInternalUsers;

        UserTypeForm filteredUserType = criteria.getSelectedUserType();
        UUID filteredFirmId = criteria.getSelectedFirmId();
        String selectedUserType = criteria.getSelectedUserType() != null ? criteria.getSelectedUserType().name() : "";

        if (!canSeeAllUsers) {
            if (canSeeInternalUsers) {
                filteredUserType = UserTypeForm.INTERNAL;
                selectedUserType = selectedUserType.equalsIgnoreCase(UserTypeForm.INTERNAL.name()) ? UserTypeForm.INTERNAL.name() : UserTypeForm.ALL.name();
            } else {
                if (filteredUserType == null || filteredUserType == UserTypeForm.ALL || filteredUserType == UserTypeForm.INTERNAL) {
                    filteredUserType = UserTypeForm.ALL_EXTERNAL;
                    selectedUserType = UserTypeForm.ALL.name();
                }
                Optional<FirmDto> optionalFirm = firmService.getUserFirm(entraUser);
                if (optionalFirm.isPresent()) {
                    filteredFirmId = optionalFirm.get().getId();
                }
            }
        }

        // Get audit users with security-filtered user type and firm restriction
        PaginatedAuditUsers paginatedUsers = userService.getAuditUsers(
                criteria.getSearch(), filteredFirmId,
                criteria.getSilasRole(), criteria.getSelectedAppId(), filteredUserType,
                criteria.getPage(), criteria.getSize(), criteria.getSort(), criteria.getDirection(), false,
                criteria.getNeverActivated(), criteria.getSelectedSilasStatus());
        // Build firm search form using the effective (access-control-applied) firm ID so that the
        // export button correctly reflects the auto-applied firm for external single-firm users.
        FirmSearchForm firmSearchForm = new FirmSearchForm(criteria.getFirmSearch(),
                filteredFirmId == null ? null : filteredFirmId.toString());
        final String selectedSilasStatus = criteria.getSelectedSilasStatus() == null ? null : criteria.getSelectedSilasStatus().name();

        // Add attributes to model
        buildDisplayAuditTableModel(criteria, model, paginatedUsers, firmSearchForm);
        model.addAttribute("canSeeExternalUsers", canSeeExternalUsers);
        model.addAttribute("canSeeInternalUsers", canSeeInternalUsers);
        model.addAttribute("selectedUserType", selectedUserType);
        model.addAttribute("selectedSilasStatus", selectedSilasStatus);

        return "user-audit/users";
    }

    private void buildDisplayAuditTableModel(AuditTableSearchCriteria criteria, Model model,
            PaginatedAuditUsers paginatedUsers, FirmSearchForm firmSearchForm) {
        model.addAttribute("users", paginatedUsers.getUsers());
        model.addAttribute("accountStatusClasses", statusTagClassUtil.accountStatusClasses());
        model.addAttribute("requestedPageSize", criteria.getSize());
        model.addAttribute("actualPageSize", paginatedUsers.getUsers().size());
        model.addAttribute("page", criteria.getPage());
        model.addAttribute("totalUsers", paginatedUsers.getTotalUsers());
        model.addAttribute("totalPages", paginatedUsers.getTotalPages());
        model.addAttribute("search", criteria.getSearch());
        model.addAttribute("firmSearch", firmSearchForm);
        // Get all SiLAS roles for dropdown filter
        List<AppRoleDto> silasRoles = userService.getAllSilasRoles();
        model.addAttribute("silasRoles", silasRoles);
        List<AppDto> apps = userService.getApps();
        model.addAttribute("apps", apps);
        model.addAttribute("selectedSilasRole", criteria.getSilasRole() != null ? criteria.getSilasRole() : "");
        model.addAttribute("selectedAppId",
                criteria.getSelectedAppId() != null ? criteria.getSelectedAppId().toString() : "");
        model.addAttribute("selectedFirmName", criteria.getSelectedFirmName());
        model.addAttribute("inactiveSinceDate", criteria.getInactiveSinceDate());
        model.addAttribute("neverActivated", criteria.getNeverActivated() != null && criteria.getNeverActivated());
        model.addAttribute("sort", criteria.getSort());
        model.addAttribute("direction", criteria.getDirection());
        model.addAttribute("exportCsv",
                accessControlService.authenticatedUserHasPermission(Permission.EXPORT_AUDIT_DATA));
    }

    /**
     * Display detailed audit information for a specific user
     */
    @GetMapping("/users/audit/{id}")
    @PreAuthorize("@accessControlService.authenticatedUserHasAnyGivenPermissions("
            + "T(uk.gov.justice.laa.portal.landingpage.entity.Permission).VIEW_AUDIT_TABLE)")
    public String displayUserAuditDetail(@PathVariable("id") UUID userId,
            @RequestParam(name = "profilePage", defaultValue = "1") int profilePage,
            @RequestParam(name = "profileSize", defaultValue = "3") int profileSize,
            @RequestParam(name = "isEntraId", defaultValue = "false") boolean isEntraId,
            @RequestParam(name = "historyPage", defaultValue = "1") int historyPage,
            Model model) {

        log.debug(
                "AuditController.displayUserAuditDetail - userId: '{}', isEntraId: {}, profilePage: {}, profileSize: {}, historyPage: {}",
                userId, isEntraId, profilePage, profileSize, historyPage);

        AuditUserDetailDto userDetail;
        boolean canDisableUser;
        // Determine if this is an EntraUser ID or UserProfile ID
        if (isEntraId) {
            // Load user by EntraUser ID (for users without profiles)
            userDetail = userService.getAuditUserDetailByEntraId(userId);
        } else {
            // Try to load by UserProfile ID first (existing behavior)
            try {
                userDetail = userService.getAuditUserDetail(userId, profilePage, profileSize);
            } catch (IllegalArgumentException e) {
                // If profile not found, try as EntraUser ID
                log.debug("Profile not found with ID {}, attempting to load as EntraUser ID",
                        userId);
                userDetail = userService.getAuditUserDetailByEntraId(userId);
            }
        }

        TechServicesApiResponse<GetUserResponse> entraUserResponse = techServicesClient.getUser(userDetail.getEntraOid());
        if (entraUserResponse.isSuccess()) {
            TechServicesUser user = entraUserResponse.getData().getUser();

            OffsetDateTime lastLoginTime = user.getLastSignIn() != null
                    ? OffsetDateTime.parse(user.getLastSignIn())
                    : null;

            OffsetDateTime lastSuccessfulLoginTime = user.getLastSuccessfulSignIn() != null
                    ? OffsetDateTime.parse(user.getLastSuccessfulSignIn())
                    : null;

            Optional<Boolean> optionalAccountEnabled = Optional.of(entraUserResponse)
                    .map(TechServicesApiResponse::getData)
                    .map(GetUserResponse::getUser)
                    .map(TechServicesUser::getAccountEnabled);

            if (optionalAccountEnabled.isPresent()) {
                boolean accountEnabled = optionalAccountEnabled.get();
                if (accountEnabled != userDetail.isEnabled()) {
                    EntraUser entraUser = entraUserRepository.findById(UUID.fromString(userDetail.getUserId())).orElseThrow();
                    if (accountEnabled) {
                        externalUserPollingService.enableUserWithReason(user, entraUser);
                    } else {
                        externalUserPollingService.disableUserWithReason(user, entraUser);
                    }
                }
                userDetail.setEnabled(accountEnabled);
            }

            String disableUserReason = formatDisableUserReason(user);

            model.addAttribute("lastLogin", lastLoginTime);
            model.addAttribute("lastSuccessfulLogin", lastSuccessfulLoginTime);
            model.addAttribute("entraUser", entraUserResponse.getData().getUser());
            model.addAttribute("entraVerificationStatus", getEntraVerificationStatus(entraUserResponse));
            model.addAttribute("entraUserDisableReason", disableUserReason);
        }
        canDisableUser = accessControlService.canDisableUser(userDetail.getUserId());
        boolean showResendVerificationLink = accessControlService.canResendActivationForAuditUser(userDetail.getUserId());
        model.addAttribute("showResendVerificationLink", showResendVerificationLink);
        model.addAttribute("canReinviteUser", accessControlService.canReinviteExternalUser(userDetail.getEntraOid()));
        AccessControlService.EnablementFlags enablementFlags = disableUserFeatureEnabled
                ? accessControlService.getEnablementFlags(userDetail.getUserId())
                : new AccessControlService.EnablementFlags(false, false, false);
        UserActivationRequest userActivationRequest = userReactivationRequestService
                .findFirstByUserEntraIdOrderByCreatedAtDescVersionDesc(userDetail.getUserId())
                .orElse(null);
        boolean isActiveDelegateRequestPresent = userActivationRequest != null
                && !(userActivationRequest.getStatus() == ReactivationRequestStatus.APPROVED
                || userActivationRequest.getStatus() == ReactivationRequestStatus.REJECTED);
        EntraUserDto entraUserDto = userService.findUserByUserEntraId(userDetail.getEntraOid());
        boolean isUserAcceptedInvitation =  InvitationStatus.VERIFICATION_SUCCESS.equals(entraUserDto.getInvitationStatus());
        boolean canEnableUser = isUserAcceptedInvitation && !isActiveDelegateRequestPresent && enablementFlags.canEnable();
        boolean cannotEnableUser = enablementFlags.blockedByHierarchy();
        boolean canDelegateEnableUser = isUserAcceptedInvitation && !isActiveDelegateRequestPresent && enablementFlags.canDelegate();
        boolean canManageDelegateRequest = isActiveDelegateRequestPresent && accessControlService.canManageDelegateEnableUser(userDetail.getUserId());
        model.addAttribute("canManageDelegateEnableUser", canManageDelegateRequest);
        String latestRequestId = isActiveDelegateRequestPresent ? String.valueOf(userActivationRequest.getRequestId()) : null;
        ReactivationRequestStatus latestRequestStatus = isActiveDelegateRequestPresent ? userActivationRequest.getStatus() : null;
        boolean canTrackDelegateRequest = isActiveDelegateRequestPresent && !canManageDelegateRequest
                && accessControlService.canTrackDelegateEnableUser(userDetail.getUserId(), latestRequestId);
        model.addAttribute("canTrackDelegateEnableUser", canTrackDelegateRequest);


        // Add attributes to model
        model.addAttribute("user", userDetail);
        model.addAttribute("accountStatusClasses", statusTagClassUtil.accountStatusClasses());
        model.addAttribute("userProfileStatusClasses", statusTagClassUtil.userProfileStatusClasses());
        model.addAttribute("reactivationRequestStatusClasses", statusTagClassUtil.reactivationRequestStatusClasses());
        model.addAttribute("silasStatus", userService.determineStatusBadgeForAuditUser(userDetail).name());
        model.addAttribute("isActiveDelegateRequestPresent", isActiveDelegateRequestPresent);
        model.addAttribute("reactivationRequestStatus", latestRequestStatus);
        model.addAttribute("profileId", userId); // Add profile ID for pagination links
        model.addAttribute("requestId", latestRequestId);
        model.addAttribute("profilePage", profilePage);
        model.addAttribute("profileSize", profileSize);
        model.addAttribute("canDisableUser", disableUserFeatureEnabled && canDisableUser);
        model.addAttribute("canEnableUser", canEnableUser);
        model.addAttribute("cannotEnableUser", cannotEnableUser);
        model.addAttribute("canDelegateEnableUser", canDelegateEnableUser);
        model.addAttribute("userIsEnabled", userDetail.isEnabled());
        model.addAttribute("userActivated",
                Objects.equals(userDetail.getUserType(), "Internal") || Objects.equals(userDetail.getActivationStatus(), VERIFICATION_SUCCESS.name()));

        model.addAttribute("enableDeleteUser",
                accessControlService.canDeleteAuditUser(userDetail.getUserId()));
        addAccountStatusHistoryPageToModel(model, userDetail.getAccountStatusHistory(), historyPage);

        return "user-audit/details";
    }

    /**
     * Handle resending activation email
     */
    @GetMapping("/users/audit/{id}/resend-verification")
    @PreAuthorize("@accessControlService.authenticatedUserHasAnyGivenPermissions("
            + "T(uk.gov.justice.laa.portal.landingpage.entity.Permission).RESEND_VERIFICATION_EMAIL)")
    public String resendActivationEmail(@PathVariable("id") UUID userId, RedirectAttributes redirectAttributes) {

        handleResendVerification(String.valueOf(userId), redirectAttributes);

        return "redirect:/admin/users/audit/" + userId;

    }

    private String getEntraVerificationStatus(TechServicesApiResponse<GetUserResponse> entraUserResponse) {
        if (entraUserResponse.getData().getUser() != null
                && entraUserResponse.getData().getUser().getCustomSecurityAttributes() != null
                && entraUserResponse.getData().getUser().getCustomSecurityAttributes().getGuestUserStatus() != null
                && entraUserResponse.getData().getUser().getCustomSecurityAttributes().getGuestUserStatus().getInvitationProgress() != null) {
            return entraUserResponse.getData().getUser().getCustomSecurityAttributes().getGuestUserStatus().getInvitationProgress().name();
        }
        return "";
    }

    private String formatDisableUserReason(TechServicesUser user) {
        return Optional.ofNullable(user)
                .map(TechServicesUser::getCustomSecurityAttributes)
                .map(TechServicesUser.CustomSecurityAttributes::getGuestUserStatus)
                .map(TechServicesUser.GuestUserStatus::getDisabledReason)
                .map(userAccountStatusService::getDisableUserReasonNameByEntraDescription)
                .orElse("Unknown");
    }

    @GetMapping("/users/audit/entra/{id}/delete")
    @PreAuthorize("@accessControlService.canDeleteAuditUser(#id)")
    public String showDeleteUserStartPage(@PathVariable String id, Model model) {
        AuditUserDetailDto userDetail = userService.getAuditUserDetailByEntraId(UUID.fromString(id));
        model.addAttribute("user", userDetail);
        model.addAttribute("canDeactivateUser",
                disableUserFeatureEnabled && userDetail.isEnabled() && accessControlService.canDisableUser(id));
        model.addAttribute("canReinviteUser", accessControlService.canReinviteExternalUser(userDetail.getEntraOid()));
        // nosemgrep: java.spring.security.injection.tainted-sql-string.tainted-sql-string — not SQL; setting a view model page title attribute
        model.addAttribute(ModelAttributes.PAGE_TITLE, String.format("Delete %s", userDetail.getFullName()));
        model.addAttribute("deleteReturnUrl", "/admin/users/audit/" + userDetail.getUserId() + "?isEntraId=true");
        model.addAttribute("deleteContinueUrl", "/admin/users/audit/entra/" + userDetail.getUserId() + "/delete/reason");
        model.addAttribute("deactivateUserId", userDetail.getUserId());
        model.addAttribute("deactivateProfileId", userDetail.getActiveProfileId());
        model.addAttribute("deleteReferer", "audit");
        model.addAttribute("reinviteEntraOid", userDetail.getEntraOid());
        return "user-audit/delete-user-start-page";
    }

    /**
     * Display delete reason page for a user viewed via the Audit drill-down
     */
    @GetMapping("/users/audit/entra/{id}/delete/reason")
    @PreAuthorize("@accessControlService.canDeleteAuditUser(#id)")
    public String showDeleteUserAuditReason(@PathVariable String id, Model model) {
        log.debug("AuditController.deleteUserAuditConfirm - entraUserId: '{}'", id);

        AuditUserDetailDto userDetail = userService.getAuditUserDetailByEntraId(UUID.fromString(id));
        model.addAttribute("user", userDetail);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Remove access - " + userDetail.getFullName());
        populateDeleteReasonsModel(model);
        return "user-audit/delete-user-reason";
    }

    /**
     * Display complete detailed audit information for a specific user
     */
    @GetMapping("/users/audit/{id}/full")
    @PreAuthorize("@accessControlService.authenticatedUserHasAnyGivenPermissions("
            + "T(uk.gov.justice.laa.portal.landingpage.entity.Permission).VIEW_AUDIT_TABLE)")
    public String displayFullUserAuditDetail(@PathVariable("id") UUID userId,
                                             @RequestParam(name = "profilePage", defaultValue = "1") int profilePage,
                                             @RequestParam(name = "profileSize", defaultValue = "3") int profileSize,
                                             @RequestParam(name = "isEntraId", defaultValue = "false") boolean isEntraId,
                                             Model model) {

        log.debug(
                "AuditController.displayUserAuditDetail - userId: '{}', isEntraId: {}, profilePage: {}, profileSize: {}",
                userId, isEntraId, profilePage, profileSize);

        AuditUserDetailDto userDetail;
        boolean canDisableUser;

        // Determine if this is an EntraUser ID or UserProfile ID
        if (isEntraId) {
            // Load user by EntraUser ID (for users without profiles)
            userDetail = userService.getAuditUserDetailByEntraId(userId);
        } else {
            // Try to load by UserProfile ID first (existing behavior)
            try {
                userDetail = userService.getAuditUserDetail(userId, profilePage, profileSize);
            } catch (IllegalArgumentException e) {
                // If profile not found, try as EntraUser ID
                log.debug("Profile not found with ID {}, attempting to load as EntraUser ID",
                        userId);
                userDetail = userService.getAuditUserDetailByEntraId(userId);
            }
        }
        TechServicesApiResponse<GetUserResponse> entraUserResponse = techServicesClient.getUser(userDetail.getEntraOid());
        if (entraUserResponse.isSuccess()) {
            TechServicesUser user = entraUserResponse.getData().getUser();
            String disableUserReason = formatDisableUserReason(user);
            model.addAttribute("entraUser", entraUserResponse.getData().getUser());
            model.addAttribute("entraUserDisableReason", disableUserReason);
        }
        canDisableUser = accessControlService.canDisableUser(userDetail.getUserId());

        // Add attributes to model
        model.addAttribute("user", userDetail);
        model.addAttribute("silasStatus", userService.determineStatusBadgeForAuditUser(userDetail));
        model.addAttribute("profileId", userId); // Add profile ID for pagination links
        model.addAttribute("profilePage", profilePage);
        model.addAttribute("profileSize", profileSize);
        model.addAttribute("canDisableUser", disableUserFeatureEnabled && canDisableUser);
        model.addAttribute("userIsEnabled", userDetail.isEnabled());

        return "user-audit/full-details";
    }

    /**
     * Delete a user viewed via the Audit drill-down Notifies Entra and removes from database
     */
    @PostMapping("/users/audit/entra/{id}/delete")
    @PreAuthorize("@accessControlService.canDeleteAuditUser(#id)")
    public String deleteUserAudit(
            @PathVariable String id,
            @RequestParam(value = "reasonId", required = false) String reasonId,
            HttpSession session,
            Model model, RedirectAttributes redirectAttributes) {

        log.debug("AuditController.deleteUserAudit - entraUserId: '{}', reasonId: '{}'", id, reasonId);

        AuditUserDetailDto userDetail = userService.getAuditUserDetailByEntraId(UUID.fromString(id));
        UUID deleteReasonId;

        if (reasonId == null || reasonId.isBlank()) {
            model.addAttribute("user", userDetail);
            model.addAttribute("fieldErrorMessage", "Please select a reason.");
            model.addAttribute(ModelAttributes.PAGE_TITLE, "Remove access - " + userDetail.getFullName());
            populateDeleteReasonsModel(model);
            return "user-audit/delete-user-reason";
        }

        try {
            deleteReasonId = UUID.fromString(reasonId);
        } catch (IllegalArgumentException e) {
            model.addAttribute("user", userDetail);
            model.addAttribute("fieldErrorMessage", "Please select a valid reason.");
            model.addAttribute(ModelAttributes.PAGE_TITLE, "Remove access - " + userDetail.getFullName());
            populateDeleteReasonsModel(model);
            return "user-audit/delete-user-reason";
        }

        final UUID resolvedReasonId = deleteReasonId;

        Optional<DeleteUserReason> matchedReason =
                userService.getDeleteUserReasons(true)
                        .stream()
                        .filter(r -> r.getId().equals(resolvedReasonId))
                        .findFirst();

        if (matchedReason.isEmpty()) {
            model.addAttribute("user", userDetail);
            model.addAttribute("fieldErrorMessage", "Please select a valid reason.");
            model.addAttribute(ModelAttributes.PAGE_TITLE, "Remove access - " + userDetail.getFullName());
            populateDeleteReasonsModel(model);
            return "user-audit/delete-user-reason";
        }

        session.setAttribute("deleteReasonId", deleteReasonId);

        redirectAttributes.addAttribute("id", id);
        return "redirect:/admin/users/audit/entra/{id}/delete/check-answer";
    }

    @GetMapping("/users/audit/entra/{id}/delete/check-answer")
    @PreAuthorize("@accessControlService.canDeleteAuditUser(#id)")
    public String deleteUserAuditCheckAnswer(@PathVariable String id, HttpSession session,
                                             Model model, RedirectAttributes redirectAttributes) {

        AuditUserDetailDto userDetail = userService.getAuditUserDetailByEntraId(UUID.fromString(id));
        UUID deleteReasonId = (UUID) session.getAttribute("deleteReasonId");
        redirectAttributes.addAttribute("id", id);
        if (deleteReasonId == null) {
            return "redirect:/admin/users/audit/entra/{id}/delete/reason";
        }

        DeleteUserReason deleteReason =
                userService.getDeleteUserReasons(true)
                        .stream()
                        .filter(r -> r.getId().equals(deleteReasonId))
                        .findFirst()
                        .orElseThrow(() -> new RuntimeException("Delete reason not found."));

        model.addAttribute("user", userDetail);
        model.addAttribute("deleteReason", deleteReason);

        model.addAttribute(ModelAttributes.PAGE_TITLE, "Check answers - Remove access - " + userDetail.getFullName());

        return "user-audit/delete-user-check-answer";
    }

    @PostMapping("/users/audit/entra/{id}/delete/confirm")
    @PreAuthorize("@accessControlService.canDeleteAuditUser(#id)")
    public String confirmDeleteUserAudit(@PathVariable String id, Authentication authentication,
                                         HttpSession session, Model model, RedirectAttributes redirectAttributes,
                                         HttpServletResponse response) {

        AuditUserDetailDto userDetail = userService.getAuditUserDetailByEntraId(UUID.fromString(id));
        UUID deleteReasonId = (UUID) session.getAttribute("deleteReasonId");

        redirectAttributes.addAttribute("id", id);
        if (deleteReasonId == null) {
            return "redirect:/admin/users/audit/entra/{id}/delete/reason";
        }

        DeleteUserReason matchedReason =
                userService.getDeleteUserReasons(true)
                        .stream()
                        .filter(r -> r.getId().equals(deleteReasonId))
                        .findFirst()
                        .orElseThrow(() -> new RuntimeException("Delete reason not found."));

        String deleteReasonLabel = matchedReason.getLabel();

        if (userDeletionApiService.isEnabled()) {
            try {
                userDeletionApiService.deleteUser(authentication, userDetail.getEntraOid(), matchedReason.getCode());
            } catch (UserDataApiClientException exception) {
                model.addAttribute("user", userDetail);
                model.addAttribute("deleteReason", matchedReason);
                model.addAttribute(ModelAttributes.PAGE_TITLE,
                        "Check answers - Remove access - " + userDetail.getFullName());
                return UserDeletionApiErrorHandler.handle(
                        exception, "user-audit/delete-user-check-answer", model, response);
            }
        } else {
            EntraUser current = loginService.getCurrentEntraUser(authentication);
            UUID currentEntraOidUuid = UUID.fromString(current.getEntraOid());

            try {
                List<UserProfile> profiles = userService.getUserProfilesByEntraUserId(UUID.fromString(id));
                DeletedUser deletedUser;

                if (profiles == null || profiles.isEmpty()) {
                    deletedUser = userService.deleteEntraUserWithoutProfile(id, deleteReasonId, current.getId());
                } else {
                    deletedUser = userService.deleteExternalUser(
                            String.valueOf(profiles.getFirst().getId()), deleteReasonId, current.getEntraOid());
                }

                DeleteUserSuccessAuditEvent deleteUserAuditEvent =
                        new DeleteUserSuccessAuditEvent(deletedUser.getDeleteReasonLabel(),
                                currentEntraOidUuid,
                                deletedUser);
                eventService.logEvent(deleteUserAuditEvent);

            } catch (RuntimeException ex) {
                log.error("Failed to delete audit user {}: {}", id, ex.getMessage(), ex);
                DeleteUserAttemptAuditEvent deleteUserAttemptAuditEvent = new DeleteUserAttemptAuditEvent(
                        id, deleteReasonLabel, currentEntraOidUuid, ex.getMessage());

                eventService.logEvent(deleteUserAttemptAuditEvent);

                model.addAttribute("user", userDetail);
                model.addAttribute("deleteReason", matchedReason);
                model.addAttribute("globalErrorMessage", "User delete failed, please try again later");

                model.addAttribute(ModelAttributes.PAGE_TITLE,
                        "Check answers - Remove access - " + userDetail.getFullName());

                return "user-audit/delete-user-check-answer";
            }
        }

        session.removeAttribute("deleteReasonId");

        model.addAttribute("deletedUserFullName", userDetail.getFullName());
        model.addAttribute(ModelAttributes.PAGE_TITLE, "User deleted");

        return "user-audit/delete-user-success";
    }


    private void populateDeleteReasonsModel(Model model) {

        List<DeleteUserReasonViewModel> deleteReasons =
                userService.getDeleteUserReasons(true)
                        .stream()
                        .map(r -> {
                            DeleteUserReasonViewModel vm = new DeleteUserReasonViewModel();
                            vm.setId(r.getId());
                            vm.setCode(r.getCode());
                            String key = r.getLabel()
                                    .toLowerCase()
                                    .replaceAll("[^a-z0-9]+", "-");
                            vm.setLabel(uiLabelsProperties.getDeleteReasons()
                                            .getOrDefault(key, r.getLabel()));

                            return vm;
                        }).toList();
        model.addAttribute("deleteReasons", deleteReasons);
    }

    @GetMapping(value = "/users/audit/{id}/reinvite-user")
    @PreAuthorize("@accessControlService.canReinviteExternalUser(#entraOid.toString())")
    public String reinviteUser(@PathVariable("id") UUID entraOid, Model model) {
        AuditUserDetailDto userDetail = getReinviteUserDetail(entraOid);
        model.addAttribute("user", userDetail);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Re-invite " + userDetail.getFullName());
        return "reinvite-external-user";
    }

    @GetMapping("/users/audit/{id}/reinvite-user/check-answers")
    @PreAuthorize("@accessControlService.canReinviteExternalUser(#entraOid.toString())")
    public String reinviteUserCheckAnswers(@PathVariable("id") UUID entraOid, Model model) {
        AuditUserDetailDto userDetail = getReinviteUserDetail(entraOid);
        populateReinviteCheckAnswersModel(userDetail, model);
        return "reinvite-external-user-check-answers";
    }

    private void populateReinviteCheckAnswersModel(AuditUserDetailDto userDetail, Model model) {
        model.addAttribute("user", userDetail);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Check your answers - Re-invite " + userDetail.getFullName());
    }

    @PostMapping("/users/audit/{id}/reinvite-user/confirm")
    @PreAuthorize("@accessControlService.canReinviteExternalUser(#entraOid.toString())")
    public String confirmReinviteUser(@PathVariable("id") UUID entraOid, Authentication authentication,
                                     Model model, RedirectAttributes redirectAttributes) {
        AuditUserDetailDto userDetail = getReinviteUserDetail(entraOid);
        EntraUser currentUser = loginService.getCurrentEntraUser(authentication);
        UUID initiatedByOid = UUID.fromString(currentUser.getEntraOid());
        TechServicesApiResponse<Void> response = techServicesClient.reinviteUser(UUID.fromString(userDetail.getEntraOid()));
        ReinviteUserAuditEvent.Outcome outcome = response.isSuccess()
                ? ReinviteUserAuditEvent.Outcome.SUCCESS
                : "NOT_FOUND".equals(response.getError().getCode())
                    ? ReinviteUserAuditEvent.Outcome.USER_NOT_FOUND
                    : ReinviteUserAuditEvent.Outcome.API_FAILURE;
        eventService.logEvent(new ReinviteUserAuditEvent(userDetail, initiatedByOid, outcome));

        if (response.isSuccess()) {
            redirectAttributes.addFlashAttribute("reinvitedUser", userDetail);
            redirectAttributes.addAttribute("id", entraOid);
            return "redirect:/admin/users/audit/{id}/reinvite-user/success";
        }

        populateReinviteCheckAnswersModel(userDetail, model);
        model.addAttribute("reinviteError", outcome == ReinviteUserAuditEvent.Outcome.USER_NOT_FOUND
                ? "The user's existing Microsoft identity could not be found. No changes have been made to their SiLAS account."
                : "We could not complete the re-invite request. No changes have been made to the user's SiLAS account. Please try again.");
        return "reinvite-external-user-check-answers";
    }

    @GetMapping("/users/audit/{id}/reinvite-user/success")
    @PreAuthorize("@accessControlService.canReinviteExternalUser(#entraOid.toString())")
    public String reinviteUserSuccess(@PathVariable("id") UUID entraOid, Model model, RedirectAttributes redirectAttributes) {
        Object reinvitedUser = model.getAttribute("reinvitedUser");
        if (!(reinvitedUser instanceof AuditUserDetailDto userDetail)
                || !entraOid.toString().equals(userDetail.getEntraOid())) {
            redirectAttributes.addAttribute("id", entraOid);
            return "redirect:/admin/users/audit/{id}/reinvite-user";
        }
        model.addAttribute("user", userDetail);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "User re-invited");
        return "reinvite-external-user-success";
    }

    private AuditUserDetailDto getReinviteUserDetail(UUID entraOid) {
        EntraUserDto entraUser = userService.findUserByUserEntraId(entraOid.toString());
        return userService.getAuditUserDetailByEntraId(UUID.fromString(entraUser.getId()));
    }

    @GetMapping(value = "/users/audit/download", produces = "text/csv")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EXPORT_AUDIT_DATA)")
    public ResponseEntity<byte[]> downloadAuditCsv(@ModelAttribute AuditTableSearchCriteria criteria,
            Authentication authentication) {

        // Apply the same access-control firm/type restrictions as displayAuditTable so that
        // external single-firm users (whose firm is auto-applied server-side) can export CSV.
        boolean canSeeExternalUsers = accessControlService.authenticatedUserHasPermission(Permission.VIEW_EXTERNAL_USER);
        boolean canSeeInternalUsers = accessControlService.authenticatedUserHasPermission(Permission.VIEW_INTERNAL_USER);
        boolean canSeeAllUsers = canSeeExternalUsers && canSeeInternalUsers;

        UUID effectiveFirmId = criteria.getSelectedFirmId();
        UserTypeForm effectiveUserType = criteria.getSelectedUserType();

        if (!canSeeAllUsers) {
            if (canSeeInternalUsers) {
                effectiveUserType = UserTypeForm.INTERNAL;
            } else {
                if (effectiveUserType == null || effectiveUserType == UserTypeForm.ALL || effectiveUserType == UserTypeForm.INTERNAL) {
                    effectiveUserType = UserTypeForm.ALL_EXTERNAL;
                }
                EntraUser entraUser = loginService.getCurrentEntraUser(authentication);
                Optional<FirmDto> optionalFirm = firmService.getUserFirm(entraUser);
                if (optionalFirm.isPresent()) {
                    effectiveFirmId = optionalFirm.get().getId();
                }
            }
        }

        if (effectiveFirmId == null && effectiveUserType != UserTypeForm.INTERNAL) {
            log.warn("Invalid criteria provided for CSV export - firm ID must always be provided when external user type is selected. effectiveUserType: {}",
                    effectiveUserType);
            throw new RuntimeException("Invalid Search criteria provided");
        }

        if (effectiveFirmId != null && effectiveUserType == UserTypeForm.INTERNAL) {
            log.warn("Invalid criteria provided for CSV export - firm ID should not be provided when internal user type is selected. effectiveFirmId: {}",
                    effectiveFirmId);
            throw new RuntimeException("Invalid Search criteria provided");
        }

        final int pageSize = 500;
        int page = 1;

        List<String> filterSummary = Stream.of(
                        criteria.getSilasRole(),
                        effectiveUserType == null ? "" : String.valueOf(effectiveUserType),
                        criteria.getSelectedAppId() == null ? "" : String.valueOf(criteria.getSelectedAppId())
                )
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        String firmCode = "";
        String firmName = criteria.getSelectedFirmName();
        if (effectiveFirmId != null) {
            firmCode = firmService.getFirmCodeById(effectiveFirmId);
            if (firmName == null || firmName.isBlank()) {
                firmName = firmService.getFirmNameById(effectiveFirmId);
            }
        }
        List<AuditUserDto> firmData = new ArrayList<>(pageSize);

        PaginatedAuditUsers result;
        do {
            result = userService.getAuditUsers(
                    criteria.getSearch(),
                    effectiveFirmId,
                    criteria.getSilasRole(),
                    criteria.getSelectedAppId(),
                    effectiveUserType,
                    page,
                    pageSize,
                    criteria.getSort(),
                    criteria.getDirection(),
                    true,
                    criteria.getNeverActivated(),
                    criteria.getSelectedSilasStatus()
            );

            firmData.addAll(result.getUsers());
            page++;

        } while (!isLastPage(result, pageSize));

        if (result.getUsers().isEmpty()) {
            log.info("No audit users found for search criteria: {}", Arrays.toString(filterSummary.toArray()));
        }

        AuditCsvExport export = auditExportService.downloadAuditCsv(firmData, firmCode, firmName);
        String userId = authenticatedUser.getCurrentUser()
                .map(CurrentUserDto::getUserId)
                .map(Object::toString)
                .orElse("unknown");
        log.info("CSV Audit Export complete - actor= {}, timestamp= {}, Firm Code= {}, Filter Summary (Silas Role, "
                + "UserType, App Id)= {}, "
                + "row count= {}", userId, LocalDateTime.now(), firmCode, filterSummary, result.getUsers().size());


        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv"));
        headers.setContentDisposition(ContentDisposition.attachment().filename(export.filename()).build());

        return ResponseEntity.ok().headers(headers).body(export.bytes());
    }

    private boolean isLastPage(PaginatedAuditUsers page, int size) {
        return page.getUsers().size() < size;
    }

    /**
     * Display the Deleted Users page
     * Shows all deleted users with search and pagination
     */
    @GetMapping("/users/audit/deleted")
    @PreAuthorize("@accessControlService.authenticatedUserHasAnyGivenPermissions("
            + "T(uk.gov.justice.laa.portal.landingpage.entity.Permission).VIEW_AUDIT_TABLE)")
    public String displayDeletedUsers(
            @RequestParam(name = "search", required = false) String searchTerm,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "sort", defaultValue = "statusChangedDate") String sort,
            @RequestParam(name = "direction", defaultValue = "desc") String direction,
            Model model) {

        log.debug("AuditController.displayDeletedUsers - search: '{}', page: {}, size: {}, sort: {}, direction: {}",
                searchTerm, page, size, sort, direction);

        uk.gov.justice.laa.portal.landingpage.dto.PaginatedDeletedUsers paginatedDeletedUsers =
            userService.getDeletedUsers(searchTerm, page, size, sort, direction);

        model.addAttribute("deletedUsers", paginatedDeletedUsers.getDeletedUsers());
        model.addAttribute("search", searchTerm);
        model.addAttribute("page", page);
        model.addAttribute("size", size);
        model.addAttribute("sort", sort);
        model.addAttribute("direction", direction);
        model.addAttribute("totalDeletedUsers", paginatedDeletedUsers.getTotalDeletedUsers());
        model.addAttribute("totalPages", paginatedDeletedUsers.getTotalPages());
        model.addAttribute("currentPage", page);

        return "user-audit/deleted-users";
    }

    private void handleResendVerification(String id, RedirectAttributes redirectAttributes) {
        if (!accessControlService.canSendVerificationEmail(id)) {
            throw new AccessDeniedException("User does not have permission to send verification email.");
        }
        try {
            TechServicesApiResponse<SendUserVerificationEmailResponse> response = userService
                    .sendVerificationEmail(id);
            if (response.isSuccess()) {
                redirectAttributes.addFlashAttribute("successMessage", response.getData().getMessage());
            } else {
                redirectAttributes.addFlashAttribute("errorMessage", response.getError().getMessage());
            }
        } catch (RuntimeException runtimeException) {
            log.error("Error sending activation code for user profile: {}", id, runtimeException);
            throw runtimeException;
        }
    }

    private void addAccountStatusHistoryPageToModel(Model model, List<AccountStatusHistoryDto> history, int requestedPage) {
        List<AccountStatusHistoryDto> allRecords = history != null ? history : Collections.emptyList();
        int totalRecords = allRecords.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) totalRecords / ACCOUNT_STATUS_HISTORY_PAGE_SIZE));
        int currentPage = Math.min(Math.max(1, requestedPage), totalPages);
        int fromIndex = (currentPage - 1) * ACCOUNT_STATUS_HISTORY_PAGE_SIZE;
        int toIndex = Math.min(fromIndex + ACCOUNT_STATUS_HISTORY_PAGE_SIZE, totalRecords);

        model.addAttribute("accountStatusHistoryPage", allRecords.subList(fromIndex, toIndex));
        model.addAttribute("historyPage", currentPage);
        model.addAttribute("historyTotalPages", totalPages);
        model.addAttribute("historyTotalRecords", totalRecords);
        model.addAttribute("historyFirstRecord", totalRecords == 0 ? 0 : fromIndex + 1);
        model.addAttribute("historyLastRecord", toIndex);
    }
}
