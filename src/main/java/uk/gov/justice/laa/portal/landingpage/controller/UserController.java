package uk.gov.justice.laa.portal.landingpage.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jetbrains.annotations.NotNull;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.ClientAuthorizationRequiredException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.web.util.UriUtils;
import org.springframework.web.util.UrlPathHelper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import uk.gov.justice.laa.datauserapi.contracts.response.CreateUserAccountResponse;
import uk.gov.justice.laa.datauserapi.contracts.response.UserProfileDetailView;
import uk.gov.justice.laa.datauserapi.contracts.response.UserAccountSummaryView;
import uk.gov.justice.laa.datauserapi.contracts.request.UpdateUserDetailsRequest;
import uk.gov.justice.laa.portal.landingpage.client.RoleAssignmentContract;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClientException;
import uk.gov.justice.laa.portal.landingpage.client.UserProfileQuery;
import uk.gov.justice.laa.portal.landingpage.config.DataApiFeatureFlagService;
import uk.gov.justice.laa.portal.landingpage.config.UiLabelsProperties;
import uk.gov.justice.laa.portal.landingpage.constants.ModelAttributes;
import uk.gov.justice.laa.portal.landingpage.dto.AppDto;
import uk.gov.justice.laa.portal.landingpage.dto.AppRoleDto;
import uk.gov.justice.laa.portal.landingpage.dto.ConvertToMultiFirmAuditEvent;
import uk.gov.justice.laa.portal.landingpage.dto.CreateUserAuditEvent;
import uk.gov.justice.laa.portal.landingpage.dto.CurrentUserDto;
import uk.gov.justice.laa.portal.landingpage.dto.DeleteUserAttemptAuditEvent;
import uk.gov.justice.laa.portal.landingpage.dto.DeleteUserSuccessAuditEvent;
import uk.gov.justice.laa.portal.landingpage.dto.EntraUserDto;
import uk.gov.justice.laa.portal.landingpage.dto.FirmDto;
import uk.gov.justice.laa.portal.landingpage.dto.OfficeDto;
import uk.gov.justice.laa.portal.landingpage.dto.UpdateUserAuditEvent;
import uk.gov.justice.laa.portal.landingpage.dto.UserProfileDto;
import uk.gov.justice.laa.portal.landingpage.dto.UserSearchCriteria;
import uk.gov.justice.laa.portal.landingpage.entity.AppType;
import uk.gov.justice.laa.portal.landingpage.entity.DeleteUserReason;
import uk.gov.justice.laa.portal.landingpage.entity.EntraUser;
import uk.gov.justice.laa.portal.landingpage.entity.FirmType;
import uk.gov.justice.laa.portal.landingpage.entity.InvitationStatus;
import uk.gov.justice.laa.portal.landingpage.entity.Office;
import uk.gov.justice.laa.portal.landingpage.entity.Permission;
import uk.gov.justice.laa.portal.landingpage.entity.UserActivationRequest;
import uk.gov.justice.laa.portal.landingpage.entity.UserProfile;
import uk.gov.justice.laa.portal.landingpage.entity.UserProfileSilasStatus;
import uk.gov.justice.laa.portal.landingpage.entity.UserProfileStatus;
import uk.gov.justice.laa.portal.landingpage.entity.UserType;
import uk.gov.justice.laa.portal.landingpage.entity.UserTypeReasonDisable;
import uk.gov.justice.laa.portal.landingpage.exception.BadRequestException;
import uk.gov.justice.laa.portal.landingpage.exception.CreateUserDetailsIncompleteException;
import uk.gov.justice.laa.portal.landingpage.exception.TechServicesClientException;
import uk.gov.justice.laa.portal.landingpage.forms.ApplicationsForm;
import uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm;
import uk.gov.justice.laa.portal.landingpage.forms.DelegateReactivateUserCommentForm;
import uk.gov.justice.laa.portal.landingpage.forms.DisableUserReasonForm;
import uk.gov.justice.laa.portal.landingpage.forms.EditUserDetailsForm;
import uk.gov.justice.laa.portal.landingpage.forms.FirmReassignmentForm;
import uk.gov.justice.laa.portal.landingpage.forms.FirmSearchForm;
import uk.gov.justice.laa.portal.landingpage.forms.MultiFirmForm;
import uk.gov.justice.laa.portal.landingpage.forms.OfficesForm;
import uk.gov.justice.laa.portal.landingpage.forms.ReassignmentReasonForm;
import uk.gov.justice.laa.portal.landingpage.forms.RolesForm;
import uk.gov.justice.laa.portal.landingpage.forms.UserDetailsForm;
import uk.gov.justice.laa.portal.landingpage.model.DeletedUser;
import uk.gov.justice.laa.portal.landingpage.model.OfficeModel;
import uk.gov.justice.laa.portal.landingpage.model.PaginatedUsers;
import uk.gov.justice.laa.portal.landingpage.model.ReactivationRequestStatus;
import uk.gov.justice.laa.portal.landingpage.model.UserRole;
import uk.gov.justice.laa.portal.landingpage.service.AccessControlService;
import uk.gov.justice.laa.portal.landingpage.service.AppRoleService;
import uk.gov.justice.laa.portal.landingpage.service.AppService;
import uk.gov.justice.laa.portal.landingpage.service.CreateUserApiService;
import uk.gov.justice.laa.portal.landingpage.service.EmailValidationService;
import uk.gov.justice.laa.portal.landingpage.service.EventService;
import static uk.gov.justice.laa.portal.landingpage.service.FirmComparatorByRelevance.relevance;
import uk.gov.justice.laa.portal.landingpage.service.FirmService;
import uk.gov.justice.laa.portal.landingpage.service.LoginService;
import uk.gov.justice.laa.portal.landingpage.service.NotificationService;
import uk.gov.justice.laa.portal.landingpage.service.OfficeService;
import uk.gov.justice.laa.portal.landingpage.service.RoleAssignmentService;
import uk.gov.justice.laa.portal.landingpage.service.UserAccountStatusService;
import uk.gov.justice.laa.portal.landingpage.service.UserDeletionApiService;
import uk.gov.justice.laa.portal.landingpage.service.UserProfileQueryService;
import uk.gov.justice.laa.portal.landingpage.service.UserReactivationRequestService;
import uk.gov.justice.laa.portal.landingpage.service.UserService;
import uk.gov.justice.laa.portal.landingpage.techservices.SendUserVerificationEmailResponse;
import uk.gov.justice.laa.portal.landingpage.techservices.TechServicesApiResponse;
import uk.gov.justice.laa.portal.landingpage.utils.CcmsRoleGroupsUtil;
import static uk.gov.justice.laa.portal.landingpage.utils.RestUtils.getListFromHttpSession;
import static uk.gov.justice.laa.portal.landingpage.utils.RestUtils.getObjectFromHttpSession;
import static uk.gov.justice.laa.portal.landingpage.utils.RestUtils.getSetFromHttpSession;
import uk.gov.justice.laa.portal.landingpage.utils.RolesUtils;
import uk.gov.justice.laa.portal.landingpage.utils.StatusTagClassUtil;
import uk.gov.justice.laa.portal.landingpage.utils.UserUtils;
import uk.gov.justice.laa.portal.landingpage.viewmodel.AppRoleViewModel;
import uk.gov.justice.laa.portal.landingpage.viewmodel.DeleteUserReasonViewModel;
import uk.gov.justice.laa.portal.landingpage.viewmodel.DisableUserReasonViewModel;

/**
 * User Controller
 */
@Slf4j
@Controller
@RequiredArgsConstructor
@RequestMapping("/admin")
public class UserController {

    public static final String NO_OFFICES = "NO_OFFICES";
    public static final String ALL = "ALL";
    private static final int FIRM_FALLBACK_SEARCH_LIMIT = 100;
    private static final int HTTP_BAD_REQUEST = 400;
    private static final int HTTP_CONFLICT = 409;
    private static final String EMAIL_ALREADY_EXISTS_MESSAGE = "Email address already exists";
    private static final String EMAIL_ALREADY_EXISTS_ATTRIBUTE = "createUserEmailAlreadyExists";
    private final LoginService loginService;
    private final UserService userService;
    private final OfficeService officeService;
    private final EventService eventService;
    private final FirmService firmService;
    private final ModelMapper mapper;
    private final AccessControlService accessControlService;
    private final RoleAssignmentService roleAssignmentService;
    private final EmailValidationService emailValidationService;
    private final AppRoleService appRoleService;
    private final AppService appService;
    private final UserAccountStatusService userAccountStatusService;
    private final NotificationService notificationService;
    private final UserReactivationRequestService userReactivationRequestService;
    private final UiLabelsProperties uiLabelsProperties;
    private final StatusTagClassUtil statusTagClassUtil;
    private final UserProfileQueryService userProfileQueryService;
    private final DataApiFeatureFlagService dataApiFeatureFlagService;
    private final CreateUserApiService createUserApiService;
    private final UserDeletionApiService userDeletionApiService;

    @Value("${feature.flag.manage-users.data-api:false}")
    private boolean manageUsersDataApiEnabled;

    @Value("${feature.flag.manage-users.assign-roles-data-api:false}")
    private boolean assignRolesDataApiEnabled;


    @Value("${feature.flag.disable.user}")
    public boolean disableUserFeatureEnabled;

    @Value("${feature.flag.edit.user.details}")
    public boolean editUserDetailFeatureEnabled;

    @GetMapping("/users")
    @PreAuthorize("@accessControlService.authenticatedUserHasAnyGivenPermissions(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).VIEW_EXTERNAL_USER,"
            + "T(uk.gov.justice.laa.portal.landingpage.entity.Permission).VIEW_INTERNAL_USER)")
    public String displayAllUsers(
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "sort", required = false) String sort,
            @RequestParam(name = "direction", required = false) String direction,
            @RequestParam(name = "usertype", required = false) String usertype,
            @RequestParam(name = "search", required = false, defaultValue = "") String search,
            @RequestParam(name = "showFirmAdmins", required = false) boolean showFirmAdmins,
            @RequestParam(name = "backButton", required = false) boolean backButton,
            @RequestParam(name = "showMultiFirmUsers", required = false) boolean showMultiFirmUsers,
            FirmSearchForm firmSearchForm,
            Model model, HttpSession session, Authentication authentication) {

        // Process request parameters and handle session filters
        search = search == null ? "" : search.trim();
        Map<String, Object> processedFilters = processRequestFilters(size, page, sort, direction, usertype, search,
                showFirmAdmins, showMultiFirmUsers, backButton, session, firmSearchForm);
        size = (Integer) processedFilters.get("size");
        page = (Integer) processedFilters.get("page");
        sort = (String) processedFilters.get("sort");
        direction = (String) processedFilters.get("direction");
        usertype = (String) processedFilters.get("usertype");
        search = (String) processedFilters.get("search");
        firmSearchForm = (FirmSearchForm) processedFilters.get("firmSearchForm");
        showFirmAdmins = Boolean.parseBoolean(String.valueOf(processedFilters.get("showFirmAdmins")));
        showMultiFirmUsers = Boolean.parseBoolean(String.valueOf(processedFilters.get("showMultiFirmUsers")));

        PaginatedUsers paginatedUsers;
        EntraUser entraUser = loginService.getCurrentEntraUser(authentication);
        boolean internal = userService.isInternal(entraUser.getId());
        // Debug logging
        log.debug(
                "UserController.displayAllUsers - search: '{}', firmSearch: '{}', showFirmAdmins: {}, showMultiFirmUsers: {}",
                search, firmSearchForm, showFirmAdmins, showMultiFirmUsers);

        if (manageUsersDataApiEnabled) {
            size = Math.clamp(size, 1, 100);
            page = Math.max(1, page);
            paginatedUsers = searchUserProfiles(page, size, sort, direction, usertype, search,
                    firmSearchForm, showFirmAdmins, showMultiFirmUsers);
        } else {
            paginatedUsers = searchLocalUsers(entraUser, internal, page, size, sort, direction, search,
                    firmSearchForm, showFirmAdmins, showMultiFirmUsers);
        }

        String successMessage = getObjectFromHttpSession(session, "successMessage", String.class).orElse(null);
        if (successMessage != null) {
            model.addAttribute("successMessage", successMessage);
            // Clear the success message from the session to avoid showing it again
            session.removeAttribute("successMessage");
        }

        boolean allowDelegateUserAccess = accessControlService
                .authenticatedUserHasAnyGivenPermissions(Permission.DELEGATE_EXTERNAL_USER_ACCESS,
                        Permission.DELEGATE_EXTERNAL_USER_ACCESS_INTERNAL);

        model.addAttribute("users", paginatedUsers.getUsers());
        model.addAttribute("userProfileStatusClasses", statusTagClassUtil.userProfileStatusClasses());
        model.addAttribute("requestedPageSize", size);
        model.addAttribute("actualPageSize", paginatedUsers.getUsers().size());
        model.addAttribute("page", page);
        model.addAttribute("totalUsers", paginatedUsers.getTotalUsers());
        model.addAttribute("totalPages", paginatedUsers.getTotalPages());
        model.addAttribute("search", search);
        model.addAttribute("firmSearch", firmSearchForm);
        model.addAttribute("sort", sort);
        model.addAttribute("direction", direction);
        model.addAttribute("usertype", usertype);
        model.addAttribute("internal", internal);
        model.addAttribute("showFirmAdmins", showFirmAdmins);
        model.addAttribute("showMultiFirmUsers", showMultiFirmUsers);
        model.addAttribute("allowDelegateUserAccess", allowDelegateUserAccess);
        boolean allowCreateUser = accessControlService.authenticatedUserHasPermission(Permission.CREATE_EXTERNAL_USER);
        model.addAttribute("allowCreateUser", allowCreateUser);
        boolean allowViewReactivationRequests = accessControlService.authenticatedUserHasPermission(Permission.VIEW_EXTERNAL_USER)
                && userReactivationRequestService.hasAnyReactivationAccess(authentication);
        model.addAttribute("allowViewReactivationRequests", allowViewReactivationRequests);

        // If firmSearchForm is already populated from session (e.g., validation
        // errors), keep it
        FirmSearchForm existingForm = getObjectFromHttpSession(session, "firmSearchForm", FirmSearchForm.class).orElse(null);
        if (existingForm != null) {
            firmSearchForm = existingForm;
            session.removeAttribute("firmSearchForm");
        }

        model.addAttribute("firmSearchForm", firmSearchForm);

        model.addAttribute(ModelAttributes.PAGE_TITLE, "Manage your users");

        return "users";
    }

    private PaginatedUsers searchUserProfiles(int page, int size, String sort, String direction, String userType, String search,
                                             FirmSearchForm firmSearch, boolean firmAdmins, boolean multiFirmUsers) {
        String sortField = switch (sort == null ? "" : sort) {
            case "firmName", "email", "userType" -> sort;
            case "userProfileStatus" -> "silasStatus";
            default -> "fullName";
        };
        String firmId = null;
        if (firmSearch.getSelectedFirmId() != null) {
            firmId = firmService.getFirmCodeById(firmSearch.getSelectedFirmId());
            if (firmId == null || firmId.isBlank()) {
                throw new UserDataApiClientException("Unknown selected firm", 400);
            }
        }
        String type = "INTERNAL".equalsIgnoreCase(userType) ? "INTERNAL"
                : "EXTERNAL".equalsIgnoreCase(userType) ? "EXTERNAL" : null;
        return userProfileQueryService.search(new UserProfileQuery(page - 1, size,
                sortField + ("desc".equalsIgnoreCase(direction) ? ",desc" : ",asc"), search, type,
                firmId == null ? firmSearch.getFirmSearch() : null, firmId, firmAdmins, multiFirmUsers));
    }

    private PaginatedUsers searchLocalUsers(EntraUser entraUser, boolean internal, int page, int size, String sort,
                                           String direction, String search, FirmSearchForm firmSearchForm,
                                           boolean showFirmAdmins, boolean showMultiFirmUsers) {
        PaginatedUsers paginatedUsers;
        boolean canSeeAllUsers = accessControlService.authenticatedUserHasPermission(Permission.VIEW_INTERNAL_USER)
                && accessControlService.authenticatedUserHasPermission(Permission.VIEW_EXTERNAL_USER);
        if (canSeeAllUsers) {
            UserSearchCriteria searchCriteria = new UserSearchCriteria(search, firmSearchForm, null,
                    showFirmAdmins, showMultiFirmUsers);
            paginatedUsers = userService.getPageOfUsersBySearch(searchCriteria, page, size, sort, direction);
        } else if (accessControlService.authenticatedUserHasPermission(Permission.VIEW_INTERNAL_USER)) {
            UserSearchCriteria searchCriteria = new UserSearchCriteria(search, firmSearchForm, UserType.INTERNAL,
                    showFirmAdmins, showMultiFirmUsers);
            paginatedUsers = userService.getPageOfUsersBySearch(searchCriteria, page, size, sort, direction);
        } else if (accessControlService.authenticatedUserHasPermission(Permission.VIEW_EXTERNAL_USER) && internal) {
            UserSearchCriteria searchCriteria = new UserSearchCriteria(search, firmSearchForm, UserType.EXTERNAL,
                    showFirmAdmins, showMultiFirmUsers);
            paginatedUsers = userService.getPageOfUsersBySearch(searchCriteria, page, size, sort, direction);
        } else {
            // External user - restrict to their firm only
            Optional<FirmDto> optionalFirm = firmService.getUserFirm(entraUser);
            if (optionalFirm.isPresent()) {
                // Check if user is trying to access a specific firm via firmSearchForm
                UUID selectedFirmId = firmSearchForm != null ? firmSearchForm.getSelectedFirmId() : null;
                if (selectedFirmId != null && !optionalFirm.get().getId().equals(selectedFirmId)) {
                    throw new RuntimeException("Firm access denied");
                }
                FirmSearchForm searchForm = Optional.ofNullable(firmSearchForm)
                        .orElse(FirmSearchForm.builder().build());
                searchForm.setSelectedFirmId(optionalFirm.get().getId());
                UserSearchCriteria searchCriteria = new UserSearchCriteria(search, searchForm, UserType.EXTERNAL,
                        showFirmAdmins, showMultiFirmUsers);
                paginatedUsers = userService.getPageOfUsersBySearch(searchCriteria, page, size, sort, direction);
            } else {
                // Shouldn't happen, but return nothing if external user has no firm
                paginatedUsers = new PaginatedUsers();
            }
        }

        return paginatedUsers;
    }

    /**
     * Helper method to check if filters contain any active (non-default) values
     */
    private boolean hasActiveFilters(Map<String, Object> filters) {
        if (filters == null) {
            return false;
        }

        // Check if any filter has a non-default value
        String search = (String) filters.get("search");
        String usertype = (String) filters.get("usertype");
        String sort = (String) filters.get("sort");
        String direction = (String) filters.get("direction");
        boolean showFirmAdmins = Boolean.parseBoolean(String.valueOf(filters.get("showFirmAdmins")));
        boolean showMultiFirmUsers = Boolean.parseBoolean(String.valueOf(filters.get("showMultiFirmUsers")));
        Integer size = (Integer) filters.get("size");
        Integer page = (Integer) filters.get("page");
        FirmSearchForm firmSearchForm = (FirmSearchForm) filters.get("firmSearchForm");

        return (search != null && !search.isEmpty())
                || (usertype != null && !usertype.isEmpty())
                || (sort != null && !sort.isEmpty())
                || (direction != null && !direction.isEmpty())
                || showFirmAdmins
                || showMultiFirmUsers
                || (size != null && size != 10)
                || (page != null && page != 1)
                || (firmSearchForm != null
                        && firmSearchForm.getSelectedFirmId() != null
                        && firmSearchForm.getFirmSearch() != null
                        && !firmSearchForm.getFirmSearch().isEmpty());
    }

    @GetMapping("/users/edit/{id}")
    @PreAuthorize("@accessControlService.canEditUser(#id)")
    public String editUser(@PathVariable String id, Model model) {
        Optional<UserProfileDto> optionalUser = userService.getUserProfileById(id);
        if (optionalUser.isPresent()) {
            UserProfileDto user = optionalUser.get();
            List<AppRoleDto> roles = userService.getUserAppRolesByUserId(user.getId().toString());
            model.addAttribute("user", user);
            model.addAttribute("roles", roles);
            model.addAttribute(ModelAttributes.PAGE_TITLE, "Edit user - " + user.getFullName());
        }
        return "edit-user";
    }

    /**
     * Manage user via graph SDK
     */
    @GetMapping("/users/manage/{id}")
    @PreAuthorize("@accessControlService.canReadManageUserProfile(#id)")
    public String manageUser(@PathVariable String id, Model model, HttpSession session, Authentication authentication) {
        UserProfileDetailView apiProfile = null;
        if (manageUsersDataApiEnabled) {
            apiProfile = userProfileQueryService.getProfile(parseAssignmentId(id));
            if (!accessControlService.canAccessUser(id)) {
                return displayApiUserProfile(id, model, apiProfile);
            }
            model.addAttribute("profile", apiProfile);
            model.addAttribute("apiRoleAssignmentEnabled", assignRolesDataApiEnabled
                    && "EXTERNAL".equals(apiProfile.userType().name()));
            model.addAttribute("showApiRoleAssignment", assignRolesDataApiEnabled
                    && "EXTERNAL".equals(apiProfile.userType().name())
                    && accessControlService.hasCachedExternalRoleAssignmentPermission());
        }

        UserProfileDto user = userService.getUserProfileById(id).orElseThrow();

        List<AppRoleDto> userAppRoles = user.getAppRoles() != null
                ? user.getAppRoles().stream()
                        .filter(appRoleDto -> appRoleDto.getApp().isEnabled())
                        .map(appRoleDto -> mapper.map(appRoleDto, AppRoleDto.class))
                        .sorted()
                        .collect(Collectors.toList())
                : Collections.emptyList();
        List<OfficeDto> userOffices = user.getOffices() != null ? user.getOffices() : Collections.emptyList();
        final boolean isAccessGranted = userService.isAccessGranted(user.getId().toString());
        final boolean canEditUser = accessControlService.canEditUser(user.getId().toString());
        final boolean canGrantUserAccess = accessControlService.canGrantUserAccess(user.getId().toString());
        final boolean canEditUserRoleAssignments = accessControlService.canEditUserAppRoleAssignments(user.getId().toString());

        UserProfileSilasStatus silasStatus = userService.calculateSilasStatusForUserProfile(user);

        // Check if user has any roles assigned
        final boolean userHasRoles = apiProfile != null
                ? !apiProfile.roles().isEmpty()
                : !userAppRoles.isEmpty();

        model.addAttribute("user", user);
        model.addAttribute("silasStatus", silasStatus);
        model.addAttribute("userProfileStatusClasses", statusTagClassUtil.userProfileStatusClasses());
        model.addAttribute("accountStatusClasses", statusTagClassUtil.accountStatusClasses());
        model.addAttribute("reactivationRequestStatusClasses", statusTagClassUtil.reactivationRequestStatusClasses());
        model.addAttribute("userAppRoles", userAppRoles);
        model.addAttribute("userOffices", userOffices);
        model.addAttribute("isAccessGranted", isAccessGranted);
        model.addAttribute("userHasRoles", userHasRoles);
        boolean externalUser = UserType.EXTERNAL == user.getUserType();
        model.addAttribute("externalUser", externalUser);

        UserProfile editorUserProfile = loginService.getCurrentProfile(authentication);
        boolean editorInternalUser = UserType.INTERNAL == editorUserProfile.getUserType();
        boolean canViewAllProfiles = externalUser && editorInternalUser
                && accessControlService.authenticatedUserHasPermission(Permission.VIEW_EXTERNAL_USER);

        model.addAttribute("canViewAllProfiles", canViewAllProfiles);
        model.addAttribute("editorInternalUser", editorInternalUser);

        boolean hasViewOfficePermission = accessControlService
                .authenticatedUserHasPermission(Permission.VIEW_USER_OFFICE);

        boolean hasEditOfficePermission = accessControlService
                .authenticatedUserHasPermission(Permission.EDIT_USER_OFFICE);

        boolean canManageOffices = hasEditOfficePermission && canEditUser;

        boolean showOfficesTab = hasViewOfficePermission || canManageOffices;

        boolean isInternalUser = userService.isInternal(user.getEntraUser().getId());

        model.addAttribute("showOfficesTab", showOfficesTab);
        model.addAttribute("canManageOffices", canManageOffices);
        model.addAttribute("isInternalUser", isInternalUser);

        model.addAttribute("canEditUser", canEditUser);
        model.addAttribute("canGrantUserAccess", canGrantUserAccess);
        model.addAttribute("canEditUserRoleAssignments", canEditUserRoleAssignments);

        model.addAttribute(ModelAttributes.PAGE_TITLE, "Manage user - " + user.getFullName());
        final boolean canDeleteUser = accessControlService.canDeleteUser(id);
        model.addAttribute("canDeleteUser", canDeleteUser);

        final boolean canDisableUser = disableUserFeatureEnabled
                && accessControlService.canDisableUser(user.getEntraUser().getId());
        model.addAttribute("canDisableUser", canDisableUser);
        Optional<UserActivationRequest> userActivationRequest = userReactivationRequestService
                .findFirstByUserEntraIdOrderByCreatedAtDescVersionDesc(user.getEntraUser().getId());
        boolean isActiveDelegateRequestPresent = userActivationRequest.isPresent()
                && !(userActivationRequest.get().getStatus() == ReactivationRequestStatus.APPROVED
                || userActivationRequest.get().getStatus() == ReactivationRequestStatus.REJECTED);
        boolean canManageDelegateEnableUser = isActiveDelegateRequestPresent && accessControlService.canManageDelegateEnableUser(user.getEntraUser().getId());
        model.addAttribute("canManageDelegateEnableUser", isActiveDelegateRequestPresent && canManageDelegateEnableUser);
        String latestRequestId = isActiveDelegateRequestPresent ? String.valueOf(userActivationRequest.get().getRequestId()) : null;
        boolean canTrackDelegateRequest = isActiveDelegateRequestPresent && !canManageDelegateEnableUser
                && accessControlService.canTrackDelegateEnableUser(user.getEntraUser().getId(), latestRequestId);
        model.addAttribute("isActiveDelegateRequestPresent", isActiveDelegateRequestPresent);
        model.addAttribute("canTrackDelegateEnableUser", canTrackDelegateRequest);
        model.addAttribute("requestId", latestRequestId);
        model.addAttribute("reactivationRequestStatus", isActiveDelegateRequestPresent
                ? userActivationRequest.get().getStatus() : null);
        AccessControlService.EnablementFlags enablementFlags = disableUserFeatureEnabled
                ? accessControlService.getEnablementFlags(user.getEntraUser().getId())
                : new AccessControlService.EnablementFlags(false, false, false);
        boolean isUserAcceptedInvitation = InvitationStatus.VERIFICATION_SUCCESS.equals(user.getEntraUser().getInvitationStatus());
        model.addAttribute("canEnableUser", isUserAcceptedInvitation && !canTrackDelegateRequest && !canManageDelegateEnableUser && enablementFlags.canEnable());
        model.addAttribute("cannotEnableUser", enablementFlags.blockedByHierarchy());
        boolean canDelegateEnableUser = isUserAcceptedInvitation && !isActiveDelegateRequestPresent && enablementFlags.canDelegate();
        model.addAttribute("canDelegateEnableUser", canDelegateEnableUser);
        final boolean userIsEnabled = user.getEntraUser().isEnabled();
        model.addAttribute("userIsEnabled", userIsEnabled);
        boolean showResendVerificationLink = accessControlService.canSendVerificationEmail(id);
        model.addAttribute("showResendVerificationLink", showResendVerificationLink);
        boolean userHasActiveReactivationRequest = !user.getEntraUser().isEnabled()
                && userReactivationRequestService.hasOpenReactivationRequest(UUID.fromString(user.getEntraUser().getId()));
        boolean canConvertToMultiFirm = externalUser
                && !userHasActiveReactivationRequest
                && accessControlService.canConvertUserToMultiFirm(user.getEntraUser().getId());
        model.addAttribute("canConvertUserToMultiFirm", canConvertToMultiFirm);
        model.addAttribute("userActivated", isInternalUser
                || user.getEntraUser().getInvitationStatus() == InvitationStatus.VERIFICATION_SUCCESS);

        // Check if current user can reassign firms (External User Admin permission + target is external user)
        boolean canReassignFirm = externalUser
                && !userHasActiveReactivationRequest
                && accessControlService.authenticatedUserHasPermission(Permission.EDIT_USER_FIRM);
        model.addAttribute("canReassignFirm", canReassignFirm);


        // Multi-firm user information
        boolean isMultiFirmUser = user.getEntraUser() != null && user.getEntraUser().isMultiFirmUser();

        model.addAttribute("isMultiFirmUser", isMultiFirmUser);
        model.addAttribute("canViewAllFirmsOfMultiFirmUser", accessControlService.canViewAllFirmsOfMultiFirmUser());

        boolean isProviderAdmin = user.getAppRoles() != null && RolesUtils.isProvideAdmin(user.getAppRoles());
        model.addAttribute("silasUserType",
            isInternalUser ? "Internal" : isMultiFirmUser ? "3rd Party" : isProviderAdmin ? "Provider Admin" : "Provider");

        // Check if this profile belongs to the logged-in user
        boolean isOwnProfile = editorUserProfile.getId().equals(user.getId());

        if (isMultiFirmUser) {
            // Check if user can delete the currently viewed profile (not all profiles)
            // but not their own profile
            boolean canDeleteFirmProfile = !isOwnProfile
                    && accessControlService.canDeleteFirmProfile(user.getId().toString());
            model.addAttribute("canDeleteFirmProfile", canDeleteFirmProfile);

            // Get profile count for multi-firm users (using count query instead of fetching
            // all profiles)
            long profileCount = userService.getProfileCountByEntraUserId(UUID.fromString(user.getEntraUser().getId()));
            model.addAttribute("profileCount", profileCount);
        } else {
            // For non-multi-firm users, still add canDeleteFirmProfile if they have the
            // permission but not their own profile
            boolean canDeleteFirmProfile = !isOwnProfile
                    && accessControlService.canDeleteFirmProfile(user.getId().toString());
            model.addAttribute("canDeleteFirmProfile", canDeleteFirmProfile);

            // Non-multi-firm users have exactly 1 profile
            model.addAttribute("profileCount", 1);
        }

        // Add filter state to model for "Back to search results" link
        @SuppressWarnings("unchecked")
        Map<String, Object> filters = (Map<String, Object>) session.getAttribute("userListFilters");
        boolean hasFilters = hasActiveFilters(filters);
        model.addAttribute("hasFilters", hasFilters);
        boolean loggedUserCanEditUserDetails = accessControlService.authenticatedUserHasPermission(Permission.EDIT_USER_DETAILS);
        boolean showEditButton = editUserDetailFeatureEnabled && externalUser && loggedUserCanEditUserDetails;
        model.addAttribute("showEditButton", showEditButton);

        return "manage-user";
    }

    private String displayApiUserProfile(String id, Model model, UserProfileDetailView profile) {
        boolean isAccessGranted = userService.isAccessGranted(id);
        boolean externalUser = "EXTERNAL".equals(profile.userType().name());
        model.addAttribute("profile", profile);
        model.addAttribute("user", Map.of("id", profile.userProfileId()));
        model.addAttribute("externalUser", externalUser);
        model.addAttribute("showApiRoleAssignment", assignRolesDataApiEnabled && externalUser
                && accessControlService.hasCachedExternalRoleAssignmentPermission());
        model.addAttribute("isAccessGranted", isAccessGranted);
        model.addAttribute("canGrantUserAccess", !isAccessGranted && accessControlService.canGrantUserAccess(id));
        model.addAttribute("canDeleteUser", accessControlService.canDeleteUser(id));
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Manage user - " + profile.fullName());
        return "manage-user-api";
    }

    private static final String API_ROLE_ASSIGNMENT_CANDIDATE_APPS_SESSION_KEY = "apiRoleAssignmentCandidateApps";
    private static final String API_ROLE_ASSIGNMENT_ROLES_BY_APP_ID_SESSION_KEY = "apiRoleAssignmentRolesByAppId";
    private static final String API_ROLE_ASSIGNMENT_SELECTED_APP_IDS_SESSION_KEY = "apiRoleAssignmentSelectedAppIds";
    private static final String API_ROLE_ASSIGNMENT_ASSIGNED_ROLE_IDS_SESSION_KEY = "apiRoleAssignmentAssignedRoleIds";
    private static final String API_ROLE_ASSIGNMENT_APPS_SESSION_KEY = "apiRoleAssignmentApps";
    private static final String API_ROLE_ASSIGNMENT_ROLES_BY_APP_SESSION_KEY = "apiRoleAssignmentRolesByApp";
    private static final String API_ROLE_ASSIGNMENT_SELECTED_ROLES_SESSION_KEY = "apiRoleAssignmentSelectedRoles";
    private static final String API_ROLE_ASSIGNMENT_SELECTABLE_APP_INDEXES_SESSION_KEY = "apiRoleAssignmentSelectableAppIndexes";
    private static final String API_ROLE_ASSIGNMENT_PROFILE_ID_SESSION_KEY = "apiRoleAssignmentProfileId";

    @GetMapping("/users/manage/{id}/assign-roles")
    @PreAuthorize("@accessControlService.hasCachedExternalRoleAssignmentPermission()")
    public String editApiRoleAssignmentApps(@PathVariable String id,
                                            @RequestParam(value = "errorMessage", required = false) String errorMessage,
                                            Model model, HttpSession session) {
        requireApiRoleAssignment();
        UUID profileId = parseAssignmentId(id);
        var profile = userProfileQueryService.getProfile(profileId);
        if (!"EXTERNAL".equals(profile.userType().name())) {
            throw new AccessDeniedException("This role assignment journey is for external profiles");
        }
        // Starting (or restarting) the journey for this profile: discard any wizard state left over from
        // a different profile's in-flight journey so later steps can never mix up profiles/roles.
        if (!profileId.equals(session.getAttribute(API_ROLE_ASSIGNMENT_PROFILE_ID_SESSION_KEY))) {
            clearApiRoleAssignmentSession(session);
            session.setAttribute(API_ROLE_ASSIGNMENT_PROFILE_ID_SESSION_KEY, profileId);
        }
        model.addAttribute("profile", profile);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Edit access - " + profile.fullName());
        if (errorMessage != null) {
            model.addAttribute("errorMessage", errorMessage);
        }

        List<RoleAssignmentContract.Role> assignableRoles = userProfileQueryService.assignableRoles(profileId);
        model.addAttribute("assignableRoles", assignableRoles);
        if (assignableRoles.isEmpty()) {
            return "assign-user-roles-api-apps";
        }

        // appRoleId values are shared between the local catalogue and the data-api, so the local AppRole
        // records can be used to resolve which app each assignable role belongs to (the data-api response
        // only returns a flat list of roles with no app grouping information).
        List<AppRoleDto> appRoles = appRoleService.getByIds(
                assignableRoles.stream().map(role -> role.appRoleId().toString()).toList());

        // The data-api flags roles the user already holds via Role.assigned(); these are pre-checked and
        // locked (not resubmitted) rather than treated as new selections, since assign-app-roles is additive-only.
        Set<String> assignedRoleIds = assignableRoles.stream()
                .filter(RoleAssignmentContract.Role::assigned)
                .map(role -> role.appRoleId().toString())
                .collect(Collectors.toSet());
        session.setAttribute(API_ROLE_ASSIGNMENT_ASSIGNED_ROLE_IDS_SESSION_KEY, assignedRoleIds);

        Map<String, List<AppRoleDto>> rolesByAppId = appRoles.stream()
                .collect(Collectors.groupingBy(role -> role.getApp().getId(), LinkedHashMap::new, Collectors.toList()));

        List<AppDto> candidateApps = appRoles.stream()
                .collect(Collectors.toMap(AppRoleDto::getApp, Function.identity(), (a, b) -> a, LinkedHashMap::new))
                .keySet().stream()
                .sorted(Comparator.comparingInt(AppDto::getOrdinal))
                .toList();

        List<String> previouslySelectedAppIds = getListFromHttpSession(session,
                API_ROLE_ASSIGNMENT_SELECTED_APP_IDS_SESSION_KEY, String.class).orElse(null);
        Set<String> appIdsWithAssignedRole = rolesByAppId.entrySet().stream()
                .filter(entry -> entry.getValue().stream().anyMatch(role -> assignedRoleIds.contains(role.getId())))
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
        candidateApps.forEach(app -> app.setSelected(previouslySelectedAppIds != null
                ? previouslySelectedAppIds.contains(app.getId())
                : appIdsWithAssignedRole.contains(app.getId())));

        session.setAttribute(API_ROLE_ASSIGNMENT_CANDIDATE_APPS_SESSION_KEY, candidateApps);
        session.setAttribute(API_ROLE_ASSIGNMENT_ROLES_BY_APP_ID_SESSION_KEY, rolesByAppId);

        model.addAttribute("apps", candidateApps);
        model.addAttribute("groupedApps", appService.buildGroupedApps(candidateApps));
        return "assign-user-roles-api-apps";
    }

    @PostMapping("/users/manage/{id}/assign-roles")
    @PreAuthorize("@accessControlService.hasCachedExternalRoleAssignmentPermission()")
    public String saveApiRoleAssignmentApps(@PathVariable String id,
                                            @RequestParam(name = "apps", required = false) List<String> selectedAppIds,
                                            HttpSession session) {
        requireApiRoleAssignment();
        UUID profileId = parseAssignmentId(id);
        if (!isApiRoleAssignmentSessionFor(session, profileId)) {
            return "redirect:/admin/users/manage/" + profileId + "/assign-roles";
        }

        List<AppDto> candidateApps = getListFromHttpSession(session,
                API_ROLE_ASSIGNMENT_CANDIDATE_APPS_SESSION_KEY, AppDto.class).orElse(null);
        if (candidateApps == null) {
            return "redirect:/admin/users/manage/" + profileId + "/assign-roles";
        }
        Map<String, List<AppRoleDto>> rolesByAppId = getObjectFromHttpSession(session,
                API_ROLE_ASSIGNMENT_ROLES_BY_APP_ID_SESSION_KEY, Map.class).map(this::castRolesByAppId).orElse(Map.of());

        List<String> chosenAppIds = selectedAppIds != null ? selectedAppIds : List.of();
        List<AppDto> selectedApps = candidateApps.stream()
                .filter(app -> chosenAppIds.contains(app.getId()))
                .sorted(Comparator.comparingInt(AppDto::getOrdinal))
                .toList();
        session.setAttribute(API_ROLE_ASSIGNMENT_SELECTED_APP_IDS_SESSION_KEY,
                selectedApps.stream().map(AppDto::getId).toList());

        // Preserve/reindex any role selections already made for apps that remain selected.
        List<AppDto> previousApps = getListFromHttpSession(session, API_ROLE_ASSIGNMENT_APPS_SESSION_KEY, AppDto.class)
                .orElse(List.of());
        Map<Integer, List<String>> previousSelectedRoles = getApiSelectedRolesFromSession(session);

        Map<Integer, List<AppRoleDto>> rolesByAppIndex = new LinkedHashMap<>();
        Map<Integer, List<String>> reindexedSelectedRoles = new HashMap<>();
        for (int i = 0; i < selectedApps.size(); i++) {
            AppDto app = selectedApps.get(i);
            rolesByAppIndex.put(i, rolesByAppId.getOrDefault(app.getId(), List.of()));
            int previousIndex = previousApps.indexOf(app);
            if (previousIndex >= 0 && previousSelectedRoles.containsKey(previousIndex)) {
                reindexedSelectedRoles.put(i, previousSelectedRoles.get(previousIndex));
            }
        }

        session.setAttribute(API_ROLE_ASSIGNMENT_APPS_SESSION_KEY, selectedApps);
        session.setAttribute(API_ROLE_ASSIGNMENT_ROLES_BY_APP_SESSION_KEY, rolesByAppIndex);
        session.setAttribute(API_ROLE_ASSIGNMENT_SELECTED_ROLES_SESSION_KEY, reindexedSelectedRoles);
        session.removeAttribute(API_ROLE_ASSIGNMENT_SELECTABLE_APP_INDEXES_SESSION_KEY);

        if (selectedApps.isEmpty()) {
            return "redirect:/admin/users/manage/" + profileId + "/assign-roles/check-answer";
        }
        return "redirect:/admin/users/manage/" + profileId + "/assign-roles/roles?selectedAppIndex=0";
    }

    @GetMapping("/users/manage/{id}/assign-roles/roles")
    @PreAuthorize("@accessControlService.hasCachedExternalRoleAssignmentPermission()")
    public String editApiRoleAssignmentRoles(@PathVariable String id,
                                             @RequestParam(defaultValue = "0") int selectedAppIndex,
                                             Model model, HttpSession session) {
        requireApiRoleAssignment();
        UUID profileId = parseAssignmentId(id);
        if (!isApiRoleAssignmentSessionFor(session, profileId)) {
            return "redirect:/admin/users/manage/" + profileId + "/assign-roles";
        }
        var profile = userProfileQueryService.getProfile(profileId);
        if (!"EXTERNAL".equals(profile.userType().name())) {
            throw new AccessDeniedException("This role assignment journey is for external profiles");
        }

        List<AppDto> apps = getListFromHttpSession(session, API_ROLE_ASSIGNMENT_APPS_SESSION_KEY, AppDto.class)
                .orElse(null);
        Map<Integer, List<AppRoleDto>> rolesByAppIndex = getObjectFromHttpSession(session,
                API_ROLE_ASSIGNMENT_ROLES_BY_APP_SESSION_KEY, Map.class).map(this::castAppRolesByIndex).orElse(null);
        if (apps == null || rolesByAppIndex == null || apps.isEmpty()) {
            return "redirect:/admin/users/manage/" + profileId + "/assign-roles";
        }

        model.addAttribute("profile", profile);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Edit access - " + profile.fullName());

        @SuppressWarnings("unchecked")
        Set<String> assignedRoleIds = (Set<String>) getObjectFromHttpSession(session,
                API_ROLE_ASSIGNMENT_ASSIGNED_ROLE_IDS_SESSION_KEY, Set.class).orElseGet(Set::of);

        Map<Integer, List<String>> selectedRolesByApp = getApiSelectedRolesFromSession(session);

        int currentIndex = Math.max(selectedAppIndex, 0);
        // Always show the roles page for every selected app - including those where every role is
        // already granted - so the admin can review and deselect individual roles, not just add new
        // ones. Only an app with no roles at all has nothing to show, so skip straight past it.
        while (currentIndex < apps.size() && rolesByAppIndex.get(currentIndex).isEmpty()) {
            currentIndex++;
        }
        session.setAttribute(API_ROLE_ASSIGNMENT_SELECTED_ROLES_SESSION_KEY, selectedRolesByApp);

        if (currentIndex >= apps.size()) {
            return "redirect:/admin/users/manage/" + profileId + "/assign-roles/check-answer";
        }

        Set<Integer> selectableAppIndexes = getSetFromHttpSession(session,
                API_ROLE_ASSIGNMENT_SELECTABLE_APP_INDEXES_SESSION_KEY, Integer.class).orElseGet(TreeSet::new);
        selectableAppIndexes.add(currentIndex);
        session.setAttribute(API_ROLE_ASSIGNMENT_SELECTABLE_APP_INDEXES_SESSION_KEY, selectableAppIndexes);

        List<AppRoleDto> currentAppRoles = rolesByAppIndex.get(currentIndex);
        // On first visit (no explicit selection made yet for this app), default every already-granted
        // role to checked so re-submitting without changes keeps existing access - but, unlike the
        // legacy journey, the checkbox stays enabled so the admin can uncheck it to remove that role.
        List<String> currentSelectedIds = selectedRolesByApp.containsKey(currentIndex)
                ? selectedRolesByApp.get(currentIndex)
                : currentAppRoles.stream().map(AppRoleDto::getId).filter(assignedRoleIds::contains).toList();
        List<AppRoleViewModel> roleViewModels = currentAppRoles.stream()
                .map(role -> AppRoleViewModel.builder()
                        .id(role.getId())
                        .name(role.getName())
                        .description(role.getDescription())
                        .ordinal(role.getOrdinal())
                        .appOrdinal(role.getApp().getOrdinal())
                        .selected(currentSelectedIds.contains(role.getId()))
                        .changeNotAllowed(false)
                        .build())
                .sorted()
                .toList();

        model.addAttribute("roles", roleViewModels);
        model.addAttribute("currentApp", apps.get(currentIndex));
        model.addAttribute("selectedAppIndex", currentIndex);
        model.addAttribute("backUrl", getApiRoleAssignmentBackUrl(profileId, session, currentIndex));
        return "assign-user-roles-api";
    }

    @PostMapping("/users/manage/{id}/assign-roles/roles")
    @PreAuthorize("@accessControlService.hasCachedExternalRoleAssignmentPermission()")
    public String saveApiRoleAssignmentRoles(@PathVariable String id,
                                             @RequestParam(name = "appRoleIds", required = false) List<String> selectedRoles,
                                             @RequestParam int selectedAppIndex,
                                             HttpSession session,
                                             RedirectAttributes redirectAttributes) {
        requireApiRoleAssignment();
        UUID profileId = parseAssignmentId(id);
        if (!isApiRoleAssignmentSessionFor(session, profileId)) {
            return "redirect:/admin/users/manage/" + profileId + "/assign-roles";
        }

        List<AppDto> apps = getListFromHttpSession(session, API_ROLE_ASSIGNMENT_APPS_SESSION_KEY, AppDto.class)
                .orElse(null);
        if (apps == null || selectedAppIndex < 0 || selectedAppIndex >= apps.size()) {
            return "redirect:/admin/users/manage/" + profileId + "/assign-roles";
        }

        if (selectedRoles == null || selectedRoles.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Select at least one role.");
            return "redirect:/admin/users/manage/" + profileId + "/assign-roles/roles?selectedAppIndex=" + selectedAppIndex;
        }

        Map<Integer, List<String>> selectedRolesByApp = getApiSelectedRolesFromSession(session);
        selectedRolesByApp.put(selectedAppIndex, selectedRoles.stream().distinct().toList());
        session.setAttribute(API_ROLE_ASSIGNMENT_SELECTED_ROLES_SESSION_KEY, selectedRolesByApp);

        if (selectedAppIndex >= apps.size() - 1) {
            return "redirect:/admin/users/manage/" + profileId + "/assign-roles/check-answer";
        }
        return "redirect:/admin/users/manage/" + profileId + "/assign-roles/roles?selectedAppIndex=" + (selectedAppIndex + 1);
    }

    @GetMapping("/users/manage/{id}/assign-roles/check-answer")
    @PreAuthorize("@accessControlService.hasCachedExternalRoleAssignmentPermission()")
    public String apiRoleAssignmentCheckAnswer(@PathVariable String id, Model model, HttpSession session) {
        requireApiRoleAssignment();
        UUID profileId = parseAssignmentId(id);
        if (!isApiRoleAssignmentSessionFor(session, profileId)) {
            return "redirect:/admin/users/manage/" + profileId + "/assign-roles";
        }
        var profile = userProfileQueryService.getProfile(profileId);

        List<AppDto> apps = getListFromHttpSession(session, API_ROLE_ASSIGNMENT_APPS_SESSION_KEY, AppDto.class)
                .orElse(null);
        Map<Integer, List<AppRoleDto>> rolesByAppIndex = getObjectFromHttpSession(session,
                API_ROLE_ASSIGNMENT_ROLES_BY_APP_SESSION_KEY, Map.class).map(this::castAppRolesByIndex).orElse(null);
        Map<Integer, List<String>> selectedRolesByApp = getObjectFromHttpSession(session,
                API_ROLE_ASSIGNMENT_SELECTED_ROLES_SESSION_KEY, Map.class).map(this::castSelectedRolesByIndex).orElse(null);
        if (apps == null || rolesByAppIndex == null || selectedRolesByApp == null) {
            return "redirect:/admin/users/manage/" + profileId + "/assign-roles";
        }

        @SuppressWarnings("unchecked")
        Set<String> assignedRoleIds = (Set<String>) getObjectFromHttpSession(session,
                API_ROLE_ASSIGNMENT_ASSIGNED_ROLE_IDS_SESSION_KEY, Set.class).orElseGet(Set::of);

        // Show only the roles the admin has explicitly selected for each app on the roles step
        // (selectedRolesByApp is the authoritative, complete decision per app, including deselections
        // of previously-held roles), tagging any that were already granted for an "(already granted)" hint.
        Map<String, List<UserRole>> selectedAppRolesGrouped = new LinkedHashMap<>();
        for (Map.Entry<Integer, List<AppRoleDto>> entry : rolesByAppIndex.entrySet()) {
            int appIndex = entry.getKey();
            List<String> selectedIds = selectedRolesByApp.getOrDefault(appIndex, List.of());
            String changeUrl = "/admin/users/manage/" + profileId + "/assign-roles/roles?selectedAppIndex=" + appIndex;
            for (AppRoleDto role : entry.getValue()) {
                boolean alreadyAssigned = assignedRoleIds.contains(role.getId());
                if (selectedIds.contains(role.getId())) {
                    UserRole userRole = UserRole.builder()
                            .appName(role.getApp().getName())
                            .roleName(role.getName())
                            .alreadyAssigned(alreadyAssigned)
                            .url(changeUrl)
                            .totalAppRoles(entry.getValue().size())
                            .build();
                    selectedAppRolesGrouped
                            .computeIfAbsent(role.getApp().getName(), key -> new ArrayList<>())
                            .add(userRole);
                }
            }
        }

        model.addAttribute("profile", profile);
        model.addAttribute("selectedApps", apps.stream().map(AppDto::getName).toList());
        model.addAttribute("appsChangeUrl", "/admin/users/manage/" + profileId + "/assign-roles");
        model.addAttribute("selectedAppRolesGrouped", selectedAppRolesGrouped);
        model.addAttribute("backUrl", getApiRoleAssignmentBackUrl(profileId, session, apps.size()));
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Check your answers - " + profile.fullName());
        return "assign-user-roles-api-check-answer";
    }

    @PostMapping("/users/manage/{id}/assign-roles/check-answer")
    @PreAuthorize("@accessControlService.hasCachedExternalRoleAssignmentPermission()")
    public String apiRoleAssignmentCheckAnswerSubmit(@PathVariable String id, HttpSession session,
                                                     RedirectAttributes redirectAttributes) {
        requireApiRoleAssignment();
        UUID profileId = parseAssignmentId(id);
        if (!isApiRoleAssignmentSessionFor(session, profileId)) {
            return "redirect:/admin/users/manage/" + profileId + "/assign-roles";
        }

        List<AppDto> selectedApps = getListFromHttpSession(session, API_ROLE_ASSIGNMENT_APPS_SESSION_KEY, AppDto.class)
                .orElse(null);
        Map<Integer, List<String>> selectedRolesByApp = getObjectFromHttpSession(session,
                API_ROLE_ASSIGNMENT_SELECTED_ROLES_SESSION_KEY, Map.class).map(this::castSelectedRolesByIndex).orElse(null);
        if (selectedApps == null || selectedRolesByApp == null) {
            return "redirect:/admin/users/manage/" + profileId + "/assign-roles";
        }

        @SuppressWarnings("unchecked")
        Set<String> assignedRoleIds = (Set<String>) getObjectFromHttpSession(session,
                API_ROLE_ASSIGNMENT_ASSIGNED_ROLE_IDS_SESSION_KEY, Set.class).orElseGet(Set::of);

        // update-app-roles replaces the complete role set per app. The roles step shows every selected
        // app (pre-checking already-held roles, but leaving them editable), so selectedRolesByApp is
        // already the admin's complete, explicit decision for each app - including any unchecked
        // (removed) previously-held roles - and must be sent as-is rather than re-added to.
        Map<UUID, Set<UUID>> appsAndRoles = new LinkedHashMap<>();
        for (int i = 0; i < selectedApps.size(); i++) {
            Set<String> desiredRoleIds = new HashSet<>(selectedRolesByApp.getOrDefault(i, List.of()));
            appsAndRoles.put(parseAssignmentId(selectedApps.get(i).getId()),
                    desiredRoleIds.stream().map(this::parseAssignmentId).collect(Collectors.toSet()));
        }

        // Any candidate app that currently holds roles but is no longer selected has been deliberately
        // deselected on the apps step - send an empty role set so update-app-roles removes its access
        // rather than silently leaving it untouched.
        List<AppDto> candidateApps = getListFromHttpSession(session,
                API_ROLE_ASSIGNMENT_CANDIDATE_APPS_SESSION_KEY, AppDto.class).orElse(List.of());
        Map<String, List<AppRoleDto>> rolesByAppId = getObjectFromHttpSession(session,
                API_ROLE_ASSIGNMENT_ROLES_BY_APP_ID_SESSION_KEY, Map.class).map(this::castRolesByAppId).orElse(Map.of());
        Set<String> selectedAppIds = selectedApps.stream().map(AppDto::getId).collect(Collectors.toSet());
        for (AppDto app : candidateApps) {
            if (selectedAppIds.contains(app.getId())) {
                continue;
            }
            boolean hadAssignedRole = rolesByAppId.getOrDefault(app.getId(), List.of()).stream()
                    .map(AppRoleDto::getId)
                    .anyMatch(assignedRoleIds::contains);
            if (hadAssignedRole) {
                appsAndRoles.put(parseAssignmentId(app.getId()), Set.of());
            }
        }

        if (appsAndRoles.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Select at least one role.");
            return "redirect:/admin/users/manage/" + profileId + "/assign-roles";
        }

        // Only the command API can authorize these IDs against the current actor and target.
        userProfileQueryService.updateRoles(profileId, appsAndRoles);

        clearApiRoleAssignmentSession(session);

        redirectAttributes.addFlashAttribute("roleAssignmentSuccess", "Roles updated successfully.");
        return "redirect:/admin/users/manage/" + profileId;
    }

    @SuppressWarnings("unchecked")
    private Map<String, List<AppRoleDto>> castRolesByAppId(Map<?, ?> raw) {
        return (Map<String, List<AppRoleDto>>) raw;
    }

    @SuppressWarnings("unchecked")
    private Map<Integer, List<AppRoleDto>> castAppRolesByIndex(Map<?, ?> raw) {
        return (Map<Integer, List<AppRoleDto>>) raw;
    }

    @SuppressWarnings("unchecked")
    private Map<Integer, List<String>> castSelectedRolesByIndex(Map<?, ?> raw) {
        return (Map<Integer, List<String>>) raw;
    }

    private Map<Integer, List<String>> getApiSelectedRolesFromSession(HttpSession session) {
        return getObjectFromHttpSession(session, API_ROLE_ASSIGNMENT_SELECTED_ROLES_SESSION_KEY, Map.class)
                .map(this::castSelectedRolesByIndex)
                .map(HashMap::new)
                .orElseGet(HashMap::new);
    }

    // Guards every step after the initial "apps" page: the wizard's selections live in the HttpSession
    // rather than being tied to {id} in the URL, so without this check a stale/foreign session (e.g. a
    // second tab, browser back/forward, or a hand-edited URL) could apply one profile's role selections
    // to a different profile.
    private boolean isApiRoleAssignmentSessionFor(HttpSession session, UUID profileId) {
        return profileId.equals(session.getAttribute(API_ROLE_ASSIGNMENT_PROFILE_ID_SESSION_KEY));
    }

    private void clearApiRoleAssignmentSession(HttpSession session) {
        session.removeAttribute(API_ROLE_ASSIGNMENT_PROFILE_ID_SESSION_KEY);
        session.removeAttribute(API_ROLE_ASSIGNMENT_CANDIDATE_APPS_SESSION_KEY);
        session.removeAttribute(API_ROLE_ASSIGNMENT_ROLES_BY_APP_ID_SESSION_KEY);
        session.removeAttribute(API_ROLE_ASSIGNMENT_SELECTED_APP_IDS_SESSION_KEY);
        session.removeAttribute(API_ROLE_ASSIGNMENT_ASSIGNED_ROLE_IDS_SESSION_KEY);
        session.removeAttribute(API_ROLE_ASSIGNMENT_APPS_SESSION_KEY);
        session.removeAttribute(API_ROLE_ASSIGNMENT_ROLES_BY_APP_SESSION_KEY);
        session.removeAttribute(API_ROLE_ASSIGNMENT_SELECTED_ROLES_SESSION_KEY);
        session.removeAttribute(API_ROLE_ASSIGNMENT_SELECTABLE_APP_INDEXES_SESSION_KEY);
    }

    private String getApiRoleAssignmentBackUrl(UUID profileId, HttpSession session, int currentIndex) {
        Set<Integer> selectableAppIndexes = getSetFromHttpSession(session,
                API_ROLE_ASSIGNMENT_SELECTABLE_APP_INDEXES_SESSION_KEY, Integer.class).orElseGet(TreeSet::new);
        Optional<Integer> previousIndex = selectableAppIndexes.stream()
                .filter(index -> index < currentIndex)
                .max(Integer::compareTo);
        return previousIndex
                .map(index -> "/admin/users/manage/" + profileId + "/assign-roles/roles?selectedAppIndex=" + index)
                .orElse("/admin/users/manage/" + profileId + "/assign-roles");
    }

    private void requireApiRoleAssignment() {
        if (!manageUsersDataApiEnabled || !assignRolesDataApiEnabled) {
            throw new UserDataApiClientException("API role assignment is not enabled", 404);
        }
    }

    private UUID parseAssignmentId(String id) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            throw new UserDataApiClientException("Invalid profile or role ID", 400);
        }
    }

    private ModelAndView handleUserProfileQueryFailure(UserDataApiClientException exception, HttpServletRequest request) {
        int status = exception.getStatusCode();
        log.warn("User profile API operation failed: status={}", status);
        boolean assignmentSubmission = "POST".equals(request.getMethod()) && request.getRequestURI().endsWith("/assign-roles");
        boolean detailsSubmission = "POST".equals(request.getMethod()) && request.getRequestURI().endsWith("/details-check-answer");
        return switch (status) {
            case 401, 403 -> new ModelAndView(new RedirectView("/not-authorised", true));
            case 404 -> new ModelAndView("errors/error-404", HttpStatus.NOT_FOUND);
            case 400 -> new ModelAndView("errors/error-generic", Map.of(
                    "errorTitle", "Invalid request", "errorMessage", "Check the details and try again."), HttpStatus.BAD_REQUEST);
            default -> new ModelAndView("errors/error-generic", Map.of(
                    "errorTitle", "Sorry, there is a problem with the service",
                    "errorMessage", assignmentSubmission
                            ? "We could not confirm the role assignment. Check the user’s assigned roles before trying again."
                            : detailsSubmission
                            ? "We could not confirm the update. Check the user's details before trying again."
                            : "Unable to complete your request. Please try again later."), HttpStatus.SERVICE_UNAVAILABLE);
        };
    }

    /**
     * Handle resending activation email
     */
    @GetMapping("/users/manage/{id}/resend-verification")
    @PreAuthorize("@accessControlService.authenticatedUserHasAnyGivenPermissions("
            + "T(uk.gov.justice.laa.portal.landingpage.entity.Permission).RESEND_VERIFICATION_EMAIL)")
    public String resendActivationEmail(@PathVariable("id") UUID userId, RedirectAttributes redirectAttributes) {

        handleResendVerification(String.valueOf(userId), redirectAttributes);

        return "redirect:/admin/users/manage/" + userId;

    }

    @PostMapping("/users/manage/{id}/delete")
    @PreAuthorize("@accessControlService.canDeleteUser(#id)")
    public String deleteExternalUser(
            @PathVariable String id,
            @RequestParam(value = "reasonId", required = false) String reasonId,
            Authentication authentication,
            HttpSession session,
            Model model, RedirectAttributes redirectAttributes) {
        Optional<UserProfileDto> optionalUser = userService.getUserProfileById(id);
        if (optionalUser.isEmpty()) {
            throw new RuntimeException("User not found.");
        }

        UUID deleteReasonId;

        if (reasonId == null || reasonId.isBlank()) {
            model.addAttribute("user", optionalUser.get());
            model.addAttribute("fieldErrorMessage", "Please select a reason.");
            model.addAttribute(ModelAttributes.PAGE_TITLE, "Remove access - " + optionalUser.get().getFullName());
            populateDeleteReasonsModel(model, authentication);
            return "delete-user-reason";
        }
        try {
            deleteReasonId = UUID.fromString(reasonId);
        } catch (IllegalArgumentException e) {
            model.addAttribute("user", optionalUser.get());
            model.addAttribute("fieldErrorMessage", "Please select a valid reason.");
            model.addAttribute(ModelAttributes.PAGE_TITLE, "Remove access - " + optionalUser.get().getFullName());
            populateDeleteReasonsModel(model, authentication);
            return "delete-user-reason";
        }

        UserProfile currentProfile = loginService.getCurrentProfile(authentication);
        boolean isInternalUser = currentProfile != null && currentProfile.getUserType() == UserType.INTERNAL;
        final UUID resolvedReasonId = deleteReasonId;
        Optional<DeleteUserReason> matchedReason = userService.getDeleteUserReasons(isInternalUser).stream()
                .filter(r -> r.getId().equals(resolvedReasonId))
                .findFirst();
        if (matchedReason.isEmpty()) {
            model.addAttribute("user", optionalUser.get());
            model.addAttribute("fieldErrorMessage", "Please select a valid reason.");
            model.addAttribute(ModelAttributes.PAGE_TITLE, "Remove access - " + optionalUser.get().getFullName());
            populateDeleteReasonsModel(model, authentication);
            return "delete-user-reason";
        }
        session.setAttribute("deleteReasonId", deleteReasonId);

        redirectAttributes.addAttribute("id", id);
        return "redirect:/admin/users/manage/{id}/delete/check-answer";
    }

    @GetMapping("/users/manage/{id}/delete/check-answer")
    @PreAuthorize("@accessControlService.canDeleteUser(#id)")
    public String deleteUserCheckAnswer(@PathVariable String id, Authentication authentication,
                                        HttpSession session, Model model, RedirectAttributes redirectAttributes) {

        Optional<UserProfileDto> optionalUser = userService.getUserProfileById(id);
        if (optionalUser.isEmpty()) {
            throw new RuntimeException("User not found.");
        }
        UUID deleteReasonId = getObjectFromHttpSession(session, "deleteReasonId", UUID.class).orElse(null);

        redirectAttributes.addAttribute("id", id);
        if (deleteReasonId == null) {
            return "redirect:/admin/users/manage/{id}/delete/reason";
        }

        UserProfile currentProfile = loginService.getCurrentProfile(authentication);
        boolean isInternalUser = currentProfile != null && currentProfile.getUserType() == UserType.INTERNAL;
        DeleteUserReason deleteReason = userService.getDeleteUserReasons(isInternalUser)
                .stream()
                .filter(r -> r.getId().equals(deleteReasonId))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Delete reason not found."));
        model.addAttribute("user", optionalUser.get());
        model.addAttribute("deleteReason", deleteReason);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Check answers - Remove access - " + optionalUser.get().getFullName());

        return "delete-user-check-answer";
    }

    @PostMapping("/users/manage/{id}/delete/confirm")
    @PreAuthorize("@accessControlService.canDeleteUser(#id)")
    public String confirmDeleteExternalUser(@PathVariable String id, Authentication authentication,
                                            HttpSession session, Model model, RedirectAttributes redirectAttributes,
                                            HttpServletResponse response) {

        Optional<UserProfileDto> optionalUser = userService.getUserProfileById(id);

        if (optionalUser.isEmpty()) {
            throw new RuntimeException("User not found.");
        }
        UUID deleteReasonId = getObjectFromHttpSession(session, "deleteReasonId", UUID.class).orElse(null);
        redirectAttributes.addAttribute("id", id);
        if (deleteReasonId == null) {
            return "redirect:/admin/users/manage/{id}/delete/reason";
        }
        UserProfile currentProfile = loginService.getCurrentProfile(authentication);
        boolean isInternalUser = currentProfile != null && currentProfile.getUserType() == UserType.INTERNAL;
        DeleteUserReason matchedReason = userService.getDeleteUserReasons(isInternalUser)
                .stream()
                .filter(r -> r.getId().equals(deleteReasonId))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Delete reason not found."));

        if (userDeletionApiService.isEnabled()) {
            try {
                userDeletionApiService.deleteUser(authentication,
                        optionalUser.get().getEntraUser().getEntraOid(), matchedReason.getCode());
            } catch (UserDataApiClientException exception) {
                model.addAttribute("user", optionalUser.get());
                model.addAttribute("deleteReason", matchedReason);
                model.addAttribute(ModelAttributes.PAGE_TITLE,
                        "Check answers - Remove access - " + optionalUser.get().getFullName());
                return UserDeletionApiErrorHandler.handle(exception, "delete-user-check-answer", model, response);
            }
        } else {
            EntraUser current = loginService.getCurrentEntraUser(authentication);
            UUID currentEntraOidUuid = UUID.fromString(current.getEntraOid());

            String deleteReasonLabel = matchedReason.getLabel();

            try {
                DeletedUser deletedUser = userService.deleteExternalUser(id, deleteReasonId, current.getEntraOid());
                if (deletedUser.isEncounteredTsErrors()) {
                    DeleteUserAttemptAuditEvent deleteUserAttemptAuditEvent = new DeleteUserAttemptAuditEvent(
                            optionalUser.get().getEntraUser().getId(), deleteReasonLabel, currentEntraOidUuid,
                            "The user account has been deleted but there were some issues during the deletion process. Please contact support.");
                    eventService.logEvent(deleteUserAttemptAuditEvent);
                    model.addAttribute("errorMessage", "An unexpected error occurred while deleting user. Please contact support.");

                    return "errors/error-generic";
                }

                DeleteUserSuccessAuditEvent deleteUserAuditEvent = new DeleteUserSuccessAuditEvent(deletedUser.getDeleteReasonLabel(),
                        currentEntraOidUuid, deletedUser);

                eventService.logEvent(deleteUserAuditEvent);

            } catch (RuntimeException ex) {
                log.error("Failed to delete external user {}: {}", id, ex.getMessage(), ex);
                DeleteUserAttemptAuditEvent deleteUserAttemptAuditEvent =
                        new DeleteUserAttemptAuditEvent(optionalUser.get().getEntraUser().getId(), deleteReasonLabel,
                                currentEntraOidUuid,
                                ex.getMessage());

                eventService.logEvent(deleteUserAttemptAuditEvent);
                model.addAttribute("user", optionalUser.get());
                model.addAttribute("deleteReason", matchedReason);
                model.addAttribute(ModelAttributes.PAGE_TITLE, "Check answers - Remove access - " + optionalUser.get().getFullName());

                return "delete-user-check-answer";
            }
        }

        session.removeAttribute("deleteReasonId");
        model.addAttribute("deletedUserFullName", optionalUser.get().getFullName());
        model.addAttribute(ModelAttributes.PAGE_TITLE, "User deleted");
        return "delete-user-success";
    }

    @GetMapping("/users/manage/{id}/delete/reason")
    @PreAuthorize("@accessControlService.canDeleteUser(#id)")
    public String deleteExternalUserConfirm(@PathVariable String id, Model model, Authentication authentication) {
        Optional<UserProfileDto> optionalUser = userService.getUserProfileById(id);
        if (optionalUser.isEmpty()) {
            throw new RuntimeException("User not found.");
        }
        model.addAttribute("user", optionalUser.get());
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Remove access - " + optionalUser.get().getFullName());
        populateDeleteReasonsModel(model, authentication);
        return "delete-user-reason";
    }

    @GetMapping("/users/manage/{id}/delete")
    @PreAuthorize("@accessControlService.canDeleteUser(#id)")
    public String showDeleteUserStartPage(@PathVariable String id, Model model) {
        UserProfileDto user = userService.getUserProfileById(id)
                .orElseThrow(() -> new RuntimeException("User not found."));
        EntraUserDto entraUser = user.getEntraUser();
        model.addAttribute("user", user);
        model.addAttribute("canDeactivateUser",
                disableUserFeatureEnabled && entraUser.isEnabled() && accessControlService.canDisableUser(entraUser.getId()));
        model.addAttribute("canReinviteUser", accessControlService.canReinviteExternalUser(entraUser.getEntraOid()));
        // nosemgrep: java.spring.security.injection.tainted-sql-string.tainted-sql-string — not SQL; setting a view model page title attribute
        model.addAttribute(ModelAttributes.PAGE_TITLE, String.format("Delete %s", user.getFullName()));
        model.addAttribute("deleteReturnUrl", "/admin/users/manage/" + user.getId());
        model.addAttribute("deleteContinueUrl", "/admin/users/manage/" + user.getId() + "/delete/reason");
        model.addAttribute("deactivateUserId", entraUser.getId());
        model.addAttribute("deactivateProfileId", user.getId());
        model.addAttribute("deleteReferer", "manage");
        model.addAttribute("reinviteEntraOid", entraUser.getEntraOid());
        return "user-audit/delete-user-start-page";
    }

    private void populateDeleteReasonsModel(Model model, Authentication authentication) {
        UserProfile currentProfile = loginService.getCurrentProfile(authentication);
        boolean isInternalUser = currentProfile != null && currentProfile.getUserType() == UserType.INTERNAL;
        List<DeleteUserReasonViewModel> deleteReasons = userService.getDeleteUserReasons(isInternalUser)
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
                })
                .toList();
        model.addAttribute("deleteReasons", deleteReasons);
    }

    @GetMapping("/users/manage/{id}/deactivate")
    @PreAuthorize("@accessControlService.canDisableUser(#id)")
    public String disableUserReasonsGet(@PathVariable String id,
                                     DisableUserReasonForm disableUserReasonForm,
                                     Model model,
                                     HttpSession session,
                                     Authentication authentication,
                                     String referer,
                                     String profileId) {
        if (!disableUserFeatureEnabled) {
            throw new ResponseStatusException(HttpStatusCode.valueOf(404));
        }
        UserProfile currentUserProfile = loginService.getCurrentProfile(authentication);
        EntraUserDto user = userService.getEntraUserById(id).orElseThrow();
        UserTypeReasonDisable userTypeReasonDisable = RolesUtils.isProvideAdmin(currentUserProfile.getAppRoles())
                ? UserTypeReasonDisable.IS_USER_DISABLE
                : UserTypeReasonDisable.DEFAULT;
        List<DisableUserReasonViewModel> reasons = new ArrayList<>(userAccountStatusService.getDisableUserReasons(userTypeReasonDisable).stream()
                .map(reason -> mapper.map(reason, DisableUserReasonViewModel.class))
                .toList());
        model.addAttribute("user", user);
        model.addAttribute("reasons", reasons);
        model.addAttribute("disableUserReasonsForm", disableUserReasonForm);
        model.addAttribute("referer", referer);
        String cancelPath = getCancelPathFromReferer(referer, id, profileId);
        model.addAttribute("cancelPath", cancelPath);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Disable User - " + user.getFullName());
        session.setAttribute("disableUserReasonModel", model);
        return "disable-user-reason";
    }

    private String getCancelPathFromReferer(String referer, String entraUserId, String userProfileId) {
        if ("manage".equals(referer) && userProfileId != null) {
            return String.format("/admin/users/manage/%s", userProfileId);
        } else if ("audit".equals(referer)) {
            return String.format("/admin/users/audit/%s", entraUserId);
        } else {
            return "/home";
        }
    }

    @PostMapping("/users/manage/{id}/deactivate")
    @PreAuthorize("@accessControlService.canDisableUser(#id)")
    public String disableUserReasonsPost(@PathVariable String id,
                                     @Valid DisableUserReasonForm disableUserReasonForm,
                                     BindingResult result,
                                     Authentication authentication,
                                     Model model,
                                     HttpSession session,
                                     String referer) {
        if (!disableUserFeatureEnabled) {
            throw new ResponseStatusException(HttpStatusCode.valueOf(404));
        }
        if (result.hasErrors()) {
            String errorMessage = buildErrorString(result);
            Model modelFromSession = getObjectFromHttpSession(session, "disableUserReasonModel", Model.class).orElseThrow();
            EntraUserDto user = (EntraUserDto) modelFromSession.getAttribute("user");
            model.addAttribute("reasons", modelFromSession.getAttribute("reasons"));
            model.addAttribute("user", user);
            model.addAttribute("disableUserReasonsForm", disableUserReasonForm);
            model.addAttribute("errorMessage", errorMessage);
            return "disable-user-reason";
        }
        EntraUserDto user = userService.getEntraUserById(id).orElseThrow();
        UUID disabledUserId = UUID.fromString(user.getId());
        UUID disabledByUserId = loginService.getCurrentEntraUser(authentication).getId();
        UUID disabledReasonId = UUID.fromString(disableUserReasonForm.getReasonId());
        userAccountStatusService.disableUser(disabledUserId, disabledReasonId, disabledByUserId);

        model.addAttribute("user", user);
        model.addAttribute("disableUserReasonsForm", disableUserReasonForm);
        model.addAttribute("referer", referer);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Disable User Success - " + user.getFullName());
        return "disable-user-completed";
    }

    @GetMapping("/users/manage/{id}/activate")
    @PreAuthorize("@accessControlService.canEnableUser(#id)")
    public String enableUserGet(@PathVariable String id,
                                 Model model,
                                HttpSession session,
                                 String referer,
                                 String profileId,
                                 Authentication authentication) {
        session.removeAttribute("delegateReactivateUserCommentForm");
        EntraUserDto user = userService.getEntraUserById(id).orElseThrow();
        EntraUser currentEntraUser = loginService.getCurrentEntraUser(authentication);
        boolean isInternalActor = userService.isInternal(currentEntraUser.getId());
        model.addAttribute("user", user);
        model.addAttribute("profileId", profileId);
        model.addAttribute("referer", referer);
        model.addAttribute("cancelPath", getCancelPathFromReferer(referer, id, profileId));
        model.addAttribute("isInternalActor", isInternalActor);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Reactivate User - " + user.getFullName());
        return "enable-user-initiation";
    }

    @GetMapping("/users/manage/{id}/activate-init")
    @PreAuthorize("@accessControlService.canEnableUser(#id)")
    public String reactivateUserInitGet(@PathVariable String id,
                                        Model model,
                                        HttpSession session,
                                        String referer,
                                        String profileId,
                                        Authentication authentication) {
        session.removeAttribute("delegateReactivateUserCommentForm");
        EntraUserDto user = userService.getEntraUserById(id).orElseThrow();
        EntraUser currentEntraUser = loginService.getCurrentEntraUser(authentication);
        boolean isInternalActor = userService.isInternal(currentEntraUser.getId());
        model.addAttribute("user", user);
        model.addAttribute("profileId", profileId);
        model.addAttribute("referer", referer);
        model.addAttribute("cancelPath", getCancelPathFromReferer(referer, id, profileId));
        model.addAttribute("isInternalActor", isInternalActor);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Reactivate User - " + user.getFullName());
        return "enable-user-initiation";
    }

    @PostMapping("/users/manage/{id}/activate-init")
    @PreAuthorize("@accessControlService.canEnableUser(#id)")
    public String reactivateUserInitPost(@PathVariable String id,
                                         Authentication authentication,
                                         Model model,
                                         HttpSession session,
                                         String referer,
                                         String profileId) {

        EntraUserDto user = userService.getEntraUserById(id).orElseThrow();

        DelegateReactivateUserCommentForm delegateReactivateUserCommentForm =
                getObjectFromHttpSession(session, "delegateReactivateUserCommentForm", DelegateReactivateUserCommentForm.class)
                        .orElse(new DelegateReactivateUserCommentForm());
        String cancelPath = getCancelPathFromReferer(referer, id, profileId);
        model.addAttribute("user", user);
        model.addAttribute("profileId", profileId);
        model.addAttribute("referer", referer);
        model.addAttribute("cancelPath", cancelPath);
        model.addAttribute("delegateReactivateUserCommentForm", delegateReactivateUserCommentForm);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Reactivate User Success - " + user.getFullName());
        return "enable-user-reason";
    }

    @GetMapping("/users/manage/{id}/activate-comments")
    @PreAuthorize("@accessControlService.canEnableUser(#id)")
    public String reactivateUserCommentsGet(@PathVariable String id,
                                            Model model,
                                            HttpSession session,
                                            String referer,
                                            String profileId) {

        EntraUserDto user = userService.getEntraUserById(id).orElseThrow();

        DelegateReactivateUserCommentForm delegateReactivateUserCommentForm =
                getObjectFromHttpSession(session, "delegateReactivateUserCommentForm", DelegateReactivateUserCommentForm.class)
                        .orElse(new DelegateReactivateUserCommentForm());
        String cancelPath = getCancelPathFromReferer(referer, id, profileId);
        model.addAttribute("user", user);
        model.addAttribute("profileId", profileId);
        model.addAttribute("referer", referer);
        model.addAttribute("cancelPath", cancelPath);
        model.addAttribute("delegateReactivateUserCommentForm", delegateReactivateUserCommentForm);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Reactivate User Success - " + user.getFullName());
        return "enable-user-reason";
    }

    @PostMapping("/users/manage/{id}/activate-comments")
    @PreAuthorize("@accessControlService.canEnableUser(#id)")
    public String reactivateUserCommentsPost(@PathVariable String id,
                                             @Valid @ModelAttribute DelegateReactivateUserCommentForm delegateReactivateUserCommentForm,
                                             BindingResult bindingResult,
                                             Model model,
                                             HttpSession session,
                                             String referer,
                                             String profileId) {
        EntraUserDto user = userService.getEntraUserById(id).orElseThrow();
        if (bindingResult.hasErrors()) {
            log.debug("Validation errors occurred while enabling user: {}", bindingResult.getAllErrors());
            model.addAttribute("delegateReactivateUserCommentForm", delegateReactivateUserCommentForm);
            model.addAttribute("referer", referer);
            model.addAttribute("user", user);
            model.addAttribute("profileId", profileId);
            bindingResult.rejectValue("comment", "error.comment", "Comment must be between 10 and 500 characters");
            model.addAttribute("errorMessage", "Please provide reason for reactivating the user");
            model.addAttribute(ModelAttributes.PAGE_TITLE, "Reactivate User Success - " + user.getFullName());
            return "enable-user-reason";
        }

        session.setAttribute("delegateReactivateUserCommentForm", delegateReactivateUserCommentForm);
        String cancelPath = getCancelPathFromReferer(referer, id, profileId);
        model.addAttribute("user", user);
        model.addAttribute("referer", referer);
        model.addAttribute("profileId", profileId);
        model.addAttribute("cancelPath", cancelPath);
        model.addAttribute("delegateReactivateUserCommentForm", delegateReactivateUserCommentForm);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Reactivate User Success - " + user.getFullName());
        return "enable-user-check-answers";
    }

    @GetMapping("/users/manage/{id}/activate-check-answers")
    @PreAuthorize("@accessControlService.canEnableUser(#id)")
    public String enableUserCheckAnswersGet(@PathVariable String id,
                                            Model model,
                                            HttpSession session,
                                            String referer,
                                            String profileId) {
        EntraUserDto user = userService.getEntraUserById(id).orElseThrow();
        DelegateReactivateUserCommentForm delegateReactivateUserCommentForm =
                getObjectFromHttpSession(session, "delegateReactivateUserCommentForm", DelegateReactivateUserCommentForm.class)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatusCode.valueOf(404)));
        String cancelPath = getCancelPathFromReferer(referer, id, profileId);
        model.addAttribute("user", user);
        model.addAttribute("referer", referer);
        model.addAttribute("profileId", profileId);
        model.addAttribute("cancelPath", cancelPath);
        model.addAttribute("delegateReactivateUserCommentForm", delegateReactivateUserCommentForm);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Reactivate User Success - " + user.getFullName());
        return "enable-user-check-answers";
    }

    @PostMapping("/users/manage/{id}/activate-check-answers")
    @PreAuthorize("@accessControlService.canEnableUser(#id)")
    public String enableUserCheckAnswersPost(@PathVariable String id,
                                         Authentication authentication,
                                         Model model,
                                         HttpSession session,
                                         String referer,
                                         String profileId) {

        EntraUserDto user = userService.getEntraUserById(id).orElseThrow();
        UUID enabledUserId = UUID.fromString(user.getId());
        UUID enabledByUserId = loginService.getCurrentEntraUser(authentication).getId();
        DelegateReactivateUserCommentForm delegateReactivateUserCommentForm =
                getObjectFromHttpSession(session, "delegateReactivateUserCommentForm", DelegateReactivateUserCommentForm.class)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatusCode.valueOf(404)));
        userAccountStatusService.enableUser(enabledUserId, enabledByUserId, delegateReactivateUserCommentForm.getComment());

        String cancelPath = getCancelPathFromReferer(referer, id, profileId);
        model.addAttribute("user", user);
        model.addAttribute("referer", referer);
        model.addAttribute("cancelPath", cancelPath);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Reactivate User Success - " + user.getFullName());
        session.removeAttribute("delegateReactivateUserCommentForm");
        return "enable-user-completed";
    }

    private static String rolesCheckAnswerErrorRedirect(UUID uuid, String errorMessage) {
        return "redirect:/admin/users/edit/" + uuid + "/roles-check-answer?errorMessage="
                + UriUtils.encodeQueryParam(errorMessage, StandardCharsets.UTF_8);
    }

    @NotNull
    protected static String buildErrorString(BindingResult result) {
        StringBuilder errorMessage = new StringBuilder();
        List<ObjectError> errors = result.getAllErrors();
        for (int i = 0; i < errors.size(); i++) {
            ObjectError error = errors.get(i);
            errorMessage.append(error.getDefaultMessage());
            if (i < errors.size() - 1) {
                errorMessage.append("\n");
            }
        }
        return errorMessage.toString();
    }

    @GetMapping("/user/create/details")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).CREATE_EXTERNAL_USER)")
    public String createUser(UserDetailsForm userDetailsForm, HttpSession session, Model model) {
        EntraUserDto user = getObjectFromHttpSession(session, "user", EntraUserDto.class).orElse(null);
        if (Objects.isNull(user)) {
            user = new EntraUserDto();
        }
        UserType selectedUserType = getObjectFromHttpSession(session, "selectedUserType", UserType.class).orElse(null);
        model.addAttribute("selectedUserType", selectedUserType);
        // If user is already in session, populate the form with existing user details
        userDetailsForm = UserUtils.populateUserDetailsFormWithSession(userDetailsForm, user, session);
        model.addAttribute("userDetailsForm", userDetailsForm);
        model.addAttribute("user", user);

        // Store the model in session to handle validation errors later
        session.setAttribute("createUserDetailsModel", model);
        session.setAttribute("createUserFlowStage", "user/create/details");
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Add user details");
        if (session.getAttribute(EMAIL_ALREADY_EXISTS_ATTRIBUTE) != null) {
            session.removeAttribute(EMAIL_ALREADY_EXISTS_ATTRIBUTE);
            BindingResult emailConflict = new BeanPropertyBindingResult(userDetailsForm, "userDetailsForm");
            emailConflict.rejectValue("email", "error.email", EMAIL_ALREADY_EXISTS_MESSAGE);
            model.addAttribute(BindingResult.MODEL_KEY_PREFIX + "userDetailsForm", emailConflict);
        }
        return "add-user-details";
    }

    @PostMapping("/user/create/details")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).CREATE_EXTERNAL_USER)")
    public String postUser(
            @Valid UserDetailsForm userDetailsForm, BindingResult result,
            HttpSession session, Model model) {

        EntraUserDto user = getObjectFromHttpSession(session, "user", EntraUserDto.class).orElse(null);
        if (Objects.isNull(user)) {
            user = new EntraUserDto();
        }
        if (Objects.nonNull(userDetailsForm.getEmail()) && !userDetailsForm.getEmail().isEmpty()) {
            if (createUserDataApiEnabled()) {
                checkEmailAvailableViaApi(userDetailsForm.getEmail().trim(), result);
            } else if (userService.userExistsByEmail(userDetailsForm.getEmail())) {
                // Check if the existing user is a multi-firm user
                if (userService.isMultiFirmUserByEmail(userDetailsForm.getEmail())) {
                    result.rejectValue("email", "error.email",
                            "This email address is already registered as a multi-firm user");
                } else {
                    result.rejectValue("email", "error.email", "Email address already exists");
                }
            }

            if (!emailValidationService.isValidEmailDomain(userDetailsForm.getEmail())) {
                result.rejectValue("email", "email.invalidDomain",
                        "The email address domain is not valid or cannot receive emails.");
            }
        }

        if (result.hasErrors()) {
            log.debug("Validation errors occurred while creating user: {}", result.getAllErrors());

            Model modelFromSession = getObjectFromHttpSession(session, "createUserDetailsModel", Model.class).orElse(null);
            if (modelFromSession == null) {
                return "redirect:/admin/user/create/details";
            }

            model.addAttribute("userTypes", modelFromSession.getAttribute("userTypes"));
            model.addAttribute("user", modelFromSession.getAttribute("user"));
            return "add-user-details";
        }

        // Set user details from the form
        user.setFirstName(userDetailsForm.getFirstName().trim());
        user.setLastName(userDetailsForm.getLastName().trim());
        user.setFullName(userDetailsForm.getFirstName().trim() + " " + userDetailsForm.getLastName().trim());
        user.setEmail(userDetailsForm.getEmail().trim());
        session.setAttribute("user", user);
        session.setAttribute("isUserManager", userDetailsForm.getUserManager());

        // Clear the createUserDetailsModel from session to avoid stale data
        session.removeAttribute("createUserDetailsModel");

        // Check feature flag to determine next step
        return "redirect:/admin/user/create/multi-firm";
    }

    @GetMapping("/user/create/multi-firm")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).CREATE_EXTERNAL_USER)")
    public String createUserMultiFirm(MultiFirmForm multiFirmForm, HttpSession session, Model model) {
        // Check if multi-firm feature is enabled
        EntraUserDto user = getObjectFromHttpSession(session, "user", EntraUserDto.class).orElse(null);
        if (Objects.isNull(user)) {
            return "redirect:/admin/user/create/details";
        }

        // Pre-populate form with value from session if it exists
        Boolean isMultiFirmUser = getObjectFromHttpSession(session, "isMultiFirmUser", Boolean.class).orElse(null);
        if (isMultiFirmUser != null) {
            multiFirmForm.setMultiFirmUser(isMultiFirmUser);
        }

        session.setAttribute("createUserFlowStage", "user/create/multi-firm");
        model.addAttribute("multiFirmForm", multiFirmForm);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Allow multi-firm access");
        return "add-user-multi-firm";
    }

    @PostMapping("/user/create/multi-firm")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).CREATE_EXTERNAL_USER)")
    public String postUserMultiFirm(@Valid MultiFirmForm multiFirmForm, BindingResult result,
            HttpSession session, Model model) {

        if (multiFirmForm.getMultiFirmUser() == null) {
            result.rejectValue("multiFirmUser", "error.multiFirmUser",
                    "You must select whether this user requires access to multiple firms");
        }

        if (result.hasErrors()) {
            log.debug("Validation errors occurred while setting multi-firm access: {}", result.getAllErrors());
            model.addAttribute("multiFirmForm", multiFirmForm);
            model.addAttribute(ModelAttributes.PAGE_TITLE, "Allow multi-firm access");
            return "add-user-multi-firm";
        }

        // Update user in session with multi-firm flag
        EntraUserDto user = getObjectFromHttpSession(session, "user", EntraUserDto.class).orElse(null);
        if (Objects.isNull(user)) {
            return "redirect:/admin/user/create/details";
        }

        session.setAttribute("isMultiFirmUser", multiFirmForm.getMultiFirmUser());

        // If user is multi-firm, skip the firm selection page and go directly to
        // check-answers. The API needs a firm for every user, so it is always selected.
        if (Boolean.TRUE.equals(multiFirmForm.getMultiFirmUser()) && !createUserDataApiEnabled()) {
            // Clear any previously selected firm from session
            session.removeAttribute("firm");
            session.removeAttribute("firmSearchForm");
            return "redirect:/admin/user/create/check-answers";
        }

        return "redirect:/admin/user/create/firm";
    }

    @GetMapping("/user/create/firm")
    public String createUserFirm(FirmSearchForm firmSearchForm, HttpSession session, Model model,
            @RequestParam(value = "firmSearchResultCount", defaultValue = "10") Integer count) {

        Boolean isMultiFirmUser = getObjectFromHttpSession(session, "isMultiFirmUser", Boolean.class).orElse(null);

        // If firmSearchForm is already populated from session (e.g., validation
        // errors), keep it
        FirmSearchForm existingForm = getObjectFromHttpSession(session, "firmSearchForm", FirmSearchForm.class).orElse(null);
        if (existingForm != null) {
            firmSearchForm = existingForm;
        } else if (session.getAttribute("firm") != null) {
            // Grab firm search details from session firm if coming here from the
            // confirmation screen.
            FirmDto firm = getObjectFromHttpSession(session, "firm", FirmDto.class)
                    .orElseThrow(CreateUserDetailsIncompleteException::new);
            firmSearchForm = FirmSearchForm.builder()
                    .selectedFirmId(firm.getId())
                    .firmSearch(firm.getName())
                    .build();
        }
        int validatedCount = Math.max(10, Math.min(count, 100));
        boolean showSkipFirmSelection = Boolean.TRUE.equals(isMultiFirmUser) && !createUserDataApiEnabled();
        model.addAttribute("firmSearchForm", firmSearchForm);
        model.addAttribute("firmSearchResultCount", validatedCount);
        model.addAttribute("showSkipFirmSelection", showSkipFirmSelection);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Select firm");
        session.setAttribute("createUserFlowStage", "user/create/firm");
        return "add-user-firm";
    }

    @PostMapping("/user/create/firm")
    public String postUserFirm(@Valid FirmSearchForm firmSearchForm, BindingResult result,
            HttpSession session, Model model) {

        if (result.hasErrors()) {
            log.debug("Validation errors occurred while searching for firm: {}", result.getAllErrors());
            Boolean isMultiFirmUser = getObjectFromHttpSession(session, "isMultiFirmUser", Boolean.class).orElse(null);
            boolean showSkipFirmSelection = Boolean.TRUE.equals(isMultiFirmUser) && !createUserDataApiEnabled();
            model.addAttribute("showSkipFirmSelection", showSkipFirmSelection);
            // Store the form in session to preserve input on redirect
            session.setAttribute("firmSearchForm", firmSearchForm);
            return "add-user-firm";
        }

        session.removeAttribute("firm");

        if (firmSearchForm.getSelectedFirmId() != null) {
            try {
                FirmDto selectedFirm = firmService.getFirm(firmSearchForm.getSelectedFirmId());
                selectedFirm.setSkipFirmSelection(firmSearchForm.isSkipFirmSelection());
                session.setAttribute("firm", selectedFirm);
            } catch (Exception e) {
                log.error("Error retrieving selected firm: {}", e.getMessage());
                result.rejectValue("firmSearch", "error.firm", "Invalid firm selection. Please try again.");
                return "add-user-firm";
            }
        } else if (firmSearchForm.getFirmSearch() != null && !firmSearchForm.getFirmSearch().isBlank()) {
            // Fallback: search by name if no specific firm was selected
            List<FirmDto> firms = createUserDataApiEnabled()
                    ? createUserApiService.searchFirms(firmSearchForm.getFirmSearch(), FIRM_FALLBACK_SEARCH_LIMIT)
                    : firmService.getAllFirmsFromCache();
            FirmDto selectedFirm = firms.stream()
                    .filter(firm -> firm.getName().toLowerCase().contains(firmSearchForm.getFirmSearch().toLowerCase()))
                    .sorted((s1, s2) -> Integer.compare(relevance(s2, firmSearchForm.getFirmSearch()),
                            relevance(s1, firmSearchForm.getFirmSearch())))
                    .findFirst()
                    .orElse(null);

            if (selectedFirm == null) {
                result.rejectValue("firmSearch", "error.firm",
                        "No firm found with that name. Please select from the dropdown.");
                return "add-user-firm";
            }
            firmSearchForm.setFirmSearch(selectedFirm.getName());
            firmSearchForm.setSelectedFirmId(selectedFirm.getId());
            session.setAttribute("firm", selectedFirm);
        }

        if (createUserDataApiEnabled() && session.getAttribute("firm") == null) {
            // The API needs a firm for every user, so skipping the selection is not possible
            result.rejectValue("firmSearch", "error.firm", "Select a firm");
            model.addAttribute("showSkipFirmSelection", false);
            return "add-user-firm";
        }

        session.setAttribute("firmSearchForm", firmSearchForm);
        return "redirect:/admin/user/create/check-answers";
    }

    @GetMapping("/user/create/check-answers")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).CREATE_EXTERNAL_USER)")
    public String getUserCheckAnswers(Model model, HttpSession session) {
        EntraUserDto user = getObjectFromHttpSession(session, "user", EntraUserDto.class)
                .orElseThrow(CreateUserDetailsIncompleteException::new);
        model.addAttribute("user", user);

        FirmDto selectedFirm = getObjectFromHttpSession(session, "firm", FirmDto.class).orElse(null);
        if (selectedFirm == null && createUserDataApiEnabled()) {
            return "redirect:/admin/user/create/firm";
        }
        model.addAttribute("firm", selectedFirm);

        boolean isUserManager = getObjectFromHttpSession(session, "isUserManager", Boolean.class).orElse(false);
        model.addAttribute("isUserManager", isUserManager);

        Boolean isMultiFirmUser = getObjectFromHttpSession(session, "isMultiFirmUser", Boolean.class).orElse(null);
        model.addAttribute("isMultiFirmUser", isMultiFirmUser != null ? isMultiFirmUser : false);

        model.addAttribute(ModelAttributes.PAGE_TITLE, "Check your answers");
        session.setAttribute("createUserFlowStage", "user/create/check-answers");
        return "add-user-check-answers";
    }

    @PostMapping("/user/create/check-answers")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).CREATE_EXTERNAL_USER)")
    public String addUserCheckAnswers(HttpSession session, Authentication authentication, Model model) {
        Optional<EntraUserDto> userOptional = getObjectFromHttpSession(session, "user", EntraUserDto.class);
        Optional<FirmDto> firmOptional = getObjectFromHttpSession(session, "firm", FirmDto.class);
        Boolean isMultiFirmUser = getObjectFromHttpSession(session, "isMultiFirmUser", Boolean.class).orElse(null);
        boolean userManager = getObjectFromHttpSession(session, "isUserManager", Boolean.class)
                .orElseThrow(CreateUserDetailsIncompleteException::new);
        if (userOptional.isPresent() && createUserDataApiEnabled()) {
            return createUserViaApi(userOptional.get(), firmOptional.orElse(null),
                    Boolean.TRUE.equals(isMultiFirmUser), session, authentication, model);
        }
        if (userOptional.isPresent()) {
            EntraUserDto user = userOptional.get();

            // Handle firm selection - multi-firm users can skip firm selection
            FirmDto selectedFirm = firmOptional.orElseGet(() -> {
                // For multi-firm users who skip firm selection, create a placeholder
                if (Boolean.TRUE.equals(isMultiFirmUser)) {
                    FirmDto firm = new FirmDto();
                    firm.setSkipFirmSelection(true);
                    return firm;
                }
                throw new CreateUserDetailsIncompleteException();
            });

            CurrentUserDto currentUserDto = loginService.getCurrentUser(authentication);
            try {
                EntraUser entraUser = userService.createUser(user, selectedFirm,
                        userManager, currentUserDto.getName(), isMultiFirmUser != null ? isMultiFirmUser : false);

                // Multi-firm users only have entra_user entry, no user_profile
                // Non-multi-firm users get a user_profile with firm assignment
                if (Boolean.TRUE.equals(isMultiFirmUser)) {
                    // Multi-firm user - no profile created
                    session.setAttribute("userProfile", null);
                } else {
                    // Regular user - profile created with firm
                    session.setAttribute("userProfile",
                            mapper.map(entraUser.getUserProfiles().stream().findFirst(), UserProfileDto.class));
                }

                String firmDescription = Boolean.TRUE.equals(isMultiFirmUser)
                        ? "(Multi-firm user)"
                        : selectedFirm.getId().toString();
                CreateUserAuditEvent createUserAuditEvent = new CreateUserAuditEvent(currentUserDto, entraUser,
                        firmDescription, userManager);
                eventService.logEvent(createUserAuditEvent);
            } catch (TechServicesClientException techServicesClientException) {
                log.debug("Error creating user: {}", techServicesClientException.getMessage());
                model.addAttribute("errorMessage", techServicesClientException.getMessage());
                model.addAttribute("errors", techServicesClientException.getErrors());

                return checkAnswersWithError(model, user, selectedFirm, userManager,
                        Boolean.TRUE.equals(isMultiFirmUser));
            }

        } else {
            log.error("No user attribute was present in request. User not created.");
            return cancelUserCreation(session);
        }

        session.removeAttribute("firm");
        session.removeAttribute("selectedUserType");

        return "redirect:/admin/user/create/confirmation";
    }

    @GetMapping("/user/create/confirmation")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).CREATE_EXTERNAL_USER)")
    public String addUserCreated(Model model, HttpSession session) {
        Optional<EntraUserDto> userOptional = getObjectFromHttpSession(session, "user", EntraUserDto.class);
        Optional<UserProfileDto> userProfileOptional = getObjectFromHttpSession(session, "userProfile",
                UserProfileDto.class);

        // Get multi-firm user flag from session
        Boolean isMultiFirmUser = getObjectFromHttpSession(session, "isMultiFirmUser", Boolean.class).orElse(null);

        if (userOptional.isPresent()) {
            EntraUserDto user = userOptional.get();
            model.addAttribute("user", user);

            // Multi-firm users don't have a user profile - only entra_user entry
            // Regular users have a user profile with firm assignment
            if (createUserDataApiEnabled() || Boolean.TRUE.equals(isMultiFirmUser)) {
                // No profile to show: multi-firm users have none, and the API creates the profile itself
                model.addAttribute("userProfile", null);
            } else {
                // Regular user should have a profile
                if (userProfileOptional.isPresent()) {
                    model.addAttribute("userProfile", userProfileOptional.get());
                } else {
                    log.error("No userProfile attribute was present in request for non-multi-firm user.");
                }
            }
        } else {
            log.warn("No user attribute was present in request. Redirecting to /admin/users.");
            clearCreateUserSessionAttributes(session);
            return "redirect:/admin/users";
        }

        model.addAttribute("isMultiFirmUser", isMultiFirmUser != null ? isMultiFirmUser : false);

        clearCreateUserSessionAttributes(session);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "User created");
        return "add-user-created";
    }

    @GetMapping("/user/create/cancel/confirmation")
    public String confirmCancelCreateUser(HttpSession session, Model model) {
        String stageUrl = getObjectFromHttpSession(session, "createUserFlowStage", String.class).orElse("user/create/details");
        model.addAttribute("stageUrl", stageUrl);
        return "cancel-add-user-confirmation";
    }

    @GetMapping("/user/create/cancel")
    public String cancelUserCreation(HttpSession session) {
        clearCreateUserSessionAttributes(session);
        session.removeAttribute("firm");
        session.removeAttribute("selectedUserType");
        session.removeAttribute("isFirmAdmin");
        session.removeAttribute("multiFirmForm");
        session.removeAttribute("apps");
        session.removeAttribute("roles");
        session.removeAttribute("officeData");
        session.removeAttribute("firmSearchTerm");
        session.removeAttribute(EMAIL_ALREADY_EXISTS_ATTRIBUTE);
        session.removeAttribute("delegateReactivateUserId");
        session.removeAttribute("delegateReactivateUserReasonForm");
        session.removeAttribute("delegateReactivateUserId");
        session.removeAttribute("profileId");
        return "redirect:/admin/users";
    }

    private void clearCreateUserSessionAttributes(HttpSession session) {
        session.removeAttribute("user");
        session.removeAttribute("userProfile");
        session.removeAttribute("isUserManager");
        session.removeAttribute("isMultiFirmUser");
        session.removeAttribute("firmSearchForm");
        session.removeAttribute("createUserDetailsModel");
        session.removeAttribute("createUserFlowStage");
    }

    /**
     * Get User Details for editing
     *
     * @param id    User ID
     * @param model Model to hold user details form and user data
     * @return View name for editing user details
     * @throws IOException              If an error occurs during user retrieval
     * @throws IllegalArgumentException If the user ID is invalid or not found
     */

    @GetMapping("/users/edit/{id}/details")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_DETAILS)")
    public String editUserDetails(@PathVariable String id, Model model, HttpSession session) {
        if (manageUsersDataApiEnabled) {
            UUID profileId = parseAssignmentId(id);
            var profile = userProfileQueryService.getProfile(profileId);
            var account = apiAccountForEdit(profile);
            EditUserDetailsForm form = new EditUserDetailsForm();
            var draft = apiDetailsDraft(session, profileId);
            if (draft != null && draft.entraObjectId().equals(profile.userEntraObjectId())) {
                form.setFirstName(draft.firstName());
                form.setLastName(draft.lastName());
                form.setEmail(draft.email());
            } else {
                form.setFirstName(account.firstName());
                form.setLastName(account.lastName());
                form.setEmail(account.email());
            }
            model.addAttribute("editUserDetailsForm", form);
            populateApiEditDetailsModel(model, profile);
            return "edit-user-details";
        }
        UserProfileDto user = userService.getUserProfileById(id).orElseThrow();
        EditUserDetailsForm editUserDetailsForm = new EditUserDetailsForm();
        editUserDetailsForm.setFirstName(user.getEntraUser().getFirstName());
        editUserDetailsForm.setLastName(user.getEntraUser().getLastName());
        editUserDetailsForm.setEmail(user.getEntraUser().getEmail());

        model.addAttribute("editUserDetailsForm", editUserDetailsForm);
        model.addAttribute("user", user);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Edit user details - " + user.getFullName());
        return "edit-user-details";
    }

    /**
     * Update user details
     *
     * @param id                  User ID
     * @param editUserDetailsForm User details form
     * @param result              Binding result for validation errors
     * @param session             HttpSession to store user details
     * @return Redirect to user management page
     * @throws IOException              If an error occurs during user update
     * @throws IllegalArgumentException If the user ID is invalid or not found
     */
    @PostMapping("/users/edit/{id}/details")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_DETAILS)")
    public String updateUserDetails(@PathVariable String id,
                                    @Valid EditUserDetailsForm editUserDetailsForm,
                                    BindingResult result,
                                    HttpSession session,
                                    Model model,
                                    RedirectAttributes redirectAttributes,
                                    Authentication authentication) throws IOException {
        if (manageUsersDataApiEnabled) {
            UUID profileId = parseAssignmentId(id);
            var profile = userProfileQueryService.getProfile(profileId);
            apiAccountForEdit(profile);
            populateApiEditDetailsModel(model, profile);
            if (editUserDetailsForm.getEmail() != null && !editUserDetailsForm.getEmail().isEmpty()
                    && !emailValidationService.isValidEmailDomain(editUserDetailsForm.getEmail())) {
                result.rejectValue("email", "email.invalidDomain",
                        "The email address domain is not valid or cannot receive emails.");
            }
            if (result.hasErrors()) {
                session.removeAttribute("apiEditUserDetails");
                return "edit-user-details";
            }
            session.setAttribute("apiEditUserDetails", new ApiEditUserDetailsDraft(profileId,
                    profile.userEntraObjectId(), editUserDetailsForm.getFirstName(),
                    editUserDetailsForm.getLastName(), editUserDetailsForm.getEmail()));
            return "redirect:/admin/users/edit/" + profileId + "/details-check-answer";
        }
        UserProfileDto user = userService.getUserProfileById(id).orElseThrow();
        model.addAttribute("user", user);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Edit user details - " + user.getFullName());

        if (Objects.nonNull(editUserDetailsForm.getEmail()) && !editUserDetailsForm.getEmail().isEmpty()) {
            boolean isSameEmail = Objects.equals(user.getEntraUser().getEmail(), editUserDetailsForm.getEmail());
            if (!isSameEmail && userService.userExistsByEmail(editUserDetailsForm.getEmail())) {
                // Check if the existing user is a multi-firm user
                if (userService.isMultiFirmUserByEmail(editUserDetailsForm.getEmail())) {
                    result.rejectValue("email", "error.email",
                            "This email address is already registered as a multi-firm user.");
                } else {
                    result.rejectValue("email", "error.email", "This email address is already associated with another user.");
                }
            }

            if (!emailValidationService.isValidEmailDomain(editUserDetailsForm.getEmail())) {
                result.rejectValue("email", "email.invalidDomain",
                        "The email address domain is not valid or cannot receive emails.");
            }
        }
        if (result.hasErrors()) {
            log.info("Validation errors occurred while updating user details: {}", result.getAllErrors());
            return "edit-user-details";
        }
        UserProfile currentUserProfile = loginService.getCurrentProfile(authentication);

        userService.updateUserDetails(user.getEntraUser().getId(),
                editUserDetailsForm.getEmail(),
                editUserDetailsForm.getFirstName(),
                editUserDetailsForm.getLastName(),
                currentUserProfile);

        //model.addAttribute("isEditUserSuccess", true);

        // Add success message
        redirectAttributes.addFlashAttribute("isEditUserSuccess",
                true);

        // Redirect to manage user page
        return "redirect:/admin/users/manage/" + UUID.fromString(id);
    }

    @GetMapping("/users/edit/{id}/details-check-answer")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_DETAILS)")
    public String apiEditDetailsCheckAnswers(@PathVariable String id, Model model, HttpSession session) {
        requireApiEditDetails();
        UUID profileId = parseAssignmentId(id);
        var draft = apiDetailsDraft(session, profileId);
        if (draft == null) {
            return "redirect:/admin/users/edit/" + profileId + "/details";
        }
        var profile = userProfileQueryService.getProfile(profileId);
        apiAccountForEdit(profile);
        if (!draft.entraObjectId().equals(profile.userEntraObjectId())) {
            session.removeAttribute("apiEditUserDetails");
            throw new AccessDeniedException("Profile identity changed");
        }
        EditUserDetailsForm form = new EditUserDetailsForm();
        form.setFirstName(draft.firstName());
        form.setLastName(draft.lastName());
        form.setEmail(draft.email());
        model.addAttribute("editUserDetailsForm", form);
        populateApiEditDetailsModel(model, profile);
        return "edit-user-details-check-answer";
    }

    @PostMapping("/users/edit/{id}/details-check-answer")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_DETAILS)")
    public String apiEditDetailsConfirm(@PathVariable String id, HttpSession session,
                                        RedirectAttributes redirectAttributes) {
        requireApiEditDetails();
        UUID profileId = parseAssignmentId(id);
        ApiEditUserDetailsDraft draft;
        synchronized (org.springframework.web.util.WebUtils.getSessionMutex(session)) {
            draft = apiDetailsDraft(session, profileId);
            if (draft != null) {
                session.removeAttribute("apiEditUserDetails");
            }
        }
        if (draft == null) {
            return "redirect:/admin/users/edit/" + profileId + "/details";
        }
        var profile = userProfileQueryService.getProfile(profileId);
        if (!draft.entraObjectId().equals(profile.userEntraObjectId())) {
            throw new AccessDeniedException("Profile identity changed");
        }
        if (!userProfileQueryService.updateDetails(new UpdateUserDetailsRequest(draft.entraObjectId(),
                draft.firstName(), draft.lastName(), draft.email()))) {
            log.warn("Data API did not accept user details update");
            redirectAttributes.addFlashAttribute("errorMessage",
                    "The user details could not be updated. Check the details and try again.");
            return "redirect:/admin/users/manage/" + profileId;
        }
        redirectAttributes.addFlashAttribute("isEditUserSuccess", true);
        return "redirect:/admin/users/manage/" + profileId;
    }

    private UserAccountSummaryView apiAccountForEdit(UserProfileDetailView profile) {
        if (!"EXTERNAL".equals(profile.userType().name()) || profile.userEntraObjectId() == null) {
            throw new UserDataApiClientException("User account details unavailable", 503);
        }
        return userProfileQueryService.getAccount(profile.userEntraObjectId());
    }

    private void populateApiEditDetailsModel(Model model, UserProfileDetailView profile) {
        model.addAttribute("user", Map.of("id", profile.userProfileId()));
        model.addAttribute("id", profile.userProfileId());
        model.addAttribute("apiEditDetails", true);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Edit user details - " + profile.fullName());
    }

    private void requireApiEditDetails() {
        if (!manageUsersDataApiEnabled) {
            throw new UserDataApiClientException("API user details editing is not enabled", 404);
        }
    }

    private ApiEditUserDetailsDraft apiDetailsDraft(HttpSession session, UUID profileId) {
        Object value = session.getAttribute("apiEditUserDetails");
        return value instanceof ApiEditUserDetailsDraft draft && draft.profileId().equals(profileId) ? draft : null;
    }

    private record ApiEditUserDetailsDraft(UUID profileId, UUID entraObjectId, String firstName, String lastName,
                                           String email) implements java.io.Serializable { }

    /**
     * Retrieves available apps for user and their currently assigned apps.
     */
    @GetMapping("/users/edit/{id}/apps")
    @PreAuthorize("@accessControlService.canEditUserAppRoleAssignments(#id)")
    public String editUserApps(@PathVariable String id,
            @RequestParam(value = "errorMessage", required = false) String errorMessage,
            Model model, HttpSession session, Authentication authentication) {
        UserProfile currentUserProfile = loginService.getCurrentProfile(authentication);
        UserProfileDto user = userService.getUserProfileById(id).orElseThrow();
        UserType userType = user.getUserType();
        Set<AppDto> userAssignedApps = userService.getUserAppsByUserId(id);
        List<AppDto> availableApps = userService.getAppsByUserType(userType);

        List<AppDto> editableApps = availableApps.stream()
                .filter(AppDto::isEnabled)
                .filter(app -> roleAssignmentService.canUserAssignRolesForApp(currentUserProfile, app))
                .sorted()
                .toList();

        List<String> selectedApps = getListFromHttpSession(session, "selectedApps", String.class)
                .orElse(List.of());
        @SuppressWarnings("unchecked")
        Map<Integer, List<String>> selectedAppRole = (Map<Integer, List<String>>) session
                .getAttribute("editUserAllSelectedRoles");
        if (!selectedApps.isEmpty()) {
            editableApps.forEach(app -> {
                app.setSelected(selectedApps.contains(app.getId()));
            });
            flagEditableApps(id, editableApps);
        } else if (selectedAppRole == null) {
            // Add selected attribute to available apps based on user assigned apps
            editableApps.forEach(app -> {
                app.setSelected(userAssignedApps.stream()
                        .anyMatch(userApp -> userApp.getId().equals(app.getId())));
            });
            flagEditableApps(id, editableApps);
        }

        session.removeAttribute("roleSelectableAppIndexes");
        model.addAttribute("user", user);
        model.addAttribute("apps", editableApps);
        model.addAttribute("groupedApps", appService.buildGroupedApps(editableApps.stream()
                .filter(app -> !app.isHiddenFromSelection()).toList()));
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Edit user services - " + user.getFullName());
        if (errorMessage != null) {
            model.addAttribute("errorMessage", errorMessage);
        }
        return "edit-user-apps";
    }

    private void flagEditableApps(String userProfileId, List<AppDto> editableApps) {
        if (!accessControlService.canAssignAppRoles(userProfileId)) {
            editableApps.stream()
                    .filter(app -> !app.isSelected())
                    .forEach(appDto -> {
                        appDto.setChangeNotAllowed(true);
                        appDto.setHiddenFromSelection(true);
                    });
        }

        if (!accessControlService.canRemoveAppRoles(userProfileId)) {
            editableApps.stream()
                    .filter(AppDto::isSelected)
                    .forEach(appDto -> appDto.setChangeNotAllowed(true));
        }

    }

    @PostMapping("/users/edit/{id}/apps")
    @PreAuthorize("@accessControlService.canEditUserAppRoleAssignments(#id)")
    public RedirectView setSelectedAppsEdit(@PathVariable String id,
            @RequestParam(value = "apps", required = false) List<String> apps,
            HttpSession session) {

        // Handle case where no apps are selected (apps will be null)
        List<String> unsortedApps = apps != null ? apps : new ArrayList<>();

        // Sort selected apps by their ordinal to maintain consistent order
        List<String> selectedApps = unsortedApps.stream()
                .map(appId -> userService.getAppByAppId(appId).orElse(null))
                .filter(Objects::nonNull)
                .sorted()
                .map(AppDto::getId)
                .collect(Collectors.toList());

        // Get previous app selection to determine if roles need to be cleaned up
        List<String> previousSelectedApps = getListFromHttpSession(session, "selectedApps", String.class)
                .orElse(new ArrayList<>());

        session.setAttribute("selectedApps", selectedApps);

        // Clean up role selections when app selection changes
        @SuppressWarnings("unchecked")
        Map<Integer, List<String>> editUserAllSelectedRoles = (Map<Integer, List<String>>) session
                .getAttribute("editUserAllSelectedRoles");

        if (editUserAllSelectedRoles != null && !selectedApps.equals(previousSelectedApps)) {
            // App selection changed - need to clean up and reindex role data
            Map<Integer, List<String>> cleanedRoles = new HashMap<>();

            // Only preserve role data for apps that are still selected and reindex them
            for (int i = 0; i < selectedApps.size(); i++) {
                String appId = selectedApps.get(i);
                int previousIndex = previousSelectedApps.indexOf(appId);
                if (previousIndex >= 0 && editUserAllSelectedRoles.containsKey(previousIndex)) {
                    cleanedRoles.put(i, editUserAllSelectedRoles.get(previousIndex));
                }
            }
            session.setAttribute("editUserAllSelectedRoles", cleanedRoles);
        }

        if (selectedApps.isEmpty()) {
            // Ensure passed in ID is a valid UUID to avoid open redirects.
            session.setAttribute("editUserAllSelectedRoles", new HashMap<>());
            UUID uuid = UUID.fromString(id);
            return new RedirectView(String.format("/admin/users/edit/%s/roles-check-answer", uuid));
        }

        // Ensure passed in ID is a valid UUID to avoid open redirects.
        UUID uuid = UUID.fromString(id);
        return new RedirectView(String.format("/admin/users/edit/%s/roles", uuid));
    }

    /**
     * Retrieves available roles for user and their currently assigned roles.
     *
     * @param id               User ID
     * @param selectedAppIndex Index of the currently selected app
     * @param model            Model to hold user and role data
     * @param session          HttpSession to store selected apps and roles
     * @return View name for editing user roles
     * @throws IllegalArgumentException If the user ID is invalid or not found
     * @throws IOException              If an error occurs during user retrieval
     */
    @GetMapping("/users/edit/{id}/roles")
    @PreAuthorize("@accessControlService.canEditUserAppRoleAssignments(#id)")
    public String editUserRoles(@PathVariable String id,
            @RequestParam(defaultValue = "0") Integer selectedAppIndex,
            RolesForm rolesForm,
            @RequestParam(value = "errorMessage", required = false) String errorMessage,
            Authentication authentication,
            Model model, HttpSession session, RedirectAttributes redirectAttributes) {

        final UserProfileDto user = userService.getUserProfileById(id).orElseThrow();
        List<String> selectedApps = getListFromHttpSession(session, "selectedApps", String.class)
                .orElseGet(() -> {
                    // If no selectedApps in session, get user's current apps
                    Set<AppDto> userApps = userService.getUserAppsByUserId(id);
                    List<String> userAppIds = userApps.stream()
                            .map(AppDto::getId)
                            .collect(Collectors.toList());
                    session.setAttribute("selectedApps", userAppIds);
                    return userAppIds;
                });

        // Ensure the selectedAppIndex is within bounds
        if (selectedApps.isEmpty()) {
            // No apps assigned to user, redirect back to manage page
            return "redirect:/admin/users/manage/" + UUID.fromString(id);
        }

        Integer currentSelectedAppIndex = selectedAppIndex != null ? selectedAppIndex : 0;

        // Ensure the index is within bounds
        if (currentSelectedAppIndex >= selectedApps.size()) {
            currentSelectedAppIndex = 0;
        }

        @SuppressWarnings("unchecked")
        Map<Integer, List<String>> editUserAllSelectedRoles =
                (Map<Integer, List<String>>) getObjectFromHttpSession(session, "editUserAllSelectedRoles", Map.class)
                        .orElse(new HashMap<>());
        List<AppRoleDto> roles = List.of();
        List<AppRoleDto> userRoles = List.of();
        String currentAppId = selectedApps.get(currentSelectedAppIndex);

        while (currentSelectedAppIndex < selectedApps.size()) {
            currentAppId = selectedApps.get(currentSelectedAppIndex);
            FirmType userFirmType = user.getFirm() != null ? user.getFirm().getType() : null;
            roles = userService.getAppRolesByAppIdAndUserType(currentAppId,
                    user.getUserType(), userFirmType);
            UserProfile editorProfile = loginService.getCurrentProfile(authentication);
            if (!roles.isEmpty()) {
                roles = roleAssignmentService.filterRoles(editorProfile.getAppRoles(),
                        roles.stream().map(role -> UUID.fromString(role.getId())).toList());
            }
            userRoles = userService.getUserAppRolesByUserId(id);

            // Skip role selection if there is only one selectable role
            if (roles.size() != 1) {
                break;
            }

            editUserAllSelectedRoles.put(currentSelectedAppIndex, roles.stream().map(AppRoleDto::getId).toList());
            session.setAttribute("editUserAllSelectedRoles", editUserAllSelectedRoles);
            currentSelectedAppIndex++;
            if (currentSelectedAppIndex >= selectedApps.size()) {
                model.addAttribute("backUrl", getBackButtonUrl(id, session, currentSelectedAppIndex));
                return "redirect:/admin/users/edit/" + UUID.fromString(id) + "/roles-check-answer";
            }

        }

        // Store the app indexes for which roles can be selected, to guide back button
        Set<Integer> roleSelectableAppIndexes = getSetFromHttpSession(session, "roleSelectableAppIndexes", Integer.class)
                .orElseGet(TreeSet::new);
        roleSelectableAppIndexes.add(currentSelectedAppIndex);
        session.setAttribute("roleSelectableAppIndexes", roleSelectableAppIndexes);

        // Get currently selected roles from session or use user's existing roles
        List<String> selectedRoles;
        if (editUserAllSelectedRoles.get(currentSelectedAppIndex) != null) {
            selectedRoles = editUserAllSelectedRoles.get(currentSelectedAppIndex);
        } else {
            selectedRoles = userRoles.stream().map(AppRoleDto::getId).collect(Collectors.toList());
        }

        List<AppRoleViewModel> appRoleViewModels = roles.stream()
                .map(appRoleDto -> {
                    AppRoleViewModel viewModel = mapper.map(appRoleDto, AppRoleViewModel.class);
                    viewModel.setSelected(selectedRoles.contains(appRoleDto.getId()));
                    return viewModel;
                }).sorted().toList();
        flagEditableAppRoles(id, appRoleViewModels);

        // Skip the role selection page when the editor cannot select any roles for this app,
        // but the user already has retained (hidden) roles. Store those retained roles so
        // they are included in the check answers and save journey.
        UserProfile editorProfile = loginService.getCurrentProfile(authentication);
        List<String> retainedRoleIds =
                getRetainedRoleIds(id, editorProfile, currentAppId);
        boolean hasSelectableRoles = appRoleViewModels.stream()
                .anyMatch(role -> !role.isHiddenFromSelection());
        if (!hasSelectableRoles && !retainedRoleIds.isEmpty()) {
            editUserAllSelectedRoles.put(currentSelectedAppIndex, retainedRoleIds);
            session.setAttribute("editUserAllSelectedRoles", editUserAllSelectedRoles);
            redirectAttributes.addAttribute("id", id);
            if (currentSelectedAppIndex >= selectedApps.size() - 1) {
                return "redirect:/admin/users/edit/{id}/roles-check-answer";
            }
            redirectAttributes.addAttribute("currentSelectedAppIndex", currentSelectedAppIndex + 1);
            return "redirect:/admin/users/edit/{id}/roles?selectedAppIndex={currentSelectedAppIndex}";
        }

        // Get the current app details
        String finalCurrentAppId = currentAppId;
        AppDto currentApp = userService.getAppByAppId(currentAppId).orElseThrow(() ->
            new IllegalArgumentException("App not found with ID: " + finalCurrentAppId));

        // Check if this is the CCMS app and organize roles by section
        boolean isCcmsApp = (currentApp.getName().contains("CCMS")
                && !currentApp.getName().contains("CCMS case transfer requests"))
                || roles.stream().anyMatch(role -> CcmsRoleGroupsUtil.isCcmsRole(role.getRoleIdentifier()));

        // Apply CCMS filtering before storing in model
        List<AppRoleViewModel> finalRoles = appRoleViewModels;

        if (isCcmsApp) {
            // Filter to only CCMS roles for organization
            List<AppRoleViewModel> ccmsRoles = appRoleViewModels.stream()
                    .filter(role -> CcmsRoleGroupsUtil.isCcmsRole(role.getRoleIdentifier()))
                    .sorted().collect(Collectors.toList());

            Map<String, List<AppRoleViewModel>> organizedRoles;
            Map<String, Boolean> organizedRoleDisplayFlags;

            if (!ccmsRoles.isEmpty()) {
                // Organize CCMS roles by section dynamically
                organizedRoles = CcmsRoleGroupsUtil.organizeCcmsRolesBySection(ccmsRoles);
                organizedRoleDisplayFlags =
                        organizedRoles.entrySet().stream()
                                .collect(Collectors.toMap(
                                        Map.Entry::getKey,
                                        e -> !e.getValue().isEmpty()
                                ));
                // Use filtered CCMS roles for both display and session storage
                finalRoles = ccmsRoles;
            } else {
                // No CCMS roles found - initialize with empty maps to prevent NPE in template
                organizedRoles = new LinkedHashMap<>();
                organizedRoles.put("Provider", new ArrayList<>());
                organizedRoles.put("Chambers", new ArrayList<>());
                organizedRoles.put("Advocate", new ArrayList<>());
                organizedRoles.put("Other", new ArrayList<>());

                organizedRoleDisplayFlags = new HashMap<>();
                organizedRoleDisplayFlags.put("Provider", false);
                organizedRoleDisplayFlags.put("Chambers", false);
                organizedRoleDisplayFlags.put("Advocate", false);
                organizedRoleDisplayFlags.put("Other", false);
            }

            model.addAttribute("ccmsRolesBySection", organizedRoles);
            model.addAttribute("ccmsRoleDisplayFlags", organizedRoleDisplayFlags);
            model.addAttribute("isCcmsApp", true);
        } else {
            model.addAttribute("isCcmsApp", false);
        }

        model.addAttribute("user", user);
        model.addAttribute("roles", finalRoles);
        model.addAttribute("editUserRolesSelectedAppIndex", currentSelectedAppIndex);
        model.addAttribute("editUserRolesCurrentApp", currentApp);
        model.addAttribute("backUrl", getBackButtonUrl(id, session, currentSelectedAppIndex));

        session.setAttribute("editProfileUserRolesModel", model);

        model.addAttribute(ModelAttributes.PAGE_TITLE, "Edit user roles - " + user.getFullName());
        if (errorMessage != null) {
            model.addAttribute("errorMessage", errorMessage);
        }
        return "edit-user-roles";
    }

    /**
     * Returns the ids of the user's roles for the given app that the editor is not allowed to
     * change, and which are therefore retained when the roles are saved. These roles are filtered
     * out of the edit screen entirely, so they are never posted back with the form, but they still
     * count towards the "at least one role" requirement.
     */
    private List<String> getRetainedRoleIds(String userProfileId, UserProfile editorProfile, String appId) {
        return userService.getUserAppRolesByUserId(userProfileId).stream()
                .filter(role -> role.getApp() != null
                        && (appId == null || appId.equals(role.getApp().getId())))
                .filter(role -> !role.getApp().isEnabled()
                        || !roleAssignmentService.canAssignRole(
                                editorProfile.getAppRoles(),
                                List.of(role.getId())))
                .map(AppRoleDto::getId)
                .toList();
    }

    private void flagEditableAppRoles(String userProfileId, List<AppRoleViewModel> editableAppRoles) {
        if (!accessControlService.canAssignAppRoles(userProfileId)) {
            editableAppRoles.stream()
                    .filter(appRole -> !appRole.isSelected())
                    .forEach(appRoleDto -> {
                        appRoleDto.setChangeNotAllowed(true);
                        appRoleDto.setHiddenFromSelection(true);
                    });
        }

        if (!accessControlService.canRemoveAppRoles(userProfileId)) {
            editableAppRoles.stream()
                    .filter(AppRoleViewModel::isSelected)
                    .forEach(appRoleDto -> appRoleDto.setChangeNotAllowed(true));
        }

    }

    /**
     * Update user roles for a specific app.
     *
     * @param id               User ID
     * @param selectedAppIndex Index of the currently selected app
     * @param session          HttpSession to store selected apps and roles
     * @return Redirect view to the user management page or next app roles page
     * @throws IllegalArgumentException If the user ID is invalid or not found
     * @throws IOException              If an error occurs during user role update
     */
    @PostMapping("/users/edit/{id}/roles")
    @PreAuthorize("@accessControlService.canEditUserAppRoleAssignments(#id)")
    public String updateUserRoles(@PathVariable String id,
            @Valid RolesForm rolesForm, BindingResult result,
            @RequestParam int selectedAppIndex,
            HttpSession session, Model model, Authentication authentication) {

        Model modelFromSession = getObjectFromHttpSession(session, "editProfileUserRolesModel", Model.class).orElse(null);
        if (modelFromSession == null) {
            return "redirect:/admin/users/edit/" + UUID.fromString(id) + "/roles?selectedAppIndex=" + selectedAppIndex;
        }
        @SuppressWarnings("unchecked")
        List<AppRoleViewModel> rolesFromSession = (List<AppRoleViewModel>) modelFromSession.getAttribute("roles");
        boolean noRolesAvailable = rolesFromSession == null || rolesFromSession.isEmpty();
        List<String> selectedApps = getListFromHttpSession(session, "selectedApps", String.class)
                .orElseGet(ArrayList::new);
        String currentAppId = selectedApps.size() > selectedAppIndex ? selectedApps.get(selectedAppIndex) : null;
        boolean retainsHiddenRole = false;
        if (result.hasErrors() && !noRolesAvailable) {
            retainsHiddenRole = !getRetainedRoleIds(
                    id,
                    loginService.getCurrentProfile(authentication),
                    currentAppId
            ).isEmpty();
        }
        if (result.hasErrors() && !noRolesAvailable && !retainsHiddenRole) {
            final UserProfileDto user = userService.getUserProfileById(id).orElseThrow();
            log.debug("Validation errors occurred while setting user roles: {}", result.getAllErrors());
            List<AppRoleViewModel> roles = rolesFromSession;
            if (roles != null) {
                List<String> selectedRoleIds = rolesForm.getRoles() != null ? rolesForm.getRoles() : new ArrayList<>();
                roles.forEach(role -> {
                    if (!selectedRoleIds.contains(role.getId())) {
                        role.setSelected(false);
                    }
                });
            }
            model.addAttribute("user", user);
            model.addAttribute("roles", roles);
            model.addAttribute("entraUser", modelFromSession.getAttribute("entraUser"));
            model.addAttribute("editUserRolesSelectedAppIndex", selectedAppIndex);
            model.addAttribute("editUserRolesCurrentApp",
                    modelFromSession.getAttribute("editUserRolesCurrentApp"));

            // Add CCMS attributes if this is a CCMS app
            if (modelFromSession.getAttribute("isCcmsApp") != null) {
                model.addAttribute("isCcmsApp", modelFromSession.getAttribute("isCcmsApp"));
                model.addAttribute("ccmsRolesBySection", modelFromSession.getAttribute("ccmsRolesBySection"));
                model.addAttribute("ccmsRoleDisplayFlags", modelFromSession.getAttribute("ccmsRoleDisplayFlags"));
            }

            model.addAttribute("backUrl", getBackButtonUrl(id, session, selectedAppIndex));

            return "edit-user-roles";
        }

        model.addAttribute("backUrl", getBackButtonUrl(id, session, selectedAppIndex));
        @SuppressWarnings("unchecked")
        Map<Integer, List<String>> allSelectedRolesByPage = (Map<Integer, List<String>>) session
                .getAttribute("editUserAllSelectedRoles");
        if (allSelectedRolesByPage == null) {
            allSelectedRolesByPage = new HashMap<>();
        }
        // Add the roles for the currently selected app to a map for lookup.
        if (rolesForm.getRoles() != null) {
            allSelectedRolesByPage.put(selectedAppIndex, rolesForm.getRoles());
        } else {
            allSelectedRolesByPage.put(selectedAppIndex, new ArrayList<>());
        }
        session.setAttribute("editUserAllSelectedRoles", allSelectedRolesByPage);
        // Ensure passed in ID is a valid UUID to avoid open redirects.
        UUID uuid = UUID.fromString(id);
        if (selectedAppIndex >= selectedApps.size() - 1) {
            return "redirect:/admin/users/edit/" + uuid + "/roles-check-answer";
        } else {
            return "redirect:/admin/users/edit/" + uuid + "/roles?selectedAppIndex=" + (selectedAppIndex + 1);
        }
    }

    @GetMapping("/users/edit/{id}/roles-check-answer")
    @PreAuthorize("@accessControlService.canEditUserAppRoleAssignments(#id)")
    public String editUserRolesCheckAnswer(@PathVariable String id,
            @RequestParam(value = "errorMessage", required = false) String errorMessage,
            Model model, HttpSession session, Authentication authentication) {
        UserProfile editorUserProfile = loginService.getCurrentProfile(authentication);
        UserProfileDto user = userService.getUserProfileById(id).orElseThrow();
        @SuppressWarnings("unchecked")
        Map<Integer, List<String>> editUserAllSelectedRoles = (Map<Integer, List<String>>) session
                .getAttribute("editUserAllSelectedRoles");
        if (editUserAllSelectedRoles == null) {
            return "redirect:/admin/journey-completed";
        }
        UserType userType = user.getUserType();
        List<String> selectedApps = getListFromHttpSession(session, "selectedApps", String.class)
                .orElseGet(ArrayList::new);
        Map<String, AppDto> editableApps = userService.getAppsByUserType(userType).stream()
                .filter(AppDto::isEnabled)
                .filter(app -> roleAssignmentService.canUserAssignRolesForApp(editorUserProfile, app))
                .filter(app -> selectedApps.contains(app.getId()))
                .collect(Collectors.toMap(AppDto::getId, Function.identity()));

        List<UUID> roleIds = editUserAllSelectedRoles.values()
                .stream()
                .flatMap(List::stream)
                .map(UUID::fromString)
                .toList();

        Map<String, Long> totalAssignableRolesForApps = new HashMap<>();
        // Use the target user's firm type when calculating total assignable roles so counts match role display
        FirmType targetUserFirmType = user.getFirm() != null ? user.getFirm().getType() : null;
        for (AppDto app : editableApps.values()) {
            List<AppRoleDto> availableRoles =
                    userService.getAppRolesByAppIdAndUserType(app.getId(), userType, targetUserFirmType);
            List<AppRoleDto> assignableRoles =
                    roleAssignmentService.filterRoles(
                            editorUserProfile.getAppRoles(),
                            availableRoles.stream()
                                    .map(r -> UUID.fromString(r.getId()))
                                    .toList()
                    );
            totalAssignableRolesForApps.put(app.getId(), (long) assignableRoles.size());
        }

        Map<String, AppRoleDto> roles = userService.getRolesByIdIn(roleIds);
        String backUrl = "";
        List<UserRole> selectedAppRoles = new ArrayList<>();
        if (editUserAllSelectedRoles.isEmpty()) {
            backUrl = "/admin/users/edit/" + id + "/apps";
        } else {
            int size = editUserAllSelectedRoles.size();
            backUrl = getBackButtonUrl(id, session, size + 1);
            for (Integer key : editUserAllSelectedRoles.keySet()) {
                String url = "/admin/users/edit/" + id + "/roles?selectedAppIndex=" + key;
                if (Objects.nonNull(editUserAllSelectedRoles.get(key))
                        && !editUserAllSelectedRoles.get(key).isEmpty()) {
                    List<String> selectedRoles = editUserAllSelectedRoles.get(key);
                    for (String selectedRole : selectedRoles) {
                        AppRoleDto role = roles.get(selectedRole);
                        UserRole userRole = new UserRole();
                        userRole.setRoleName(role.getName());
                        userRole.setAppName(role.getApp().getName());
                        userRole.setUrl(url);
                        userRole.setLegacySync(role.isLegacySync());
                        userRole.setAuthzRole(role.isAuthzRole());
                        userRole.setAppIndex(key);
                        Long totalAppRoles = totalAssignableRolesForApps.get(role.getApp().getId());
                        userRole.setTotalAppRoles(totalAppRoles != null ? totalAppRoles : 0);
                        selectedAppRoles.add(userRole);
                    }
                } else {
                    UserRole userRole = new UserRole();
                    if (selectedApps.size() <= key) {
                        userRole.setAppName("Unknown app");
                        String err = "Unknown app selected, please re-select apps";
                        if (Objects.isNull(errorMessage)) {
                            errorMessage = err;
                        } else {
                            errorMessage += " " + err;
                        }
                    } else {
                        userRole.setAppName(editableApps.get(selectedApps.get(key)).getName());
                    }
                    userRole.setRoleName("No Role selected");
                    userRole.setUrl(url);
                    selectedAppRoles.add(userRole);
                }
            }
        }
        if (errorMessage != null) {
            model.addAttribute("errorMessage", errorMessage);
        }
        Map<String, List<UserRole>> selectedAppRolesGrouped = selectedAppRoles.stream()
                .collect(Collectors.groupingBy(UserRole::getAppName));
        model.addAttribute("user", user);
        model.addAttribute("selectedAuthzApps", selectedAppRoles.stream().filter(UserRole::isAuthzRole).map(UserRole::getAppName).collect(Collectors.toSet()));
        model.addAttribute("selectedNonAuthzApps", selectedAppRoles.stream().filter(userRole -> !userRole.isAuthzRole()).map(UserRole::getAppName).collect(Collectors.toSet()));
        model.addAttribute("selectedAppRolesGrouped", selectedAppRolesGrouped);
        model.addAttribute("backUrl", backUrl);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Edit user services - " + user.getFullName());
        return "edit-user-roles-check-answer";
    }

    @PostMapping("/users/edit/{id}/roles-check-answer")
    @PreAuthorize("@accessControlService.canEditUserAppRoleAssignments(#id)")
    public String editUserRolesCheckAnswerSubmit(@PathVariable String id, HttpSession session,
            Authentication authentication) {
        UUID uuid = UUID.fromString(id);

        UserProfile editorUserProfile = loginService.getCurrentProfile(authentication);
        UserProfileDto user = userService.getUserProfileById(id).orElseThrow();
        @SuppressWarnings("unchecked")
        Map<Integer, List<String>> allSelectedRolesByPage = (Map<Integer, List<String>>) session
                .getAttribute("editUserAllSelectedRoles");
        if (allSelectedRolesByPage == null) {
            return "redirect:/admin/journey-completed";
        }
        List<String> allSelectedRoles = allSelectedRolesByPage.values().stream().filter(Objects::nonNull)
                .flatMap(List::stream)
                .toList();
        List<String> nonEditableRoles = getRetainedRoleIds(id, editorUserProfile, null);
        CurrentUserDto currentUserDto = loginService.getCurrentUser(authentication);
        UserProfile editorProfile = loginService.getCurrentProfile(authentication);
        List<UUID> roleUuids = allSelectedRoles.stream().map(UUID::fromString).toList();
        Collection<AppRoleDto> roles = userService.getRolesByIdIn(roleUuids).values();
        if (user.getUserType() == UserType.INTERNAL && roles.stream().anyMatch(AppRoleDto::isLegacySync)
            && !user.getEntraUser().isCcmsEbsUser()) {
            final String ccmsErrorMsg = "This user has not been migrated, so is unable to access CCMS. Remove any CCMS or PUI role before saving.";
            return rolesCheckAnswerErrorRedirect(uuid, ccmsErrorMsg);
        }
        if (roleAssignmentService.canAssignRole(editorProfile.getAppRoles(), allSelectedRoles)) {
            try {
                Map<String, String> updateResult = userService.updateUserRoles(id, allSelectedRoles,
                        nonEditableRoles, currentUserDto.getUserId());
                if (updateResult.get("error") != null) {
                    String errorMessage = updateResult.get("error");
                    return rolesCheckAnswerErrorRedirect(uuid, errorMessage);
                }
                UpdateUserAuditEvent updateUserAuditEvent = new UpdateUserAuditEvent(
                        editorProfile.getId(),
                        currentUserDto,
                        user.getEntraUser(), updateResult.get("diff"),
                        "role");
                eventService.logEvent(updateUserAuditEvent);
                notifyExternalUserRoleChange(user, updateResult.get("diff"), "Service roles");
            } catch (DataIntegrityViolationException e) {
                log.warn("Duplicate role assignment detected for user {} - continuing to confirmation", id);
            } catch (BadRequestException ex) {
                final String errorMessage = "An unexpected error occurred while updating user roles. Please contact support.";
                return rolesCheckAnswerErrorRedirect(uuid, errorMessage);
            } catch (Exception e) {
                log.warn("Error updating user roles for user {}: {}", id, e.getMessage(), e);
                final String errorMessage = "An unexpected error occurred while updating user roles. Please try again later.";
                return rolesCheckAnswerErrorRedirect(uuid, errorMessage);
            }
        }
        // Clear the session
        session.removeAttribute("editUserAllSelectedRoles");
        session.removeAttribute("selectedApps");
        return "redirect:/admin/users/edit/" + uuid + "/confirmation";
    }

    private String getBackButtonUrl(String userProfileId, HttpSession session, int selectedAppIndex) {
        Set<Integer> roleSelectableAppIndexes = getSetFromHttpSession(session, "roleSelectableAppIndexes", Integer.class)
                .orElseGet(TreeSet::new);
        Integer previousAppIndex = roleSelectableAppIndexes.stream()
                .filter(n -> n < selectedAppIndex)
                .max(Integer::compareTo)
                .orElse(-1);

        return previousAppIndex < 0 ? "/admin/users/edit/" + userProfileId + "/apps"
                : "/admin/users/edit/" + userProfileId + "/roles?selectedAppIndex=" + previousAppIndex;
    }

    /**
     * Get user offices for editing
     *
     * @param id    User ID
     * @param model Model to hold user and office data
     * @return View name for editing user offices
     * @throws IllegalArgumentException If the user ID is invalid or not found
     */

    @GetMapping("/users/edit/{id}/offices")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_OFFICE) && @accessControlService.canEditUser(#id)")
    public String editUserOffices(@PathVariable String id, Model model, Authentication authentication, HttpSession session) {
        UserProfileDto user = userService.getUserProfileById(id).orElseThrow();
        session.removeAttribute("editUserOfficesModel");
        // Get user's current offices
        List<OfficeDto> userOffices = userService.getUserOfficesByUserId(id);
        Set<String> userOfficeIds = userOffices.stream()
                .map(office -> office.getId().toString())
                .collect(Collectors.toSet());

        // Get user's available offices by firm
        List<FirmDto> userFirms = firmService.getUserFirmsByUserId(id);
        List<UUID> firmIds = userFirms.stream().map(FirmDto::getId).collect(Collectors.toList());
        List<Office> allOffices = officeService.getOfficesByFirms(firmIds);

        // Check if user has access to all offices or no office
        // Create form object or load from session if exist
        OfficesForm officesForm = getObjectFromHttpSession(session, "officesForm", OfficesForm.class).orElse(null);
        List<String> selectedOffices = new ArrayList<>();
        AllOfficesNoOffice result = new AllOfficesNoOffice(false, false);
        if (officesForm == null) {
            officesForm = new OfficesForm();
            if (userOfficeIds.isEmpty()) {
                if (user.isUnrestrictedOfficeAccess()) {
                    result = new AllOfficesNoOffice(true, false);
                    selectedOffices.add(ALL);
                } else {
                    result = new AllOfficesNoOffice(false, true);
                    selectedOffices.add(NO_OFFICES);
                }
            } else {
                selectedOffices.addAll(userOfficeIds);
            }
            officesForm.setOffices(selectedOffices);
        } else {
            result = verifyAllOffices(Optional.of(officesForm.getOffices()), user, userOffices);
            if (result.hasAllOffices()) {
                selectedOffices.add(ALL);
            } else if (result.hasNoOffices()) {
                selectedOffices.add(NO_OFFICES);
            } else {
                selectedOffices.addAll(officesForm.getOffices());
                userOfficeIds = new HashSet<>(officesForm.getOffices());
            }
        }

        Set<String> finalUserOfficeIds = userOfficeIds;
        final List<OfficeModel> officeData = allOffices.stream()
                .map(office -> new OfficeModel(
                        office.getCode(),
                        office.getAddress() == null ? null :
                                new OfficeModel.Address(office.getAddress().getAddressLine1(),
                                        office.getAddress().getAddressLine2(),
                                        office.getAddress().getAddressLine3(),
                                        office.getAddress().getCity(), office.getAddress().getPostcode()),
                        office.getId().toString(),
                        finalUserOfficeIds.contains(office.getId().toString())))
                .collect(Collectors.toList());
        UserProfile currentUserProfile = loginService.getCurrentProfile(authentication);
        boolean shouldShowNoOffice = shouldShowNoOfficeOption(currentUserProfile, user, session);
        model.addAttribute("user", user);
        model.addAttribute("officesForm", officesForm);
        model.addAttribute("officeData", officeData);
        model.addAttribute("hasAllOffices", result.hasAllOffices());
        model.addAttribute("hasNoOffices", result.hasNoOffices());
        model.addAttribute("shouldShowNoOffice", shouldShowNoOffice);
        // Store the model in session to handle validation errors later
        session.setAttribute("editUserOfficesModel", model);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Edit user offices - " + user.getFullName());
        return "edit-user-offices";
    }

    /**
     * Update user offices
     *
     * @param id          User ID
     * @param officesForm Offices form with selected office IDs
     * @param result      Binding result for validation errors
     * @param model       Model for the view
     * @param session     HttpSession to store office data
     * @return Redirect to user management page
     * @throws IOException If an error occurs during user office update
     */
    @PostMapping("/users/edit/{id}/offices")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_OFFICE) && @accessControlService.canEditUser(#id)")
    public String updateUserOffices(@PathVariable String id,
            @Valid OfficesForm officesForm, BindingResult result,
            Model model, HttpSession session) {
        if (result.hasErrors()) {
            log.debug("Validation errors occurred while updating user offices: {}", result.getAllErrors());
            // If there are validation errors, return to the edit user offices page with
            // errors
            Model modelFromSession = getObjectFromHttpSession(session, "editUserOfficesModel", Model.class).orElse(null);
            if (modelFromSession == null) {
                return "redirect:/admin/users/edit/" + UUID.fromString(id) + "/offices";
            }
            @SuppressWarnings("unchecked")
            List<OfficeModel> officeData = (List<OfficeModel>) modelFromSession.getAttribute("officeData");

            // make sure selected offices are not selected if validation errors occur
            if (officeData != null) {
                List<String> selectedOfficeIds = officesForm.getOffices() != null ? officesForm.getOffices()
                        : new ArrayList<>();
                officeData.forEach(office -> {
                    if (!selectedOfficeIds.contains(office.getId())) {
                        office.setSelected(false);
                    }
                });
            }

            model.addAttribute("user", modelFromSession.getAttribute("user"));
            model.addAttribute("officeData", modelFromSession.getAttribute("officeData"));
            model.addAttribute("shouldShowNoOffice", modelFromSession.getAttribute("shouldShowNoOffice"));

            return "edit-user-offices";
        }
        session.setAttribute("officesForm", officesForm);
        return "redirect:/admin/users/edit/" + UUID.fromString(id) + "/offices-check-answer";
    }

    @GetMapping("/users/edit/{id}/offices-check-answer")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_OFFICE) && @accessControlService.canEditUser(#id)")
    public String updateUserOfficesCheck(@PathVariable String id,
            Model model, HttpSession session) {
        OfficesForm officesForm = getObjectFromHttpSession(session, "officesForm", OfficesForm.class).orElse(null);
        if (officesForm == null) {
            return "redirect:/admin/journey-completed";
        }
        // Update user offices
        List<String> selectedOffices = officesForm.getOffices() != null ? officesForm.getOffices() : new ArrayList<>();
        List<OfficeModel> selectOfficesDisplay = new ArrayList<>();
        if (!(selectedOffices.contains(ALL) || selectedOffices.contains(NO_OFFICES))) {
            Model modelFromSession = getObjectFromHttpSession(session, "editUserOfficesModel", Model.class).orElse(null);
            if (modelFromSession != null) {
                @SuppressWarnings("unchecked")
                List<OfficeModel> officeData = (List<OfficeModel>) modelFromSession.getAttribute("officeData");
                if (officeData != null) {
                    List<String> selectedOfficeIds = officesForm.getOffices() != null ? officesForm.getOffices()
                            : new ArrayList<>();
                    for (OfficeModel office : officeData) {
                        if (selectedOfficeIds.contains(office.getId())) {
                            selectOfficesDisplay.add(office);
                        }
                    }
                }
            }
        }
        Model modelFromSession = getObjectFromHttpSession(session, "editUserOfficesModel", Model.class).orElse(null);
        if (modelFromSession == null) {
            return "redirect:/admin/users/edit/" + UUID.fromString(id) + "/offices";
        }
        Comparator<String> cityOrder = Comparator
                .comparing((String city) -> city.equals("Other cities"))
                .thenComparing(Comparator.naturalOrder());
        Map<String, List<OfficeModel>> officesByCity = selectOfficesDisplay.stream()
                .collect(Collectors.groupingBy(
                        office -> office.getAddress() != null && office.getAddress().getCity() != null
                                ? office.getAddress().getCity()
                                : "Other cities",
                        Collectors.toList()
                ))
                .entrySet().stream()
                .sorted(Map.Entry.comparingByKey(cityOrder))
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));
        model.addAttribute("userOffices", selectOfficesDisplay);
        model.addAttribute("officesByCity", officesByCity);
        model.addAttribute("user", modelFromSession.getAttribute("user"));
        model.addAttribute("hasAllOffices", selectedOffices.getFirst().equals(ALL));
        model.addAttribute("hasNoOffices", selectedOffices.getFirst().equals(NO_OFFICES));
        return "edit-user-offices-check-answer";
    }

    @PostMapping("/users/edit/{id}/offices-check-answer")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_OFFICE) && @accessControlService.canEditUser(#id)")
    public String updateUserOfficesSubmit(@PathVariable String id,
            Authentication authentication,
            HttpSession session) throws IOException {
        OfficesForm officesForm = getObjectFromHttpSession(session, "officesForm", OfficesForm.class).orElse(null);
        if (officesForm == null) {
            return "redirect:/admin/journey-completed";
        }
        // Update user offices
        UserProfileDto userProfileDto = userService.getUserProfileById(id).orElseThrow();
        List<String> selectedOffices = officesForm.getOffices() != null ? officesForm.getOffices() : new ArrayList<>();

        String changed = userService.updateUserOffices(id, selectedOffices);
        CurrentUserDto currentUserDto = loginService.getCurrentUser(authentication);
        UpdateUserAuditEvent updateUserAuditEvent = new UpdateUserAuditEvent(
                userProfileDto.getId(),
                currentUserDto,
                userProfileDto.getEntraUser(),
                changed, "office");
        eventService.logEvent(updateUserAuditEvent);
        notifyExternalUserRoleChange(userProfileDto, changed, "Offices");
        // Clear the session model
        session.removeAttribute("editUserOfficesModel");
        session.removeAttribute("officesForm");
        return "redirect:/admin/users/edit/" + UUID.fromString(id) + "/confirmation";
    }

    /**
     * Update user detail Flow - Show confirmation page
     */
    @GetMapping("/users/edit/{id}/confirmation")
    @PreAuthorize("@accessControlService.canAssignAppRoles(#id) "
            + "|| @accessControlService.canRemoveAppRoles(#id) "
            + "|| @accessControlService.canEditUser(#id)")
    public String editUserConfirmation(@PathVariable String id, Model model) {
        UserProfileDto user = userService.getUserProfileById(id).orElseThrow();
        model.addAttribute("user", user);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "User updated - " + user.getFullName());
        return "edit-user-confirmation";
    }

    @GetMapping("/users/edit/{id}/cancel/confirmation")
    public String confirmCancelEditUserApps(@PathVariable String id, Model model) {
        UserProfileDto user = userService.getUserProfileById(id).orElseThrow();
        model.addAttribute("user", user);
        return "cancel-edit-user-confirmation";
    }

    @GetMapping("/users/edit/{id}/cancel/offices/confirmation")
    public String confirmCancelEditUserOffices(@PathVariable String id, Model model) {
        UserProfileDto user = userService.getUserProfileById(id).orElseThrow();
        model.addAttribute("user", user);
        return "cancel-edit-user-firm-confirmation";
    }

    @GetMapping("/users/edit/{id}/cancel")
    public String cancelUserEdit(@PathVariable String id, HttpSession session) {
        // Clear all edit-related session attributes
        // Edit User Details Form
        session.removeAttribute("user");
        session.removeAttribute("editUserDetailsForm");
        session.removeAttribute("apiEditUserDetails");

        // Edit User Apps/Roles Form
        session.removeAttribute("selectedApps");
        session.removeAttribute("editUserAllSelectedRoles");

        // Edit User Apps Form

        // Edit User Offices Form
        session.removeAttribute("editUserOfficesModel");
        session.removeAttribute("officesForm");

        // Convert to Multi-Firm Form
        session.removeAttribute("convertToMultiFirmForm");

        // Clear any success messages
        session.removeAttribute("successMessage");

        // Remove app indexes with multiple roles
        session.removeAttribute("roleSelectableAppIndexes");
        return "redirect:/admin/users/manage/" + UUID.fromString(id);
    }

    /**
     * Convert to Multi-Firm Flow - Show conversion form
     */
    @GetMapping("/users/edit/{id}/convert-to-multi-firm")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_EXTERNAL_USER)"
            + "&& @accessControlService.canEditUser(#id)"
            + "&& @accessControlService.authenticatedUserIsInternal()"
            + "&& @accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).CONVERT_USER_TO_MULTI_FIRM)")
    public String convertToMultiFirm(@PathVariable String id, ConvertToMultiFirmForm convertToMultiFirmForm,
            Model model, HttpSession session, RedirectAttributes redirectAttributes) {

        UserProfileDto user = userService.getUserProfileById(id).orElseThrow();

        // Check if user is not external
        if (user.getUserType() != UserType.EXTERNAL) {
            log.warn("Attempt to convert internal user {} to multi-firm", id);
            throw new RuntimeException("Only external users can be converted to multi-firm users");
        }

        // Check if already multi-firm
        if (user.getEntraUser().isMultiFirmUser()) {
            log.warn("Attempt to convert user {} who is already multi-firm", id);
            redirectAttributes.addFlashAttribute("errorMessage", "This user is already a multi-firm user");
            return "redirect:/admin/users/manage/" + UUID.fromString(id);
        }

        boolean userHasActiveReactivationRequest = !user.getEntraUser().isEnabled()
                && userReactivationRequestService.hasOpenReactivationRequest(UUID.fromString(user.getEntraUser().getId()));
        if (userHasActiveReactivationRequest) {
            log.warn("Attempt to convert user {} with active reactivation request to multi-firm", id);
            redirectAttributes.addFlashAttribute("errorMessage",
                    "This user is deactivated. There is an open reactivation request. "
                            + "The request must be closed before try convert the user to multi-firm user.");
            return "redirect:/admin/users/manage/" + UUID.fromString(id);
        }


        // Pre-populate form from session if it exists
        ConvertToMultiFirmForm sessionForm = getObjectFromHttpSession(session, "convertToMultiFirmForm", ConvertToMultiFirmForm.class).orElse(null);
        if (sessionForm != null) {
            convertToMultiFirmForm.setConvertToMultiFirm(sessionForm.isConvertToMultiFirm());
        }

        model.addAttribute("convertToMultiFirmForm", convertToMultiFirmForm);
        model.addAttribute("user", user);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Convert to multi-firm user - " + user.getFullName());
        return "convert-to-multi-firm/index";
    }

    @PostMapping("/users/edit/{id}/convert-to-multi-firm")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_EXTERNAL_USER)"
            + " && @accessControlService.canEditUser(#id)"
            + " && @accessControlService.authenticatedUserIsInternal()"
            + " && @accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).CONVERT_USER_TO_MULTI_FIRM)")
    public String convertToMultiFirmPost(@PathVariable String id,
            @Valid ConvertToMultiFirmForm convertToMultiFirmForm,
            BindingResult result,
            HttpSession session,
            Authentication authentication,
            RedirectAttributes redirectAttributes,
            Model model) {

        UserProfileDto user = userService.getUserProfileById(id).orElseThrow();

        // Check if user is not external
        if (user.getUserType() != UserType.EXTERNAL) {
            log.warn("Attempt to convert internal user {} to multi-firm", id);
            throw new RuntimeException("Only external users can be converted to multi-firm users");
        }

        // Check if already multi-firm
        if (user.getEntraUser().isMultiFirmUser()) {
            log.warn("Attempt to convert user {} to multi-firm with active reactivation request", id);
            redirectAttributes.addFlashAttribute("errorMessage", "This user is already a multi-firm user");
            return "redirect:/admin/users/manage/" + UUID.fromString(id);
        }

        if (result.hasErrors()) {
            log.debug("Validation errors occurred while converting user to multi-firm: {}", result.getAllErrors());
            model.addAttribute("convertToMultiFirmForm", convertToMultiFirmForm);
            model.addAttribute("user", user);
            model.addAttribute(ModelAttributes.PAGE_TITLE, "Convert to multi-firm user - " + user.getFullName());
            return "convert-to-multi-firm/index";
        }

        // If user chose not to convert, redirect back to manage user page
        if (Boolean.FALSE.equals(convertToMultiFirmForm.isConvertToMultiFirm())) {
            return "redirect:/admin/users/manage/" + UUID.fromString(id);
        }

        // User chose "Yes" - perform the conversion
        try {
            // Convert the user to multi-firm
            userService.convertToMultiFirmUser(user.getEntraUser().getId());

            // Create audit event
            CurrentUserDto currentUserDto = loginService.getCurrentUser(authentication);
            EntraUserDto entraUserDto = mapper.map(user.getEntraUser(), EntraUserDto.class);
            ConvertToMultiFirmAuditEvent auditEvent = new ConvertToMultiFirmAuditEvent(currentUserDto, entraUserDto, id);
            eventService.logEvent(auditEvent);

            log.info("Successfully converted user {} to multi-firm status", id);

            // Add success message
            redirectAttributes.addFlashAttribute("successMessage",
                    "User has been successfully converted to a multi-firm user");

            // Redirect to manage user page
            return "redirect:/admin/users/manage/" + UUID.fromString(id);

        } catch (Exception e) {
            log.error("Failed to convert user {} to multi-firm: {}", id, e.getMessage(), e);
            model.addAttribute("errorMessage", "Failed to convert user to multi-firm: " + e.getMessage());
            model.addAttribute("convertToMultiFirmForm", convertToMultiFirmForm);
            model.addAttribute("user", user);
            return "convert-to-multi-firm/index";
        }
    }

    /**
     * Grant access to a user by updating their profile status to COMPLETE
     */
    @PostMapping("/users/manage/{id}/grant-access")
    @PreAuthorize("@accessControlService.canGrantUserAccess(#id)")
    public String grantUserAccess(@PathVariable String id) {
        return "redirect:/admin/users/grant-access/" + UUID.fromString(id) + "/apps";
    }

    /**
     * Grant Access Flow - Retrieves available apps for user and their currently
     * assigned apps.
     */
    @GetMapping("/users/grant-access/{id}/apps")
    @PreAuthorize("@accessControlService.canGrantUserAccess(#id)")
    public String grantAccessEditUserApps(@PathVariable String id, ApplicationsForm applicationsForm, Model model,
            RedirectAttributes redirectAttributes, HttpSession session, Authentication authentication) {
        UserProfile editorUserProfile = loginService.getCurrentProfile(authentication);
        UserProfileDto user = userService.getUserProfileById(id).orElseThrow();
        UserType userType = user.getUserType();

        if ((userType == UserType.EXTERNAL && !accessControlService.canAssignExternalAppRoles(id))
                || (userType == UserType.INTERNAL && !accessControlService.canAssignInternalAppRoles(id))) {
            log.warn("User {} does not have permission to grant access to {}", editorUserProfile.getId(), id);
            redirectAttributes.addFlashAttribute("errorMessage",
                    "You do not have sufficient permissions to grant access to the user");
            return "redirect:/admin/users/manage/" + UUID.fromString(id);
        }

        Set<AppDto> userAssignedApps = userService.getUserAppsByUserId(id);
        List<AppDto> availableApps = userService.getAppsByUserType(userType);

        List<AppDto> editableApps = availableApps.stream()
                .filter(AppDto::isEnabled)
                .filter(app -> roleAssignmentService.canUserAssignRolesForApp(editorUserProfile, app))
                .sorted()
                .toList();

        Optional<List<String>> selectedApps = getListFromHttpSession(session, "grantAccessSelectedApps", String.class);
        if (selectedApps.isPresent()) {
            editableApps.forEach(app -> app.setSelected(selectedApps.get().contains(app.getId())));
        } else {
            editableApps.forEach(app -> {
                app.setSelected(userAssignedApps.stream()
                        .anyMatch(userApp -> userApp.getId().equals(app.getId())));
            });
        }

        session.removeAttribute("roleSelectableAppIndexes");
        model.addAttribute("user", user);
        model.addAttribute("apps", editableApps);
        model.addAttribute("groupedApps", appService.buildGroupedApps(editableApps));

        // Clear role selections
        session.removeAttribute("grantAccessUserRolesModel");
        session.removeAttribute("nonEditableRoles");

        // Store the model in session to handle validation errors later
        session.setAttribute("grantAccessUserAppsModel", model);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Grant access - Select services - " + user.getFullName());
        return "grant-access-user-apps";
    }

    @PostMapping("/users/grant-access/{id}/apps")
    @PreAuthorize("@accessControlService.canGrantUserAccess(#id)")
    public String grantAccessSetSelectedApps(@PathVariable String id,
            @Valid ApplicationsForm applicationsForm, BindingResult result,
            Authentication authentication,
            Model model, HttpSession session) {
        if (result.hasErrors()) {
            log.debug("Validation errors occurred while selecting apps: {}", result.getAllErrors());
            // If there are validation errors, return to the apps page with errors
            Model modelFromSession = getObjectFromHttpSession(session, "grantAccessUserAppsModel", Model.class).orElse(null);
            if (modelFromSession == null) {
                // If no model in session, redirect to apps page to repopulate
                return "redirect:/admin/users/grant-access/" + UUID.fromString(id) + "/apps";
            }
            // unchecked all the apps
            List<AppDto> apps = (List<AppDto>) modelFromSession.getAttribute("apps");
            if (apps != null) {
                apps.forEach(app -> app.setSelected(false));
            }
            model.addAttribute("user", modelFromSession.getAttribute("user"));
            model.addAttribute("apps", apps);
            model.addAttribute("groupedApps", appService.buildGroupedApps(apps != null ? apps : List.of()));
            return "grant-access-user-apps";
        }

        UserProfile currentUserProfile = loginService.getCurrentProfile(authentication);

        List<String> unsortedApps = applicationsForm.getApps() != null ? applicationsForm.getApps() : new ArrayList<>();

        List<String> selectedApps = unsortedApps.stream()
                .map(appId -> userService.getAppByAppId(appId).orElse(null))
                .filter(Objects::nonNull)
                .sorted()
                .map(AppDto::getId)
                .collect(Collectors.toList());

        session.setAttribute("grantAccessSelectedApps", selectedApps);
        List<String> nonEditableRoles = userService.getUserAppRolesByUserId(id).stream()
                .filter(role -> !role.getApp().isEnabled()
                        || !roleAssignmentService.canAssignRole(currentUserProfile.getAppRoles(), List.of(role.getId())))
                .map(AppRoleDto::getId)
                .toList();
        session.setAttribute("nonEditableRoles", nonEditableRoles);
        session.setAttribute("grantAccessSelectedApps", selectedApps);

        // Clear the grantAccessUserAppsModel from session to avoid stale data
        session.removeAttribute("grantAccessUserAppsModel");

        // Ensure passed in ID is a valid UUID to avoid open redirects.
        UUID uuid = UUID.fromString(id);
        return "redirect:/admin/users/grant-access/" + uuid + "/roles";
    }

    /**
     * Grant Access Flow - Retrieves available roles for user and their currently
     * assigned roles.
     */
    @GetMapping("/users/grant-access/{id}/roles")
    @PreAuthorize("@accessControlService.canGrantUserAccess(#id)")
    public String grantAccessEditUserRoles(@PathVariable String id,
            @RequestParam(defaultValue = "0") Integer selectedAppIndex,
            RolesForm rolesForm,
            Authentication authentication,
            Model model, HttpSession session,
            RedirectAttributes redirectAttributes) {
        UserProfile editorUserProfile = loginService.getCurrentProfile(authentication);
        final UserProfileDto user = userService.getUserProfileById(id).orElseThrow();
        Optional<List<String>> selectedAppsOptional = getListFromHttpSession(session, "grantAccessSelectedApps",
                String.class);
        UserType userType = user.getUserType();

        if ((userType == UserType.EXTERNAL && !accessControlService.canAssignExternalAppRoles(id))
                || (userType == UserType.INTERNAL && !accessControlService.canAssignInternalAppRoles(id))) {
            log.warn("User {} does not have permission to grant access to {}", editorUserProfile.getId(), id);
            redirectAttributes.addFlashAttribute("errorMessage",
                    "You do not have sufficient permissions to grant access to the user");
            return "redirect:/admin/users/manage/" + UUID.fromString(id);
        }

        if (selectedAppsOptional.isEmpty() || selectedAppsOptional.get().isEmpty()) {
            log.warn("No apps to assign while granting access to user {}. Redirecting to app selection.", id);
            redirectAttributes.addFlashAttribute("errorMessage", "You must select an app for assignment.");
            return "redirect:/admin/users/grant-access/" + UUID.fromString(id) + "/apps";
        }

        List<String> selectedApps = selectedAppsOptional.get();

        int currentSelectedAppIndex = selectedAppIndex != null ? selectedAppIndex : 0;

        // Ensure the index is within bounds
        if (currentSelectedAppIndex >= selectedApps.size()) {
            currentSelectedAppIndex = 0;
        }

        @SuppressWarnings("unchecked")
        Map<Integer, List<String>> allSelectedRolesByPage =
                (Map<Integer, List<String>>) getObjectFromHttpSession(session, "grantAccessAllSelectedRoles", Map.class)
                        .orElse(new HashMap<>());
        List<AppRoleDto> roles = List.of();

        while (currentSelectedAppIndex < selectedApps.size()) {

            FirmType userFirmType = user.getFirm() != null ? user.getFirm().getType() : null;
            roles = userService.getAppRolesByAppIdAndUserType(selectedApps.get(currentSelectedAppIndex),
                    user.getUserType(), userFirmType);
            roles = roleAssignmentService.filterRoles(editorUserProfile.getAppRoles(),
                    roles.stream().map(role -> UUID.fromString(role.getId())).toList());

            // Skip role selection if there is only one selectable role
            if (roles.size() != 1) {
                break;
            }

            allSelectedRolesByPage.put(currentSelectedAppIndex, roles.stream().map(AppRoleDto::getId).toList());
            session.setAttribute("grantAccessAllSelectedRoles", allSelectedRolesByPage);

            Set<String> allSelectedRoles = allSelectedRolesByPage.values().stream().filter(Objects::nonNull)
                    .flatMap(List::stream)
                    .collect(Collectors.toSet());
            List<String> nonEditableRoles = userService.getUserAppRolesByUserId(id).stream()
                    .filter(role -> !role.getApp().isEnabled()
                            || !roleAssignmentService.canUserAssignRolesForApp(editorUserProfile, role.getApp()))
                    .map(AppRoleDto::getId)
                    .toList();
            session.setAttribute("grantAccessAllSelectedRoles", allSelectedRolesByPage);
            session.setAttribute("allSelectedRoles", allSelectedRoles);
            session.setAttribute("nonEditableRoles", nonEditableRoles);
            currentSelectedAppIndex++;
            if (currentSelectedAppIndex >= selectedApps.size()) {
                return "redirect:/admin/users/grant-access/" + UUID.fromString(id) + "/offices";
            }

        }

        // Store the app indexes for which roles can be selected, to guide back button
        Set<Integer> roleSelectableAppIndexes = getSetFromHttpSession(session, "roleSelectableAppIndexes", Integer.class)
                .orElseGet(TreeSet::new);
        roleSelectableAppIndexes.add(currentSelectedAppIndex);
        session.setAttribute("roleSelectableAppIndexes", roleSelectableAppIndexes);

        //===========================================
        List<AppRoleDto> userRoles = userService.getUserAppRolesByUserId(id);
        AppDto currentApp = userService.getAppByAppId(selectedApps.get(currentSelectedAppIndex)).orElseThrow();
        // Get currently selected roles from session or use user's existing roles
        Set<String> selectedRoles = getSetFromHttpSession(session, "allSelectedRoles", String.class)
                .orElseGet(() -> userRoles.stream().map(AppRoleDto::getId).collect(Collectors.toSet()));

        List<AppRoleViewModel> appRoleViewModels = roles.stream()
                .map(appRoleDto -> {
                    AppRoleViewModel viewModel = mapper.map(appRoleDto, AppRoleViewModel.class);
                    viewModel.setSelected(selectedRoles.contains(appRoleDto.getId()));
                    return viewModel;
                }).sorted().toList();

        // Check if this is the CCMS app and organize roles by section
        boolean isCcmsApp = (currentApp.getName().contains("CCMS")
                && !currentApp.getName().contains("CCMS case transfer requests"))
                || roles.stream().anyMatch(role -> CcmsRoleGroupsUtil.isCcmsRole(role.getRoleIdentifier()));

        // Apply CCMS filtering before storing in model/session
        List<AppRoleViewModel> finalRoles = appRoleViewModels;

        if (isCcmsApp) {
            // Filter to only CCMS roles for organization
            List<AppRoleViewModel> ccmsRoles = appRoleViewModels.stream()
                    .filter(role -> CcmsRoleGroupsUtil.isCcmsRole(role.getRoleIdentifier()))
                    .sorted().collect(Collectors.toList());

            Map<String, List<AppRoleViewModel>> organizedRoles;
            Map<String, Boolean> organizedRoleDisplayFlags;

            if (!ccmsRoles.isEmpty()) {
                organizedRoles = CcmsRoleGroupsUtil.organizeCcmsRolesBySection(ccmsRoles);
                organizedRoleDisplayFlags =
                        organizedRoles.entrySet().stream()
                                .collect(Collectors.toMap(
                                        Map.Entry::getKey,
                                        e -> !e.getValue().isEmpty()
                                ));
                // Use filtered CCMS roles for both display and session storage
                finalRoles = ccmsRoles;
            } else {
                // No CCMS roles found - initialize with empty maps to prevent NPE in template
                organizedRoles = new LinkedHashMap<>();
                organizedRoles.put("Provider", new ArrayList<>());
                organizedRoles.put("Chambers", new ArrayList<>());
                organizedRoles.put("Advocate", new ArrayList<>());
                organizedRoles.put("Other", new ArrayList<>());

                organizedRoleDisplayFlags = new HashMap<>();
                organizedRoleDisplayFlags.put("Provider", false);
                organizedRoleDisplayFlags.put("Chambers", false);
                organizedRoleDisplayFlags.put("Advocate", false);
                organizedRoleDisplayFlags.put("Other", false);
            }

            model.addAttribute("ccmsRolesBySection", organizedRoles);
            model.addAttribute("ccmsRoleDisplayFlags", organizedRoleDisplayFlags);
            model.addAttribute("isCcmsApp", true);
        } else {
            model.addAttribute("isCcmsApp", false);
        }

        model.addAttribute("user", user);
        model.addAttribute("roles", finalRoles);
        model.addAttribute("grantAccessSelectedAppIndex", currentSelectedAppIndex);
        model.addAttribute("grantAccessCurrentApp", currentApp);

        // Store the model in session to handle validation errors later and track
        // currently selected app.
        session.setAttribute("grantAccessUserRolesModel", model);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Grant access - Select roles - " + user.getFullName());
        return "grant-access-user-roles";
    }

    /**
     * Grant Access Flow - Update user roles for a specific app.
     */
    @PostMapping("/users/grant-access/{id}/roles")
    @PreAuthorize("@accessControlService.canGrantUserAccess(#id)")
    public String grantAccessUpdateUserRoles(@PathVariable String id,
            @Valid RolesForm rolesForm, BindingResult result,
            @RequestParam int selectedAppIndex,
            Authentication authentication,
            Model model, HttpSession session) {
        Model modelFromSession = getObjectFromHttpSession(session, "grantAccessUserRolesModel", Model.class).orElse(null);
        if (modelFromSession == null) {
            return "redirect:/admin/users/grant-access/" + UUID.fromString(id) + "/roles";
        }
        if (result.hasErrors()) {
            log.debug("Validation errors occurred while setting user roles: {}", result.getAllErrors());
            // If there are validation errors, return to the roles page with errors
            @SuppressWarnings("unchecked")
            List<AppRoleViewModel> roles = (List<AppRoleViewModel>) modelFromSession.getAttribute("roles");
            if (roles != null) {
                List<String> selectedRoleIds = rolesForm.getRoles() != null ? rolesForm.getRoles() : new ArrayList<>();
                roles.forEach(role -> {
                    if (!selectedRoleIds.contains(role.getId())) {
                        role.setSelected(false);
                    }
                });
            }
            model.addAttribute("roles", roles);
            model.addAttribute("user", modelFromSession.getAttribute("user"));
            model.addAttribute("grantAccessSelectedAppIndex",
                    modelFromSession.getAttribute("grantAccessSelectedAppIndex"));
            model.addAttribute("grantAccessCurrentApp", modelFromSession.getAttribute("grantAccessCurrentApp"));

            if (modelFromSession.getAttribute("isCcmsApp") != null) {
                model.addAttribute("isCcmsApp", modelFromSession.getAttribute("isCcmsApp"));
                model.addAttribute("ccmsRolesBySection", modelFromSession.getAttribute("ccmsRolesBySection"));
                model.addAttribute("ccmsRoleDisplayFlags", modelFromSession.getAttribute("ccmsRoleDisplayFlags"));
            }

            return "grant-access-user-roles";
        }

        UserProfileDto user = userService.getUserProfileById(id).orElse(null);
        List<String> selectedApps = getListFromHttpSession(session, "grantAccessSelectedApps", String.class)
                .orElseGet(ArrayList::new);
        @SuppressWarnings("unchecked")
        Map<Integer, List<String>> allSelectedRolesByPage = (Map<Integer, List<String>>) session
                .getAttribute("grantAccessAllSelectedRoles");
        if (allSelectedRolesByPage == null) {
            allSelectedRolesByPage = new HashMap<>();
        }
        // Add the roles for the currently selected app to a map for lookup.
        allSelectedRolesByPage.put(selectedAppIndex, rolesForm.getRoles());
        if (selectedAppIndex >= selectedApps.size() - 1) {
            UserProfile currentUserProfile = loginService.getCurrentProfile(authentication);
            // Flatten the map to a single list of all selected roles across all pages.
            Set<String> allSelectedRoles = allSelectedRolesByPage.values().stream().filter(Objects::nonNull)
                    .flatMap(List::stream)
                    .collect(Collectors.toSet());
            List<String> nonEditableRoles = userService.getUserAppRolesByUserId(id).stream()
                    .filter(role -> !role.getApp().isEnabled()
                            || !roleAssignmentService.canUserAssignRolesForApp(currentUserProfile, role.getApp()))
                    .map(AppRoleDto::getId)
                    .toList();
            session.setAttribute("allSelectedRoles", allSelectedRoles);
            session.setAttribute("nonEditableRoles", nonEditableRoles);

            return "redirect:/admin/users/grant-access/" + UUID.fromString(id) + "/offices";
        } else {
            modelFromSession.addAttribute("grantAccessSelectedAppIndex", selectedAppIndex + 1);
            session.setAttribute("grantAccessAllSelectedRoles", allSelectedRolesByPage);
            session.setAttribute("grantAccessUserRolesModel", modelFromSession);
            // Ensure passed in ID is a valid UUID to avoid open redirects.
            UUID uuid = UUID.fromString(id);
            return "redirect:/admin/users/grant-access/" + uuid + "/roles?selectedAppIndex=" + (selectedAppIndex + 1);
        }
    }

    /**
     * Grant Access Flow - Get user offices for editing
     */
    @GetMapping("/users/grant-access/{id}/offices")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_OFFICE)"
            + " && @accessControlService.canGrantUserAccess(#id)")
    public String grantAccessEditUserOffices(@PathVariable String id, Model model, Authentication authentication, HttpSession session) {
        Optional<List<String>> selectedOfficesOptional = getListFromHttpSession(session, "selectedOffices", String.class);
        List<OfficeDto> userOffices = List.of();

        if (selectedOfficesOptional.isEmpty()) {
            userOffices = userService.getUserOfficesByUserId(id);
        } else {
            List<String> selectedOffices = selectedOfficesOptional.get();
            if (!selectedOffices.isEmpty()
                    && !(selectedOffices.contains(ALL) || selectedOffices.contains(NO_OFFICES))) {
                userOffices = officeService.getOfficesByIds(selectedOfficesOptional.get());
            }
        }
        // Get user's current offices
        Set<String> userOfficeIds = userOffices.stream()
                .map(office -> office.getId().toString())
                .collect(Collectors.toSet());

        // Get user's available offices by firm
        List<FirmDto> userFirms = firmService.getUserFirmsByUserId(id);
        List<UUID> firmIds = userFirms.stream().map(FirmDto::getId).collect(Collectors.toList());
        List<Office> allOffices = officeService.getOfficesByFirms(firmIds);

        // Check if user has access to all offices
        UserProfileDto user = userService.getUserProfileById(id).orElseThrow();

        final List<OfficeModel> officeData = allOffices.stream()
                .map(office -> new OfficeModel(
                        office.getCode(),
                        office.getAddress() == null ? null :
                                OfficeModel.Address.builder().addressLine1(office.getAddress().getAddressLine1())
                                        .addressLine2(office.getAddress().getAddressLine2())
                                        .addressLine3(office.getAddress().getAddressLine3())
                                        .city(office.getAddress().getCity())
                                        .postcode(office.getAddress().getPostcode()).build(),
                        office.getId().toString(),
                        userOfficeIds.contains(office.getId().toString())))
                .collect(Collectors.toList());

        // Create form object
        OfficesForm officesForm = new OfficesForm();
        List<String> selectedOffices = new ArrayList<>();

        AllOfficesNoOffice result = verifyAllOffices(selectedOfficesOptional, user, userOffices);
        if (result.hasAllOffices()) {
            selectedOffices.add(ALL);
        } else if (result.hasNoOffices()) {
            selectedOffices.add(NO_OFFICES);
        } else {
            selectedOffices.addAll(userOfficeIds);
        }

        officesForm.setOffices(selectedOffices);
        UserProfile currentUserProfile = loginService.getCurrentProfile(authentication);

        boolean shouldShowNoOffice = shouldShowNoOfficeOption(currentUserProfile, user, session);

        model.addAttribute("user", user);
        model.addAttribute("officesForm", officesForm);
        model.addAttribute("officeData", officeData);
        model.addAttribute("hasAllOffices", result.hasAllOffices());
        model.addAttribute("hasNoOffices", result.hasNoOffices());
        model.addAttribute("shouldShowNoOffice", shouldShowNoOffice);
        // Store the model in session to handle validation errors later
        session.setAttribute("grantAccessUserOfficesModel", model);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Grant access - Select offices - " + user.getFullName());
        return "grant-access-user-offices";
    }

    private boolean shouldShowNoOfficeOption(UserProfile currentUserProfile, UserProfileDto selectedUser, HttpSession session) {
        if (selectedUser.getEntraUser().isMultiFirmUser()) {
            return false;
        }
        boolean shouldShowNoOffice = false;
        boolean isProvideAdmin = false;
        boolean isAdminRoles = RolesUtils.isCurrentProfileExternalUserAdmin(currentUserProfile)
                || RolesUtils.isCurrentProfileGlobalAdmin(currentUserProfile);
        if (isAdminRoles) {
            // When the user is still pending, we need to use the option they previously selected on the role screen
            if (selectedUser.getUserProfileStatus().equals(UserProfileStatus.PENDING)) {
                Optional<Set<String>> allSelectedRoles = getSetFromHttpSession(session, "allSelectedRoles", String.class);
                List<AppRoleDto> userAppRoles = appRoleService.getByIds(allSelectedRoles.get());
                isProvideAdmin = RolesUtils.isProvideAdmin(userAppRoles);
            } else {
                isProvideAdmin = RolesUtils.isProvideAdmin(selectedUser.getAppRoles());
            }

            if (!isProvideAdmin) {
                shouldShowNoOffice = true;
            }
        }
        return shouldShowNoOffice;
    }

    private static AllOfficesNoOffice verifyAllOffices(Optional<List<String>> selectedOfficesOptional, UserProfileDto user, List<OfficeDto> userOffices) {
        boolean hasNoOffices;
        boolean hasAllOffices;
        if (selectedOfficesOptional.isEmpty()) {
            hasAllOffices = user.isUnrestrictedOfficeAccess() && userOffices.isEmpty();
            hasNoOffices = !user.isUnrestrictedOfficeAccess() && userOffices.isEmpty();
        } else {
            hasAllOffices = selectedOfficesOptional.get().contains(ALL);
            hasNoOffices = selectedOfficesOptional.get().contains(NO_OFFICES);
        }
        return new AllOfficesNoOffice(hasAllOffices, hasNoOffices);
    }

    private record AllOfficesNoOffice(boolean hasAllOffices, boolean hasNoOffices) {
    }

    /**
     * Grant Access Flow - Update user offices
     */
    @PostMapping("/users/grant-access/{id}/offices")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_OFFICE)"
            + " && @accessControlService.canGrantUserAccess(#id)")
    public String grantAccessUpdateUserOffices(@PathVariable String id,
            @Valid OfficesForm officesForm, BindingResult result,
            Authentication authentication,
            Model model, HttpSession session) throws IOException {
        if (result.hasErrors()) {
            log.debug("Validation errors occurred while updating user offices: {}", result.getAllErrors());
            // If there are validation errors, return to the edit user offices page with
            // errors
            Model modelFromSession = getObjectFromHttpSession(session, "grantAccessUserOfficesModel", Model.class).orElse(null);
            if (modelFromSession == null) {
                return "redirect:/admin/users/grant-access/" + UUID.fromString(id) + "/offices";
            }
            @SuppressWarnings("unchecked")
            List<OfficeModel> officeData = (List<OfficeModel>) modelFromSession.getAttribute("officeData");

            // make sure selected offices are not selected if validation errors occur
            if (officeData != null) {
                List<String> selectedOfficeIds = officesForm.getOffices() != null ? officesForm.getOffices()
                        : new ArrayList<>();
                officeData.forEach(office -> {
                    if (!selectedOfficeIds.contains(office.getId())) {
                        office.setSelected(false);
                    }
                });
            }

            model.addAttribute("user", modelFromSession.getAttribute("user"));
            model.addAttribute("officeData", modelFromSession.getAttribute("officeData"));
            model.addAttribute("shouldShowNoOffice", modelFromSession.getAttribute("shouldShowNoOffice"));

            return "grant-access-user-offices";
        }

        // Update user offices
        List<String> selectedOffices = officesForm.getOffices() != null ? officesForm.getOffices() : new ArrayList<>();

        session.setAttribute("selectedOffices", selectedOffices);

        // Clear grant access session data
        session.removeAttribute("grantAccessUserOfficesModel");

        return "redirect:/admin/users/grant-access/" + UUID.fromString(id) + "/check-answers";
    }

    /**
     * Grant Access Flow - Check answers page
     */
    @GetMapping("/users/grant-access/{id}/check-answers")
    @PreAuthorize("@accessControlService.canGrantUserAccess(#id)")
    public String grantAccessCheckAnswers(@PathVariable String id,
                                          @RequestParam(value = "errorMessage", required = false) String errorMessage,
                                          Model model,
                                          HttpSession session,
                                          Authentication authentication) {
        final UserProfileDto user = userService.getUserProfileById(id).orElseThrow();
        // Get user's current app roles from session
        Optional<Set<String>> allSelectedRolesOptional = getSetFromHttpSession(session, "allSelectedRoles", String.class);
        if (allSelectedRolesOptional.isEmpty()) {
            return "redirect:/admin/journey-completed";
        }
        Set<String> allSelectedRoles = allSelectedRolesOptional.get();

        List<AppRoleDto> userAppRoles = appRoleService.getByIds(allSelectedRoles);

        // get all offices from session
        Optional<List<String>> selectedOfficesOptional = getListFromHttpSession(session, "selectedOffices", String.class);
        if (selectedOfficesOptional.isEmpty()) {
            return "redirect:/admin/journey-completed";
        }
        List<String> selectedOffices = selectedOfficesOptional.get();

        List<OfficeDto> userOffices = new ArrayList<>();

        if (!selectedOffices.isEmpty() && !(selectedOffices.contains(ALL)
                || selectedOffices.contains(NO_OFFICES))) {
            userOffices = officeService.getOfficesByIds(selectedOffices);

        }
        UserProfile editorUserProfile = loginService.getCurrentProfile(authentication);
        List<AppRoleDto> editableUserAppRoles = userAppRoles.stream()
                .filter(role -> roleAssignmentService.canUserAssignRolesForApp(editorUserProfile, role.getApp()))
                .toList();
        // Group roles by app name and sort by app name
        Map<String, List<AppRoleDto>> groupedAppRoles = editableUserAppRoles.stream().sorted()
                .collect(Collectors.groupingBy(
                        appRole -> appRole.getApp().getName(),
                        LinkedHashMap::new, // Preserve insertion order
                        Collectors.toList()));

        // Sort the map by app name
        Map<String, List<AppRoleDto>> sortedGroupedAppRoles = groupedAppRoles.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (e1, e2) -> e1,
                        LinkedHashMap::new));

        Map<AppType, Set<String>> appsGroupByType = userAppRoles.stream()
                .sorted()
                .collect(Collectors.groupingBy(
                        appRole -> appRole.getApp().getAppType(),
                        LinkedHashMap::new,
                        Collectors.mapping(
                                appRole -> appRole.getApp().getName(),
                                Collectors.toSet()
                        )
                ));

        Map<String, List<OfficeDto>> officesByCity = userOffices.stream()
                .sorted(Comparator.comparing(officeDto -> {
                    String city = officeDto.getAddress() == null ? "Other cities"
                            : officeDto.getAddress().getCity();
                    return (city == null || city.isBlank()) ? "Other cities" : city;
                }, (city1, city2) -> {
                    if ("Other cities".equals(city1)) {
                        return 1;
                    }
                    if ("Other cities".equals(city2)) {
                        return -1;
                    }
                    return city1.compareToIgnoreCase(city2);
                }))
                .collect(Collectors.groupingBy(
                        officeDto -> {
                            String city = officeDto.getAddress() == null ? "Other cities"
                                    : officeDto.getAddress().getCity();
                            return (city == null || city.isBlank()) ? "Other cities" : city;
                        },
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        model.addAttribute("user", user);
        model.addAttribute("userAppRoles", editableUserAppRoles);
        model.addAttribute("groupedAppRoles", sortedGroupedAppRoles);
        model.addAttribute("appsGroupByType", appsGroupByType);
        model.addAttribute("officesByCity", officesByCity);
        model.addAttribute("externalUser", user.getUserType() == UserType.EXTERNAL);
        model.addAttribute("hasAllOffices", selectedOffices.contains(ALL));
        model.addAttribute("hasNoOffices", selectedOffices.contains(NO_OFFICES));
        model.addAttribute("errorMessage", errorMessage);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Grant access - Check your answers - " + user.getFullName());

        Map<String, Long> totalRolesByApp = new HashMap<>();
        for (AppRoleDto role : editableUserAppRoles) {
            String appName = role.getApp().getName();
            String appId = role.getApp().getId();
            if (!totalRolesByApp.containsKey(appName)) {
                List<AppRoleDto> availableRoles =
                        userService.getAppRolesByAppIdAndUserType(appId, user.getUserType(), null);
                List<AppRoleDto> assignableRoles =
                        roleAssignmentService.filterRoles(
                                editorUserProfile.getAppRoles(),
                                availableRoles.stream()
                                        .map(r -> UUID.fromString(r.getId()))
                                        .toList()
                        );
                totalRolesByApp.put(appName, (long) assignableRoles.size());
            }
        }
        model.addAttribute("totalRolesByApp", totalRolesByApp);


        return "grant-access-check-answers";
    }

    /**
     * Grant Access Flow - Remove an app role from user
     */
    @GetMapping("/users/grant-access/{userId}/remove-app-role/{appId}/{roleName}")
    @PreAuthorize("@accessControlService.canGrantUserAccess(#userId) && @accessControlService.canRemoveAppRoles(#userId)")
    public String removeAppRole(@PathVariable String userId, @PathVariable String appId, @PathVariable String roleName,
            Authentication authentication) {
        try {
            CurrentUserDto currentUserDto = loginService.getCurrentUser(authentication);

            // Remove the app role from the user
            userService.removeUserAppRole(userId, appId, roleName);

            // Create audit event for the app role removal
            UserProfileDto userProfileDto = userService.getUserProfileById(userId).orElseThrow();
            UpdateUserAuditEvent updateUserAuditEvent = new UpdateUserAuditEvent(
                    userProfileDto.getId(),
                    currentUserDto,
                    userProfileDto.getEntraUser(),
                    "Removed app role: " + roleName + " for app: " + appId,
                    "app_role_removed");
            eventService.logEvent(updateUserAuditEvent);

        } catch (Exception e) {
            log.error("Error removing app role for user: " + userId, e);
        }

        UUID uuid = UUID.fromString(userId);

        return "redirect:/admin/users/grant-access/" + uuid + "/check-answers";
    }

    /**
     * Grant Access Flow - Process check answers and complete grant
     */
    @PostMapping("/users/grant-access/{id}/check-answers")
    @PreAuthorize("@accessControlService.canGrantUserAccess(#id)")
    public String grantAccessProcessCheckAnswers(@PathVariable String id, Authentication authentication,
                                                 RedirectAttributes redirectAttributes, HttpSession session) {
        try {
            UserProfileDto userProfileDto = userService.getUserProfileById(id).orElseThrow();
            UserType userType = userProfileDto.getUserType();
            UserProfile editorUserProfile = loginService.getCurrentProfile(authentication);

            if ((userType == UserType.EXTERNAL && !accessControlService.canAssignExternalAppRoles(id))
                    || (userType == UserType.INTERNAL && !accessControlService.canAssignInternalAppRoles(id))) {
                log.warn("User {} does not have permission to grant access to {}", editorUserProfile.getId(), id);
                redirectAttributes.addFlashAttribute("errorMessage",
                        "You do not have sufficient permissions to grant access to the user");
                return "redirect:/admin/users/manage/" + UUID.fromString(id);
            }

            Optional<Set<String>> allSelectedRolesOptional = getSetFromHttpSession(session, "allSelectedRoles", String.class);
            if (allSelectedRolesOptional.isEmpty()) {
                return "redirect:/admin/journey-completed";
            }
            Set<String> allSelectedRoles = allSelectedRolesOptional.get();
            List<String> nonEditableRoles = getListFromHttpSession(session, "nonEditableRoles", String.class)
                    .orElseGet(ArrayList::new);

            List<AppRoleDto> roles = appRoleService.getByIds(allSelectedRoles);
            if (userProfileDto.getUserType() == UserType.INTERNAL && roles.stream().anyMatch(AppRoleDto::isLegacySync)
                    && !userProfileDto.getEntraUser().isCcmsEbsUser()) {
                String ccmsErrorMsg = "This user has not been migrated, so is unable to access CCMS. Remove any CCMS or PUI role before saving.";
                return String.format("redirect:/admin/users/grant-access/%s/check-answers?errorMessage=%s", id, ccmsErrorMsg);
            }

            UserProfile editorProfile = loginService.getCurrentProfile(authentication);
            CurrentUserDto currentUserDto = loginService.getCurrentUser(authentication);
            if (roleAssignmentService.canAssignRole(editorProfile.getAppRoles(), allSelectedRoles)) {
                Map<String, String> updateResult = userService.updateUserRoles(id, allSelectedRoles, nonEditableRoles,
                        currentUserDto.getUserId());
                UpdateUserAuditEvent updateUserAuditEvent = new UpdateUserAuditEvent(
                        editorProfile.getId(),
                        currentUserDto,
                        userProfileDto.getEntraUser(), updateResult.get("diff"),
                        "role");
                eventService.logEvent(updateUserAuditEvent);
            }

            Optional<List<String>> selectedOfficesOptional = getListFromHttpSession(session, "selectedOffices", String.class);
            if (selectedOfficesOptional.isEmpty()) {
                return "redirect:/admin/journey-completed";
            }
            List<String> selectedOffices = selectedOfficesOptional.get();

            String changed = userService.updateUserOffices(id, selectedOffices);

            UpdateUserAuditEvent updateUserAuditEvent = new UpdateUserAuditEvent(
                    userProfileDto.getId(),
                    currentUserDto,
                    userProfileDto.getEntraUser(),
                    changed, "office");
            eventService.logEvent(updateUserAuditEvent);


            // Update user profile status to COMPLETE to finalize access grant
            userService.grantAccess(id, currentUserDto.getName());

            // Create audit event for the final access grant
            updateUserAuditEvent = new UpdateUserAuditEvent(
                    userProfileDto.getId(),
                    currentUserDto,
                    userProfileDto.getEntraUser(),
                    "Access granted",
                    "access_grant_complete");
            eventService.logEvent(updateUserAuditEvent);

            notifyExternalUserRoleChange(userProfileDto, "You have been granted access to services and offices", "Access granted");

        } catch (DataIntegrityViolationException e) {
            log.warn("Duplicate role assignment detected for user {} during grant access - continuing to confirmation", id);
        } catch (Exception e) {
            log.error("Error completing grant access for user: " + id, e);
            // Could add error handling here if needed
        }

        // Clear grant access session data
        session.removeAttribute("grantAccessUserOfficesModel");
        session.removeAttribute("grantAccessSelectedApps");
        session.removeAttribute("grantAccessUserRoles");
        session.removeAttribute("grantAccessUserRolesModel");
        session.removeAttribute("grantAccessAllSelectedRoles");
        session.removeAttribute("selectedOffices");
        session.removeAttribute("allSelectedRoles");
        session.removeAttribute("nonEditableRoles");

        return "redirect:/admin/users/grant-access/" + UUID.fromString(id) + "/confirmation";
    }

    /**
     * Grant Access Flow - Show confirmation page
     */
    @GetMapping("/users/grant-access/{id}/confirmation")
    @PreAuthorize("@accessControlService.canGrantUserAccess(#id)")
    public String grantAccessConfirmation(@PathVariable String id, Model model) {
        UserProfileDto user = userService.getUserProfileById(id).orElseThrow();
        model.addAttribute("user", user);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Access granted - " + user.getFullName());
        return "grant-access-confirmation";
    }

    /**
     * Shows a user-friendly page when a user navigates back
     * after completing a transactional journey (e.g. grant access, edit roles, add profile).
     * This replaces the generic error page that would otherwise appear when session data
     * has been cleared after successful completion.
     */
    @GetMapping("/journey-completed")
    public String journeyCompleted(Model model) {
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Action already completed");
        return "journey-completed";
    }

    @GetMapping("/users/grant-access/{id}/cancel/confirmation")
    public String confirmCancelGrantingAccess(@PathVariable String id, Model model) {
        UserProfileDto user = userService.getUserProfileById(id).orElseThrow();
        model.addAttribute("user", user);
        return "cancel-grant-access-user-confirmation";
    }

    /**
     * Cancel the grant access flow and clean up session data
     *
     * @param id      User ID
     * @param session HttpSession to clear grant access data
     * @return Redirect to user management page
     */
    @GetMapping("/users/grant-access/{id}/cancel")
    public String cancelGrantAccess(@PathVariable String id, HttpSession session) {
        // Clear all grant access related session attributes
        session.removeAttribute("grantAccessSelectedApps");
        session.removeAttribute("grantAccessUserRoles");
        session.removeAttribute("grantAccessUserRolesModel");
        session.removeAttribute("grantAccessAllSelectedRoles");
        session.removeAttribute("grantAccessUserOfficesModel");
        session.removeAttribute("grantAccessUserAppsModel");
        session.removeAttribute("selectedOffices");
        session.removeAttribute("allSelectedRoles");
        session.removeAttribute("selectedApps");
        session.removeAttribute("nonEditableRoles");
        session.removeAttribute("selectedOffices");
        session.removeAttribute("allSelectedRoles");

        // Clear any success messages
        session.removeAttribute("successMessage");

        return "redirect:/admin/users/manage/" + UUID.fromString(id);
    }

    private boolean createUserDataApiEnabled() {
        return dataApiFeatureFlagService.isCreateUserDataApiEnabled();
    }

    private void checkEmailAvailableViaApi(String email, BindingResult result) {
        try {
            createUserApiService.findUserByEmail(email).ifPresent(existing -> {
                if (Boolean.TRUE.equals(existing.multiFirmUser())) {
                    result.rejectValue("email", "error.email",
                            "This email address is already registered as a multi-firm user");
                } else {
                    result.rejectValue("email", "error.email", EMAIL_ALREADY_EXISTS_MESSAGE);
                }
            });
        } catch (UserDataApiClientException e) {
            if (e.getStatusCode() != HTTP_BAD_REQUEST) {
                throw e;
            }
            log.warn("Email lookup rejected by data API");
            result.reject("error.email.lookup", "The email address could not be checked. Check it and try again.");
        }
    }

    private String createUserViaApi(EntraUserDto user, FirmDto firm, boolean isMultiFirmUser,
            HttpSession session, Authentication authentication, Model model) {
        if (firm == null || firm.getId() == null) {
            return "redirect:/admin/user/create/firm";
        }
        CurrentUserDto currentUserDto = loginService.getCurrentUser(authentication);
        CreateUserAccountResponse created;
        try {
            created = createUserApiService.createUser(user, firm, isMultiFirmUser);
        } catch (UserDataApiClientException e) {
            if (e.getStatusCode() == HTTP_CONFLICT) {
                // The early email check cannot see every existing account (for example accounts without a
                // profile, or in a firm the user cannot view), so a conflict here is reported on the email field.
                log.warn("User creation conflicted with an existing account");
                session.setAttribute(EMAIL_ALREADY_EXISTS_ATTRIBUTE, true);
                return "redirect:/admin/user/create/details";
            }
            if (e.getStatusCode() != HTTP_BAD_REQUEST) {
                throw e;
            }
            log.warn("User creation rejected by data API as invalid");
            model.addAttribute("errorMessage",
                    "The details provided were not accepted. Check your answers and try again.");
            return checkAnswersWithError(model, user, firm, false, isMultiFirmUser);
        }

        // The API path never assigns a role at creation, so the user is not recorded as a user manager
        eventService.logEvent(new CreateUserAuditEvent(currentUserDto, created.userEntraObjectId(),
                firm.getId().toString(), false));

        session.removeAttribute("firm");
        session.removeAttribute("selectedUserType");
        session.removeAttribute(EMAIL_ALREADY_EXISTS_ATTRIBUTE);
        return "redirect:/admin/user/create/confirmation";
    }

    private String checkAnswersWithError(Model model, EntraUserDto user, FirmDto firm, boolean isUserManager,
            boolean isMultiFirmUser) {
        model.addAttribute("user", user);
        model.addAttribute("firm", firm);
        model.addAttribute("isUserManager", isUserManager);
        model.addAttribute("isMultiFirmUser", isMultiFirmUser);
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Check your answers");
        return "add-user-check-answers";
    }

    /**
     * Needed here because the general handler below would otherwise take precedence over the global one.
     */
    @ExceptionHandler(ClientAuthorizationRequiredException.class)
    public RedirectView handleClientAuthorizationRequired(ClientAuthorizationRequiredException ex) {
        return DataApiErrorResponses.reauthenticate(ex);
    }

    @ExceptionHandler(UserDataApiClientException.class)
    public ModelAndView handleDataApiException(UserDataApiClientException ex, HttpServletRequest request) {
        String path = UrlPathHelper.defaultInstance.getPathWithinApplication(request);
        if (path.startsWith("/admin/user/create/")) {
            return DataApiErrorResponses.toErrorView(ex, request, "Not found",
                    "The firm or account could not be found. Go back and check your answers.");
        }
        return handleUserProfileQueryFailure(ex, request);
    }

    /**
     * Handle authorization exceptions when user lacks permissions to access
     * specific users
     */
    @ExceptionHandler({ AuthorizationDeniedException.class, AccessDeniedException.class })
    public RedirectView handleAuthorizationException(Exception ex, HttpSession session,
            HttpServletRequest request) {
        Object requestedPath = session != null ? session.getAttribute("SPRING_SECURITY_SAVED_REQUEST") : null;
        String uri = request != null ? request.getRequestURI() : "unknown";
        String method = request != null ? request.getMethod() : "unknown";
        String referer = request != null ? request.getHeader("Referer") : null;
        log.warn(
                "Authorization denied while accessing user: reason='{}', method='{}', uri='{}', referer='{}', savedRequest='{}'",
                ex.getMessage(), method, uri, referer, requestedPath);
        return new RedirectView("/not-authorised");
    }

    /**
     * Handle general exceptions
     */
    @ExceptionHandler(Exception.class)
    public RedirectView handleException(Exception ex) {
        log.error("Error while user management", ex);
        return new RedirectView("/error");
    }

    private Map<String, Object> processRequestFilters(int size, int page, String sort, String direction,
            String usertype, String search, boolean showFirmAdmins, boolean showMultiFirmUsers,
            boolean backButton, HttpSession session, FirmSearchForm firmSearchForm) {

        if (backButton) {
            // Use session filters when back button is used
            @SuppressWarnings("unchecked")
            Map<String, Object> sessionFilters = (Map<String, Object>) session.getAttribute("userListFilters");

            if (sessionFilters != null) {
                size = sessionFilters.containsKey("size") ? (Integer) sessionFilters.get("size") : size;
                page = sessionFilters.containsKey("page") ? (Integer) sessionFilters.get("page") : page;
                sort = sessionFilters.containsKey("sort") ? (String) sessionFilters.get("sort") : sort;
                direction = sessionFilters.containsKey("direction") ? (String) sessionFilters.get("direction")
                        : direction;
                usertype = sessionFilters.containsKey("usertype") ? (String) sessionFilters.get("usertype") : usertype;
                search = sessionFilters.containsKey("search") ? (String) sessionFilters.get("search") : search;
                showFirmAdmins = sessionFilters.containsKey("showFirmAdmins")
                        ? (Boolean) sessionFilters.get("showFirmAdmins")
                        : showFirmAdmins;
                showMultiFirmUsers = sessionFilters.containsKey("showMultiFirmUsers")
                        ? (Boolean) sessionFilters.get("showMultiFirmUsers")
                        : showMultiFirmUsers;
                firmSearchForm = sessionFilters.containsKey("firmSearchForm")
                        ? (FirmSearchForm) sessionFilters.get("firmSearchForm")
                        : firmSearchForm;

                // Handle empty strings for optional parameters
                if (sort != null && sort.isEmpty()) {
                    sort = null;
                }
                if (direction != null && direction.isEmpty()) {
                    direction = null;
                }
                if (usertype != null && usertype.isEmpty()) {
                    usertype = null;
                }
            }
        } else {
            // Clear session filters when not using back button (new filter request)
            session.removeAttribute("userListFilters");
        }

        Map<String, Object> result = new HashMap<>();
        result.put("size", size);
        result.put("page", page);
        result.put("sort", sort != null ? sort : "");
        result.put("direction", direction != null ? direction : "");
        result.put("search", search != null ? search : "");
        result.put("showFirmAdmins", showFirmAdmins);
        result.put("showMultiFirmUsers", showMultiFirmUsers);
        result.put("usertype", usertype != null ? usertype : "");
        result.put("firmSearchForm", firmSearchForm != null ? firmSearchForm : FirmSearchForm.builder().build());

        // Store current filter state in session for future back navigation
        session.setAttribute("userListFilters", result);

        return result;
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

    /**
     * Display firm reassignment page for external users
     * Only available to users with EDIT_USER_FIRM permission (External User Admins)
     */
    @GetMapping("/users/reassign-firm/{id}")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_FIRM)")
    public String showFirmReassignmentPage(@PathVariable String id,
            @RequestParam(value = "selectedFirmId", required = false) String selectedFirmId,
            @RequestParam(value = "selectedFirmName", required = false) String selectedFirmName,
            @RequestParam(value = "reason", required = false) String reason,
            Model model, RedirectAttributes redirectAttributes) {
        try {
            Optional<UserProfileDto> optionalUser = userService.getUserProfileById(id);

            if (optionalUser.isEmpty()) {
                log.warn("User not found for reassignment: {}", id);
                model.addAttribute("errorMessage", "User not found");
                return "errors/error-generic";
            }

            UserProfileDto user = optionalUser.get();

            boolean userHasActiveReactivationRequest = !user.getEntraUser().isEnabled()
                    && userReactivationRequestService.hasOpenReactivationRequest(UUID.fromString(user.getEntraUser().getId()));
            if (userHasActiveReactivationRequest) {
                log.warn("User {} has an active reactivation request, can not reassign firm.", user.getEntraUser().getId());
                throw new ResponseStatusException(HttpStatusCode.valueOf(403));
            }

            if (user.getUserType() != UserType.EXTERNAL) {
                log.warn("Attempted to reassign internal user: {}", id);
                model.addAttribute("errorMessage", "Only external users can be reassigned to different firms");
                return "errors/error-generic";
            }

            if (!user.getAppRoles().isEmpty()) {
                log.warn("App roles not removed prior to firm switch for user: {}", id);
                redirectAttributes.addFlashAttribute("errorMessage",
                        "All app assignments must be removed before assigning a different firm to the account");
                model.addAttribute("errorMessage",
                        "All app assignments must be removed before assigning a different firm to the account");
                return "redirect:/admin/users/manage/" + UUID.fromString(id);
            }

            FirmReassignmentForm form = new FirmReassignmentForm();
            if (selectedFirmId != null && selectedFirmName != null) {
                form.setSelectedFirmId(UUID.fromString(selectedFirmId));
                form.setFirmSearch(selectedFirmName);
            }

            model.addAttribute("user", user);
            model.addAttribute("firmReassignmentForm", form);

            if (reason != null && !reason.trim().isEmpty()) {
                model.addAttribute("preservedReason", reason);
            }

            return "reassign-firm/select-firm";

        } catch (Exception e) {
            log.error("Error loading firm reassignment page for user {}: {}", id, e.getMessage(), e);
            model.addAttribute("errorMessage", "An error occurred while loading the page");
            return "errors/error-generic";
        }
    }

    /**
     * Handle firm selection step of reassignment process
     */
    @PostMapping("/users/reassign-firm/{id}/select-firm")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_FIRM)")
    public String processFirmSelection(@PathVariable String id,
            @Valid @ModelAttribute("firmReassignmentForm") FirmReassignmentForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        try {
            Optional<UserProfileDto> optionalUser = userService.getUserProfileById(id);

            if (optionalUser.isEmpty()) {
                log.warn("User not found for reassignment: {}", id);
                redirectAttributes.addFlashAttribute("errorMessage", "User not found");
                return "redirect:/admin/users/manage/" + UUID.fromString(id);
            }

            UserProfileDto user = optionalUser.get();

            if (user.getUserType() != UserType.EXTERNAL) {
                log.warn("Attempted to reassign internal user: {}", id);
                model.addAttribute("errorMessage", "Only external users can be reassigned to different firms");
                model.addAttribute("user", user);
                return "reassign-firm/select-firm";
            }

            if (bindingResult.hasFieldErrors("firmSearch") || bindingResult.hasFieldErrors("selectedFirmId")) {
                model.addAttribute("user", user);
                return "reassign-firm/select-firm";
            }

            if (form.getSelectedFirmId() == null) {
                model.addAttribute("errorMessage", "Please select a firm from the search results");
                model.addAttribute("user", user);
                return "reassign-firm/select-firm";
            }

            FirmDto selectedFirm = firmService.getFirm(form.getSelectedFirmId());

            if (selectedFirm == null) {
                model.addAttribute("errorMessage", "Selected firm not found");
                model.addAttribute("user", user);
                return "reassign-firm/select-firm";
            }

            redirectAttributes.addAttribute("selectedFirmId", form.getSelectedFirmId());
            redirectAttributes.addAttribute("selectedFirmName", selectedFirm.getName());

            return "redirect:/admin/users/reassign-firm/" + UUID.fromString(id) + "/reason";

        } catch (Exception e) {
            log.error("Error processing firm selection for user {}: {}", id, e.getMessage(), e);
            model.addAttribute("errorMessage", "An error occurred while processing your selection");
            userService.getUserProfileById(id).ifPresent(u -> model.addAttribute("user", u));
            return "reassign-firm/select-firm";
        }
    }

    /**
     * Display reason page for firm reassignment
     */
    @GetMapping("/users/reassign-firm/{id}/reason")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_FIRM)")
    public String showReassignmentReasonPage(@PathVariable String id,
            @RequestParam("selectedFirmId") String selectedFirmId,
            @RequestParam("selectedFirmName") String selectedFirmName,
            @RequestParam(value = "reason", required = false) String existingReason,
            Model model) {
        try {
            Optional<UserProfileDto> optionalUser = userService.getUserProfileById(id);

            if (optionalUser.isEmpty()) {
                log.warn("User not found for reassignment: {}", id);
                model.addAttribute("errorMessage", "User not found");
                return "errors/error-generic";
            }

            UserProfileDto user = optionalUser.get();

            if (user.getUserType() != UserType.EXTERNAL) {
                log.warn("Attempted to reassign internal user: {}", id);
                model.addAttribute("errorMessage", "Only external users can be reassigned to different firms");
                return "errors/error-generic";
            }

            if (!user.getAppRoles().isEmpty()) {
                log.warn("App roles not removed prior to firm switch for user: {}", id);
                model.addAttribute("errorMessage",
                        "All app assignments must be removed before assigning a different firm to the account");
                return "errors/error-generic";
            }

            ReassignmentReasonForm reasonForm = new ReassignmentReasonForm();
            if (existingReason != null && !existingReason.trim().isEmpty()) {
                reasonForm.setReason(existingReason);
            }

            model.addAttribute("user", user);
            model.addAttribute("selectedFirmId", selectedFirmId);
            model.addAttribute("selectedFirmName", selectedFirmName);
            model.addAttribute("reassignmentReasonForm", reasonForm);

            return "reassign-firm/reason";

        } catch (Exception e) {
            log.error("Error loading reason page for user {}: {}", id, e.getMessage(), e);
            model.addAttribute("errorMessage", "An error occurred while loading the page");
            return "errors/error-generic";
        }
    }

    /**
     * Process reason submission and redirect to check answers
     */
    @PostMapping("/users/reassign-firm/{id}/reason")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_FIRM)")
    public String processReasonSubmission(@PathVariable String id,
            @RequestParam("selectedFirmId") String selectedFirmId,
            @RequestParam("firmSearch") String selectedFirmName,
            @Valid @ModelAttribute("reassignmentReasonForm") ReassignmentReasonForm reasonForm,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        try {
            Optional<UserProfileDto> optionalUser = userService.getUserProfileById(id);

            if (optionalUser.isEmpty()) {
                log.warn("User not found for reassignment: {}", id);
                redirectAttributes.addFlashAttribute("errorMessage", "User not found");
                return "redirect:/admin/users/manage/" + UUID.fromString(id);
            }

            UserProfileDto user = optionalUser.get();
            model.addAttribute("user", user);
            model.addAttribute("selectedFirmId", selectedFirmId);
            model.addAttribute("selectedFirmName", selectedFirmName);

            if (user.getUserType() != UserType.EXTERNAL) {
                log.warn("Attempted to reassign internal user: {}", id);
                model.addAttribute("errorMessage", "Only external users can be reassigned to different firms");
                return "errors/error-generic";
            }

            if (bindingResult.hasFieldErrors("reason")) {
                return "reassign-firm/reason";
            }

            if (reasonForm.getReason() == null || reasonForm.getReason().trim().isEmpty()) {
                model.addAttribute("errorMessage", "Please provide a reason for the reassignment");
                return "reassign-firm/reason";
            }

            redirectAttributes.addAttribute("selectedFirmId", selectedFirmId);
            redirectAttributes.addAttribute("selectedFirmName", selectedFirmName);
            redirectAttributes.addAttribute("reason", reasonForm.getReason().trim());

            return "redirect:/admin/users/reassign-firm/" + UUID.fromString(id) + "/check-answers";

        } catch (Exception e) {
            log.error("Error processing reason for user {}: {}", id, e.getMessage(), e);
            model.addAttribute("errorMessage", "An error occurred while processing your reason");
            model.addAttribute("selectedFirmId", selectedFirmId);
            model.addAttribute("selectedFirmName", selectedFirmName);
            return "reassign-firm/reason";
        }
    }

    /**
     * Display check answers page for firm reassignment
     */
    @GetMapping("/users/reassign-firm/{id}/check-answers")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_FIRM)")
    public String showCheckAnswersPage(@PathVariable String id,
            @RequestParam("selectedFirmId") String selectedFirmId,
            @RequestParam("selectedFirmName") String selectedFirmName,
            @RequestParam("reason") String reason,
            Model model) {
        try {
            Optional<UserProfileDto> optionalUser = userService.getUserProfileById(id);

            if (optionalUser.isEmpty()) {
                log.warn("User not found for reassignment: {}", id);
                model.addAttribute("errorMessage", "User not found");
                return "errors/error-generic";
            }

            UserProfileDto user = optionalUser.get();

            if (user.getUserType() != UserType.EXTERNAL) {
                log.warn("Attempted to reassign internal user: {}", id);
                model.addAttribute("errorMessage", "Only external users can be reassigned to different firms");
                return "errors/error-generic";
            }

            if (!user.getAppRoles().isEmpty()) {
                log.warn("App roles not removed prior to firm switch for user: {}", id);
                model.addAttribute("errorMessage", "All app assignments must be removed before assigning a different firm to the account");
                return "errors/error-generic";
            }

            model.addAttribute("user", user);
            model.addAttribute("selectedFirmId", selectedFirmId);
            model.addAttribute("selectedFirmName", selectedFirmName);
            model.addAttribute("reason", reason);

            return "reassign-firm/check-answers";

        } catch (Exception e) {
            log.error("Error loading check answers page for user {}: {}", id, e.getMessage(), e);
            model.addAttribute("errorMessage", "An error occurred while loading the page");
            return "errors/error-generic";
        }
    }

    /**
     * Process final confirmation and perform firm reassignment
     */
    @PostMapping("/users/reassign-firm/{id}/confirmation")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_FIRM)")
    public String processFirmReassignment(@PathVariable String id,
            @RequestParam("selectedFirmId") String selectedFirmId,
            @RequestParam("selectedFirmName") String selectedFirmName,
            @RequestParam("reason") String reason,
            Model model,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        try {
            Optional<UserProfileDto> optionalUser = userService.getUserProfileById(id);

            if (optionalUser.isEmpty()) {
                log.warn("User not found for reassignment: {}", id);
                redirectAttributes.addFlashAttribute("errorMessage", "User not found");
                return "redirect:/admin/users/manage/" + UUID.fromString(id);
            }

            UserProfileDto user = optionalUser.get();

            if (user.getUserType() != UserType.EXTERNAL) {
                log.warn("Attempted to reassign internal user: {}", id);
                model.addAttribute("errorMessage", "Only external users can be reassigned to different firms");
                model.addAttribute("user", user);
                model.addAttribute("selectedFirmId", selectedFirmId);
                model.addAttribute("selectedFirmName", selectedFirmName);
                model.addAttribute("reason", reason);
                return "reassign-firm/check-answers";
            }

            if (reason == null || reason.trim().isEmpty()) {
                model.addAttribute("errorMessage", "Please provide a reason for the reassignment");
                model.addAttribute("user", user);
                model.addAttribute("selectedFirmId", selectedFirmId);
                model.addAttribute("selectedFirmName", selectedFirmName);
                model.addAttribute("reason", reason);
                return "reassign-firm/check-answers";
            }

            CurrentUserDto currentUser = loginService.getCurrentUser(authentication);
            EntraUser currentEntraUser = loginService.getCurrentEntraUser(authentication);

            userService.reassignUserFirm(
                    id,
                    UUID.fromString(selectedFirmId),
                    reason.trim(),
                    UUID.fromString(currentEntraUser.getEntraOid()),
                    currentUser.getName());

            return "redirect:/admin/users/reassign-firm/" + UUID.fromString(id) + "/confirmation";

        } catch (IllegalArgumentException e) {
            log.warn("Invalid reassignment request for user {}: {}", id, e.getMessage());
            model.addAttribute("errorMessage", e.getMessage());
            model.addAttribute("user", userService.getUserProfileById(id).orElse(null));
            model.addAttribute("selectedFirmId", selectedFirmId);
            model.addAttribute("selectedFirmName", selectedFirmName);
            model.addAttribute("reason", reason);
            return "reassign-firm/check-answers";

        } catch (IllegalStateException e) {
            log.warn("Invalid state for reassignment of user {}: {}", id, e.getMessage());
            model.addAttribute("errorMessage", e.getMessage());
            model.addAttribute("user", userService.getUserProfileById(id).orElse(null));
            model.addAttribute("selectedFirmId", selectedFirmId);
            model.addAttribute("selectedFirmName", selectedFirmName);
            model.addAttribute("reason", reason);
            return "reassign-firm/check-answers";

        } catch (Exception e) {
            log.error("Error reassigning firm for user {}: {}", id, e.getMessage(), e);
            model.addAttribute("errorMessage", "An error occurred while reassigning the user");
            model.addAttribute("user", userService.getUserProfileById(id).orElse(null));
            model.addAttribute("selectedFirmId", selectedFirmId);
            model.addAttribute("selectedFirmName", selectedFirmName);
            model.addAttribute("reason", reason);
            return "reassign-firm/check-answers";
        }
    }

    /**
     * Display confirmation page after successful firm reassignment
     */
    @GetMapping("/users/reassign-firm/{id}/confirmation")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_FIRM)")
    public String showConfirmationPage(@PathVariable String id, Model model) {
        try {
            Optional<UserProfileDto> optionalUser = userService.getUserProfileById(id);

            if (optionalUser.isEmpty()) {
                log.warn("User not found for confirmation page: {}", id);
                model.addAttribute("errorMessage", "User not found");
                return "errors/error-generic";
            }

            UserProfileDto user = optionalUser.get();
            model.addAttribute("user", user);

            return "reassign-firm/confirmation";

        } catch (Exception e) {
            log.error("Error loading confirmation page for user {}: {}", id, e.getMessage(), e);
            model.addAttribute("errorMessage", "An error occurred while loading the page");
            return "errors/error-generic";
        }
    }

    /**
     * Handle firm reassignment for external users (API endpoint)
     * Only available to users with EDIT_USER_FIRM permission (External User Admins)
     */
    @PostMapping("/users/reassign-firm/{id}/api")
    @PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_FIRM)")
    @ResponseBody
    public ResponseEntity<?> reassignUserFirmApi(@PathVariable String id,
            @RequestParam("newFirmId") String newFirmId,
            @RequestParam("reason") String reason,
            Authentication authentication) {
        try {
            CurrentUserDto currentUser = loginService.getCurrentUser(authentication);
            EntraUser currentEntraUser = loginService.getCurrentEntraUser(authentication);

            if (reason == null || reason.trim().isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("success", false, "message", "Reason for reassignment is required"));
            }

            if (newFirmId == null || newFirmId.trim().isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("success", false, "message", "New firm selection is required"));
            }

            userService.reassignUserFirm(
                    id,
                    UUID.fromString(newFirmId),
                    reason.trim(),
                    UUID.fromString(currentEntraUser.getEntraOid()),
                    currentUser.getName());

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "User successfully reassigned to new firm"));

        } catch (IllegalArgumentException e) {
            log.warn("Invalid reassignment request for user {}: {}", id, e.getMessage());
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", e.getMessage()));

        } catch (IllegalStateException e) {
            log.warn("Invalid state for reassignment of user {}: {}", id, e.getMessage());
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", e.getMessage()));

        } catch (Exception e) {
            log.error("Error reassigning firm for user {}: {}", id, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("success", false, "message", "An error occurred while reassigning the user"));
        }
    }

    private void notifyExternalUserRoleChange(UserProfileDto user, String changeDetails, String changeType) {
        if (user.getUserType() == UserType.EXTERNAL
                && user.getEntraUser() != null
                && changeDetails != null
                && !changeDetails.isEmpty()) {

            String firmName = user.getFirm() != null ? user.getFirm().getName() : "";
            notificationService.notifyUserAccessChange(
                    user.getId(),
                    user.getEntraUser().getFirstName(),
                    user.getEntraUser().getEmail(),
                    firmName
            );
        }
    }
}
