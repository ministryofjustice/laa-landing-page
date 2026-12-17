package uk.gov.justice.laa.portal.landingpage.controller;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Assertions;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import org.mockito.Mock;
import org.mockito.Mockito;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.validation.ObjectError;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import org.springframework.security.oauth2.client.ClientAuthorizationRequiredException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.web.util.UriUtils;
import uk.gov.justice.laa.datauserapi.contracts.response.UserProfileDetailView;
import uk.gov.justice.laa.portal.landingpage.client.RoleAssignmentContract;
import uk.gov.justice.laa.portal.landingpage.client.UserProfileQuery;
import org.thymeleaf.TemplateSpec;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import uk.gov.justice.laa.datauserapi.contracts.response.CreateUserAccountResponse;
import uk.gov.justice.laa.datauserapi.contracts.response.UserAccountSummaryView;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClientException;
import uk.gov.justice.laa.portal.landingpage.config.DataApiFeatureFlagService;
import uk.gov.justice.laa.portal.landingpage.config.MapperConfig;
import uk.gov.justice.laa.portal.landingpage.config.UiLabelsProperties;
import uk.gov.justice.laa.portal.landingpage.constants.ModelAttributes;
import uk.gov.justice.laa.portal.landingpage.dto.AppDto;
import uk.gov.justice.laa.portal.landingpage.dto.AppRoleDto;
import uk.gov.justice.laa.portal.landingpage.dto.ConvertToMultiFirmAuditEvent;
import uk.gov.justice.laa.portal.landingpage.dto.CreateUserAuditEvent;
import uk.gov.justice.laa.portal.landingpage.dto.CurrentUserDto;
import uk.gov.justice.laa.portal.landingpage.dto.DeleteUserAttemptAuditEvent;
import uk.gov.justice.laa.portal.landingpage.dto.DeleteUserSuccessAuditEvent;
import uk.gov.justice.laa.portal.landingpage.dto.DisableUserReasonDto;
import uk.gov.justice.laa.portal.landingpage.dto.EntraUserDto;
import uk.gov.justice.laa.portal.landingpage.dto.FirmDto;
import uk.gov.justice.laa.portal.landingpage.dto.OfficeData;
import uk.gov.justice.laa.portal.landingpage.dto.OfficeDto;
import uk.gov.justice.laa.portal.landingpage.dto.UpdateUserAuditEvent;
import uk.gov.justice.laa.portal.landingpage.dto.UserProfileDto;
import uk.gov.justice.laa.portal.landingpage.dto.UserSearchCriteria;
import uk.gov.justice.laa.portal.landingpage.dto.UserSearchResultsDto;
import uk.gov.justice.laa.portal.landingpage.entity.AppRole;
import uk.gov.justice.laa.portal.landingpage.entity.AppType;
import uk.gov.justice.laa.portal.landingpage.entity.DeleteUserReason;
import uk.gov.justice.laa.portal.landingpage.entity.EntraUser;
import uk.gov.justice.laa.portal.landingpage.entity.Firm;
import uk.gov.justice.laa.portal.landingpage.entity.FirmType;
import uk.gov.justice.laa.portal.landingpage.entity.InvitationStatus;
import uk.gov.justice.laa.portal.landingpage.entity.Office;
import uk.gov.justice.laa.portal.landingpage.entity.Permission;
import uk.gov.justice.laa.portal.landingpage.entity.SilasAccountStatus;
import uk.gov.justice.laa.portal.landingpage.entity.UserProfile;
import uk.gov.justice.laa.portal.landingpage.entity.UserProfileSilasStatus;
import uk.gov.justice.laa.portal.landingpage.entity.UserProfileStatus;
import uk.gov.justice.laa.portal.landingpage.entity.UserType;
import uk.gov.justice.laa.portal.landingpage.entity.UserTypeReasonDisable;
import uk.gov.justice.laa.portal.landingpage.exception.CreateUserDetailsIncompleteException;
import uk.gov.justice.laa.portal.landingpage.exception.TechServicesClientException;
import uk.gov.justice.laa.portal.landingpage.forms.ApplicationsForm;
import uk.gov.justice.laa.portal.landingpage.forms.DelegateReactivateUserCommentForm;
import uk.gov.justice.laa.portal.landingpage.forms.DisableUserReasonForm;
import uk.gov.justice.laa.portal.landingpage.forms.EditUserDetailsForm;
import uk.gov.justice.laa.portal.landingpage.forms.FirmSearchForm;
import uk.gov.justice.laa.portal.landingpage.forms.MultiFirmForm;
import uk.gov.justice.laa.portal.landingpage.forms.OfficesForm;
import uk.gov.justice.laa.portal.landingpage.forms.RolesForm;
import uk.gov.justice.laa.portal.landingpage.forms.UserDetailsForm;
import uk.gov.justice.laa.portal.landingpage.model.DeletedUser;
import uk.gov.justice.laa.portal.landingpage.model.OfficeModel;
import uk.gov.justice.laa.portal.landingpage.model.PaginatedUsers;
import uk.gov.justice.laa.portal.landingpage.model.UserRole;
import uk.gov.justice.laa.portal.landingpage.service.AccessControlService;
import uk.gov.justice.laa.portal.landingpage.service.UserProfileQueryService;
import uk.gov.justice.laa.portal.landingpage.service.AppRoleService;
import uk.gov.justice.laa.portal.landingpage.service.AppService;
import uk.gov.justice.laa.portal.landingpage.service.CreateUserApiService;
import uk.gov.justice.laa.portal.landingpage.service.EmailValidationService;
import uk.gov.justice.laa.portal.landingpage.service.EventService;
import uk.gov.justice.laa.portal.landingpage.service.FirmService;
import uk.gov.justice.laa.portal.landingpage.service.LoginService;
import uk.gov.justice.laa.portal.landingpage.service.NotificationService;
import uk.gov.justice.laa.portal.landingpage.service.OfficeService;
import uk.gov.justice.laa.portal.landingpage.service.RoleAssignmentService;
import uk.gov.justice.laa.portal.landingpage.service.UserAccountStatusService;
import uk.gov.justice.laa.portal.landingpage.service.UserDeletionApiService;
import uk.gov.justice.laa.portal.landingpage.service.UserReactivationRequestService;
import uk.gov.justice.laa.portal.landingpage.service.UserService;
import uk.gov.justice.laa.portal.landingpage.techservices.SendUserVerificationEmailResponse;
import uk.gov.justice.laa.portal.landingpage.techservices.TechServicesApiResponse;
import uk.gov.justice.laa.portal.landingpage.utils.LogMonitoring;
import uk.gov.justice.laa.portal.landingpage.utils.StatusTagClassUtil;
import static uk.gov.justice.laa.portal.landingpage.utils.UserRoleType.EXTERNAL_USER_ADMIN;
import static uk.gov.justice.laa.portal.landingpage.utils.UserRoleType.FIRM_USER_MANAGER;
import static uk.gov.justice.laa.portal.landingpage.utils.UserRoleType.GLOBAL_ADMIN;
import uk.gov.justice.laa.portal.landingpage.viewmodel.AppRoleViewModel;
import uk.gov.justice.laa.portal.landingpage.viewmodel.DisableUserReasonViewModel;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    private UserController userController;

    @Mock
    private LoginService loginService;
    @Mock
    private UserService userService;
    @Mock
    private OfficeService officeService;
    @Mock
    private EventService eventService;
    @Mock
    private FirmService firmService;
    @Mock
    private AccessControlService accessControlService;
    @Mock
    private HttpSession session;
    @Mock
    private Authentication authentication;
    @Mock
    private RedirectAttributes redirectAttributes;
    @Mock
    private RoleAssignmentService roleAssignmentService;
    @Mock
    private EmailValidationService emailValidationService;
    @Mock
    private AppRoleService appRoleService;
    @Mock
    private AppService appService;
    private static final String USER_ID = UUID.randomUUID().toString();
    @Mock
    private UserAccountStatusService disableUserService;
    @Mock
    private UiLabelsProperties uiLabelsProperties;
    @Mock
    private NotificationService notificationService;
    @Mock
    private UserReactivationRequestService userReactivationRequestService;
    @Mock
    private DataApiFeatureFlagService dataApiFeatureFlagService;
    @Mock
    private CreateUserApiService createUserApiService;
    @Mock
    private UserDeletionApiService userDeletionApiService;
    private Model model;
    private FirmSearchForm firmSearchForm;
    private static final UUID CURRENT_USER_UUID = UUID.randomUUID();
    private static final String PROFILE_ID = UUID.randomUUID().toString();
    private static final String REFERER = "manage";
    private static final String SESSION_ATTR_FORM = "delegateReactivateUserCommentForm";
    @Mock
    private UserAccountStatusService userAccountStatusService;
    @Mock
    private UserProfileQueryService userProfileQueryService;

    @BeforeEach
    void setUp() {
        userController = new UserController(loginService, userService, officeService, eventService, firmService,
                new MapperConfig().modelMapper(), accessControlService, roleAssignmentService, emailValidationService,
                appRoleService, appService, userAccountStatusService, notificationService,
                userReactivationRequestService, uiLabelsProperties,
                new StatusTagClassUtil(), userProfileQueryService, dataApiFeatureFlagService,
                createUserApiService, userDeletionApiService);

        userController.disableUserFeatureEnabled = true;
        lenient().when(accessControlService.getEnablementFlags(any()))
                .thenReturn(new AccessControlService.EnablementFlags(false, false, false));
        model = new ExtendedModelMap();
        firmSearchForm = FirmSearchForm.builder().build();
    }

    @ParameterizedTest
    @CsvSource({
        "true, true, true, true, true",
        "false, true, true, true, false",
        "true, false, true, true, false",
        "true, true, false, true, false",
        "true, true, true, false, true"
    })
    void showDeleteUserStartPage_usesManageProfileNavigation(
            boolean featureEnabled, boolean enabled, boolean canDisable, boolean canReinvite, boolean expectedDeactivate) {
        UUID profileId = UUID.randomUUID();
        UUID entraUserId = UUID.randomUUID();
        UUID entraOid = UUID.randomUUID();
        EntraUserDto entraUser = EntraUserDto.builder()
                .id(entraUserId.toString()).entraOid(entraOid.toString()).fullName("Test User").enabled(enabled).build();
        UserProfileDto user = UserProfileDto.builder().id(profileId).entraUser(entraUser).build();
        userController.disableUserFeatureEnabled = featureEnabled;
        when(userService.getUserProfileById(profileId.toString())).thenReturn(Optional.of(user));
        if (featureEnabled && enabled) {
            when(accessControlService.canDisableUser(entraUserId.toString())).thenReturn(canDisable);
        }
        when(accessControlService.canReinviteExternalUser(entraOid.toString())).thenReturn(canReinvite);

        String view = userController.showDeleteUserStartPage(profileId.toString(), model);

        assertThat(view).isEqualTo("user-audit/delete-user-start-page");
        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Delete Test User");
        assertThat(model.getAttribute("deleteReturnUrl")).isEqualTo("/admin/users/manage/" + profileId);
        assertThat(model.getAttribute("deleteContinueUrl")).isEqualTo("/admin/users/manage/" + profileId + "/delete/reason");
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        MockServletContext servletContext = new MockServletContext();
        WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
                .buildExchange(new MockHttpServletRequest(servletContext), new MockHttpServletResponse()));
        context.setVariables(model.asMap());
        String html = engine.process(new TemplateSpec(view, Set.of("#main-content", "#breadcrumbs"), TemplateMode.HTML, null), context);
        assertThat(html).contains("Delete Test User", "Back", "Cancel", "Continue",
                "href=\"/admin/users/manage/" + profileId + "\"",
                "href=\"/admin/users/manage/" + profileId + "/delete/reason\"");
        assertThat(html).doesNotContain("/audit/entra/", "isEntraId=true");
        if (expectedDeactivate) {
            assertThat(html).contains("/admin/users/manage/" + entraUserId + "/deactivate",
                    "referer=manage", "profileId=" + profileId);
        } else {
            assertThat(html).doesNotContain("/deactivate");
        }
        if (canReinvite) {
            assertThat(html).contains("/admin/users/audit/" + entraOid + "/reinvite-user");
        } else {
            assertThat(html).doesNotContain("/reinvite-user");
        }
    }

    @Test
    void showDeleteUserStartPage_throwsWhenProfileNotFound() {
        when(userService.getUserProfileById(PROFILE_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userController.showDeleteUserStartPage(PROFILE_ID, model))
                .isInstanceOf(RuntimeException.class).hasMessage("User not found.");
    }

    @Test
    public void testEnableUserPostReturnsCorrectViewAndModelWhenIdIsValid() {
        MockHttpSession httpSession = new MockHttpSession();
        UUID enabledUserId = UUID.randomUUID();
        UUID enabledByUserId = UUID.randomUUID();
        EntraUserDto enabledUser = EntraUserDto.builder()
                .id(enabledUserId.toString())
                .fullName("Test User")
                .build();
        EntraUser enabledByUser = EntraUser.builder()
                .id(enabledByUserId)
                .build();

        when(userService.getEntraUserById(enabledUserId.toString())).thenReturn(Optional.of(enabledUser));
        when(loginService.getCurrentEntraUser(authentication)).thenReturn(enabledByUser);

        String referer = "manage";
        String profileId = UUID.randomUUID().toString();
        DelegateReactivateUserCommentForm delegateReactivateUserCommentForm = DelegateReactivateUserCommentForm.builder()
                .comment("Reactivating user for testing")
                .build();
        httpSession.setAttribute("delegateReactivateUserCommentForm", delegateReactivateUserCommentForm);

        String view = userController.enableUserCheckAnswersPost(enabledUserId.toString(), authentication, model, httpSession, referer, profileId);

        assertThat(view).isEqualTo("enable-user-completed");
        assertThat(model.getAttribute("user")).isEqualTo(enabledUser);
        assertThat(model.getAttribute("referer")).isEqualTo(referer);
        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Reactivate User Success - " + enabledUser.getFullName());
    }

    @Test
    public void testEnableUserPostThrowsNoValuePresentWhenUserNotFound() {
        UUID noUserId = UUID.randomUUID();
        when(userService.getEntraUserById(noUserId.toString())).thenReturn(Optional.empty());

        assertThrows(NoSuchElementException.class, () -> userController.enableUserCheckAnswersPost(noUserId.toString(),
                authentication, model, session, null, null));

    }

    @Test
    void editUserRoles_shouldSetBackUrlToPreviousIndex() {
        // Arrange
        String id = UUID.randomUUID().toString();
        MockHttpSession httpSession = new MockHttpSession();
        // Two apps in session, we are on index 1 and expect back to index 0
        httpSession.setAttribute("selectedApps", List.of(
                UUID.randomUUID().toString(), UUID.randomUUID().toString()));

        UserProfileDto user = UserProfileDto.builder()
                .id(UUID.fromString(id))
                .userType(UserType.EXTERNAL)
                .entraUser(new EntraUserDto())
                .build();
        when(userService.getUserProfileById(id)).thenReturn(Optional.of(user));

        AppDto appDto = AppDto.builder().id(UUID.randomUUID().toString()).name("Some App").build();
        AppRoleDto roleDto1 = AppRoleDto.builder().id(UUID.randomUUID().toString()).app(appDto).build();
        AppRoleDto roleDto2 = AppRoleDto.builder().id(UUID.randomUUID().toString()).app(appDto).build();
        when(userService.getAppRolesByAppIdAndUserType(anyString(), eq(UserType.EXTERNAL), eq(null)))
                .thenReturn(List.of(roleDto1, roleDto2));
        when(userService.getUserAppRolesByUserId(id)).thenReturn(List.of());
        when(userService.getAppByAppId(anyString())).thenReturn(Optional.of(appDto));

        UserProfile editor = UserProfile.builder().build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(editor);
        when(roleAssignmentService.filterRoles(any(), any())).thenAnswer(inv -> List.of(roleDto1, roleDto2));

        // Act
        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String view = userController.editUserRoles(id, 1, new RolesForm(), null, authentication, model, httpSession,
                redirectAttributes);

        // Assert
        assertThat(view).isEqualTo("edit-user-roles");
        String backUrl = (String) model.getAttribute("backUrl");
        assertThat(backUrl).endsWith("/admin/users/edit/" + id + "/apps");
    }

    @Test
    void editUserRoles_firstIndex_backUrlPointsToApps() {
        // Arrange
        String id = UUID.randomUUID().toString();
        MockHttpSession httpSession = new MockHttpSession();
        httpSession.setAttribute("selectedApps", List.of(UUID.randomUUID().toString()));

        UserProfileDto user = UserProfileDto.builder()
                .id(UUID.fromString(id))
                .userType(UserType.EXTERNAL)
                .entraUser(new EntraUserDto())
                .build();
        when(userService.getUserProfileById(id)).thenReturn(Optional.of(user));

        AppDto appDto = AppDto.builder().id(UUID.randomUUID().toString()).name("Some App").build();
        AppRoleDto roleDto1 = AppRoleDto.builder().id(UUID.randomUUID().toString()).app(appDto).build();
        AppRoleDto roleDto2 = AppRoleDto.builder().id(UUID.randomUUID().toString()).app(appDto).build();
        when(userService.getAppRolesByAppIdAndUserType(anyString(), eq(UserType.EXTERNAL), eq(null)))
                .thenReturn(List.of(roleDto1, roleDto2));
        when(userService.getUserAppRolesByUserId(id)).thenReturn(List.of());
        when(userService.getAppByAppId(anyString())).thenReturn(Optional.of(appDto));

        UserProfile editor = UserProfile.builder().build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(editor);
        when(roleAssignmentService.filterRoles(any(), any())).thenAnswer(inv -> List.of(roleDto1, roleDto2));

        // Act
        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String view = userController.editUserRoles(id, 0, new RolesForm(), null, authentication, model, httpSession,
                redirectAttributes);

        // Assert
        assertThat(view).isEqualTo("edit-user-roles");
        String backUrl = (String) model.getAttribute("backUrl");
        assertThat(backUrl).endsWith("/apps");
    }

    @Test
    void editUserRolesCheckAnswer_backUrlPointsToLastValidIndex() {
        // Arrange
        MockHttpSession httpSession = new MockHttpSession();

        Map<Integer, List<String>> selected = new HashMap<>();
        selected.put(0, List.of());
        selected.put(1, List.of());
        httpSession.setAttribute("editUserAllSelectedRoles", selected);
        httpSession.setAttribute("roleSelectableAppIndexes", Set.of(0, 1));
        List<String> selectedApps = List.of(UUID.randomUUID().toString(), UUID.randomUUID().toString());
        httpSession.setAttribute("selectedApps", selectedApps);
        String id = UUID.randomUUID().toString();
        UserProfileDto user = UserProfileDto.builder()
                .id(UUID.fromString(id))
                .userType(UserType.EXTERNAL)
                .entraUser(new EntraUserDto())
                .build();
        when(userService.getUserProfileById(id)).thenReturn(Optional.of(user));
        AppDto app1 = AppDto.builder().id(selectedApps.get(0)).name("A1").enabled(true).build();
        AppDto app2 = AppDto.builder().id(selectedApps.get(1)).name("A2").enabled(true).build();
        when(userService.getAppsByUserType(UserType.EXTERNAL)).thenReturn(List.of(app1, app2));
        when(roleAssignmentService.canUserAssignRolesForApp(any(UserProfile.class), any(AppDto.class)))
                .thenReturn(true);

        UserProfile editor = UserProfile.builder().build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(editor);

        // Act
        String view = userController.editUserRolesCheckAnswer(id, null, model, httpSession, authentication);

        // Assert
        assertThat(view).isEqualTo("edit-user-roles-check-answer");
        String backUrl = (String) model.getAttribute("backUrl");
        assertThat(backUrl).endsWith("/roles?selectedAppIndex=1"); // size(2) - 1
    }

    @Test
    void apiBackedUserListDoesNotSendAnActorFirmFilterOrReadLocalUsers() {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        when(loginService.getCurrentEntraUser(any())).thenReturn(EntraUser.builder().id(CURRENT_USER_UUID).build());
        var query = new UserProfileQuery(0, 10, "fullName,asc", "", null, null, null, false, false);
        var page = new PaginatedUsers();
        page.setTotalUsers(2);
        page.setTotalPages(1);
        when(userProfileQueryService.search(query)).thenReturn(page);

        assertThat(userController.displayAllUsers(10, 1, null, null, null, "", false, false, false,
                firmSearchForm, model, session, authentication)).isEqualTo("users");
        assertThat(model.getAttribute("totalUsers")).isEqualTo(2L);
        verify(firmService, never()).getUserFirm(any());
        verify(userService, never()).getPageOfUsersBySearch(any(), anyInt(), anyInt(), any(), any());
    }

    @Test
    void apiBackedProfileUsesReturnedDetailAndExistingManageAccessEntryPoint() {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        UUID id = UUID.fromString(PROFILE_ID);
        var profile = new UserProfileDetailView(id, true, uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL,
                "bob@example.test", "Bob", "Legal Services", "12345", false, null, null, false,
                null, false, false, List.of(), List.of());
        when(userProfileQueryService.getProfile(id)).thenReturn(profile);
        when(accessControlService.canGrantUserAccess(PROFILE_ID)).thenReturn(true);

        assertThat(userController.manageUser(PROFILE_ID, model, session, authentication)).isEqualTo("manage-user-api");
        assertThat(model.getAttribute("profile")).isEqualTo(profile);
        assertThat(model.getAttribute("canGrantUserAccess")).isEqualTo(true);
        verify(userService, never()).getUserProfileById(any());
    }

    @Test
    void apiBackedProfileCombinesAuthorizedLocalDetailsWithApiRolesAndOffices() {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        ReflectionTestUtils.setField(userController, "assignRolesDataApiEnabled", true);
        ReflectionTestUtils.setField(userController, "editUserDetailFeatureEnabled", true);
        UUID id = UUID.fromString(PROFILE_ID);
        var role = new uk.gov.justice.laa.datauserapi.contracts.dto.AppRoleView(null, null, "API service",
                null, "API role", null, false, null, false, null, null, List.of());
        var office = new uk.gov.justice.laa.datauserapi.contracts.dto.OfficeView("OFF123", "FIRM1",
                "AB1 2CD", "API address", null, null, "API city");
        var profile = new UserProfileDetailView(id, true, uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL,
                "api@example.test", "API Name", "API firm", "FIRM1", false, null, null, true,
                null, false, false, List.of(role), List.of(office));
        var entraUser = new EntraUserDto();
        entraUser.setId(UUID.randomUUID().toString());
        entraUser.setFirstName("LocalFirst");
        entraUser.setLastName("LocalLast");
        entraUser.setFullName("LocalFirst LocalLast");
        entraUser.setEnabled(true);
        entraUser.setInvitationStatus(InvitationStatus.VERIFICATION_SUCCESS);
        var localUser = UserProfileDto.builder().id(id).entraUser(entraUser).userType(UserType.EXTERNAL)
                .appRoles(List.of()).offices(List.of()).build();
        when(userProfileQueryService.getProfile(id)).thenReturn(profile);
        when(accessControlService.canAccessUser(PROFILE_ID)).thenReturn(true);
        when(userService.getUserProfileById(PROFILE_ID)).thenReturn(Optional.of(localUser));
        when(userService.calculateSilasStatusForUserProfile(localUser)).thenReturn(UserProfileSilasStatus.COMPLETE);
        when(loginService.getCurrentProfile(authentication)).thenReturn(
                UserProfile.builder().id(UUID.randomUUID()).userType(UserType.INTERNAL).build());
        when(userService.isAccessGranted(PROFILE_ID)).thenReturn(true);
        when(accessControlService.canEditUser(PROFILE_ID)).thenReturn(true);
        when(accessControlService.canEditUserAppRoleAssignments(PROFILE_ID)).thenReturn(true);
        when(accessControlService.authenticatedUserHasPermission(any(Permission.class))).thenAnswer(invocation -> {
            Permission permission = invocation.getArgument(0);
            return permission == Permission.EDIT_USER_DETAILS || permission == Permission.EDIT_USER_OFFICE;
        });
        when(accessControlService.hasCachedExternalRoleAssignmentPermission()).thenReturn(true);

        assertThat(userController.manageUser(PROFILE_ID, model, session, authentication)).isEqualTo("manage-user");
        assertThat(model.getAttribute("profile")).isEqualTo(profile);
        assertThat(model.getAttribute("user")).isEqualTo(localUser);
        model.addAttribute("uiLabels", new UiLabelsProperties());
        model.addAttribute("userDataPermissions", new uk.gov.justice.laa.portal.landingpage.dto.CurrentUserPermissions(
                List.of("EDIT_EXTERNAL_USER", "ASSIGN_EXTERNAL_USER_ROLES")));
        var resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        var servletContext = new MockServletContext();
        var context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
                .buildExchange(new MockHttpServletRequest(servletContext), new MockHttpServletResponse()));
        context.setVariables(model.asMap());
        var html = engine.process("manage-user", Set.of("#main-content"), context);

        assertThat(html).contains("LocalFirst", "LocalLast", "api@example.test", "API Name",
                        "API service", "API role", "API address", "API city", "AB1 2CD", "OFF123",
                        "Edit user", "/admin/users/edit/" + id + "/details",
                        "/admin/users/edit/" + id + "/offices", "/admin/users/manage/" + id + "/assign-roles")
                .doesNotContain("/admin/users/edit/" + id + "/apps", "No services are currently assigned");

        context.setVariable("apiRoleAssignmentEnabled", false);
        context.setVariable("showApiRoleAssignment", false);
        html = engine.process("manage-user", Set.of("#main-content"), context);
        assertThat(html).contains("/admin/users/edit/" + id + "/apps")
                .doesNotContain("/admin/users/manage/" + id + "/assign-roles");

        context.setVariable("userDataPermissions",
                new uk.gov.justice.laa.portal.landingpage.dto.CurrentUserPermissions(List.of()));
        html = engine.process("manage-user", Set.of("#main-content"), context);
        assertThat(html).doesNotContain("/admin/users/edit/" + id + "/details",
                "/admin/users/edit/" + id + "/apps", "/admin/users/edit/" + id + "/offices");
    }

    @ParameterizedTest
    @CsvSource({"true", "false"})
    void apiBackedProfileShowsDeleteLinkOnlyWhenPermitted(boolean canDelete) {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        UUID id = UUID.fromString(PROFILE_ID);
        var profile = new UserProfileDetailView(id, true, uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL,
                "bob@example.test", "Bob", "Legal Services", "12345", false, null, null, false,
                null, false, false, List.of(), List.of());
        when(userProfileQueryService.getProfile(id)).thenReturn(profile);
        when(accessControlService.canDeleteUser(PROFILE_ID)).thenReturn(canDelete);

        final String view = userController.manageUser(PROFILE_ID, model, session, authentication);

        assertThat(model.getAttribute("canDeleteUser")).isEqualTo(canDelete);
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        MockServletContext servletContext = new MockServletContext();
        WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
                .buildExchange(new MockHttpServletRequest(servletContext), new MockHttpServletResponse()));
        context.setVariables(model.asMap());
        String html = engine.process(new TemplateSpec(view, Set.of("#main-content"), TemplateMode.HTML, null), context);
        if (canDelete) {
            assertThat(html).contains("href=\"/admin/users/manage/" + PROFILE_ID + "/delete\"", "Delete user");
        } else {
            assertThat(html).doesNotContain("/delete", "Delete user");
        }
    }

    @Test
    void apiBackedProfileDenialDoesNotFallBackOrExposeAnyProfile() throws Exception {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        when(userProfileQueryService.getProfile(UUID.fromString(PROFILE_ID)))
                .thenThrow(new UserDataApiClientException("denied", 403));

        MockMvcBuilders.standaloneSetup(userController).build()
                .perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/admin/users/manage/" + PROFILE_ID))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/not-authorised"));
        verify(userService, never()).getUserProfileById(any());
        verify(userService, never()).isAccessGranted(any());
        verify(accessControlService, never()).canAccessUser(any());
        verify(accessControlService, never()).canGrantUserAccess(any());
    }

    @Test
    void apiEditDetailsLoadsAccountThenOnlyUpdatesOnConfirmation() throws IOException {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        UUID profileId = UUID.fromString(PROFILE_ID);
        UUID entraId = UUID.randomUUID();
        var profile = new UserProfileDetailView(profileId, true,
                uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL, "old@example.test",
                "Old Name", "Firm", "firm", false, null, null, false, entraId, false, false, List.of(), List.of());
        var account = new UserAccountSummaryView(entraId.toString(), "old@example.test", "Old", "Name",
                null, false, false, null, null, null, 1);
        when(userProfileQueryService.getProfile(profileId)).thenReturn(profile);
        when(userProfileQueryService.getAccount(entraId)).thenReturn(account);
        when(emailValidationService.isValidEmailDomain("new@example.test")).thenReturn(true);
        var testSession = new MockHttpSession();

        assertThat(userController.editUserDetails(PROFILE_ID, model, testSession)).isEqualTo("edit-user-details");
        var loaded = (EditUserDetailsForm) model.getAttribute("editUserDetailsForm");
        assertThat(loaded.getFirstName()).isEqualTo("Old");
        assertThat(loaded.getLastName()).isEqualTo("Name");
        assertThat(loaded.getEmail()).isEqualTo("old@example.test");
        var form = new EditUserDetailsForm();
        form.setFirstName("New");
        form.setLastName("Name");
        form.setEmail("new@example.test");
        var binding = new BeanPropertyBindingResult(form, "editUserDetailsForm");
        assertThat(userController.updateUserDetails(PROFILE_ID, form, binding, testSession, model,
                redirectAttributes, authentication)).endsWith("/details-check-answer");
        verify(userProfileQueryService, never()).updateDetails(any());
        assertThat(userController.apiEditDetailsCheckAnswers(PROFILE_ID, model, testSession))
                .isEqualTo("edit-user-details-check-answer");
        var request = new uk.gov.justice.laa.datauserapi.contracts.request.UpdateUserDetailsRequest(
                entraId, "New", "Name", "new@example.test");
        when(userProfileQueryService.updateDetails(request)).thenReturn(true);
        assertThat(userController.apiEditDetailsConfirm(PROFILE_ID, testSession, redirectAttributes))
                .isEqualTo("redirect:/admin/users/manage/" + PROFILE_ID);
        verify(userProfileQueryService).updateDetails(request);
        verify(redirectAttributes).addFlashAttribute("isEditUserSuccess", true);
        verify(userService, never()).updateUserDetails(any(), any(), any(), any(), any());
        assertThat(userController.apiEditDetailsConfirm(PROFILE_ID, testSession, redirectAttributes))
                .endsWith("/details");
    }

    @Test
    void apiEditDetailsDoesNotConfirmUnrelatedTargetOrReportFailureAsSuccess() throws IOException {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        UUID profileId = UUID.fromString(PROFILE_ID);
        UUID entraId = UUID.randomUUID();
        var profile = new UserProfileDetailView(profileId, true,
                uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL, "old@example.test",
                "Old Name", "Firm", "firm", false, null, null, false, entraId, false, false, List.of(), List.of());
        var account = new UserAccountSummaryView(entraId.toString(), "old@example.test", "Old", "Name",
                null, false, false, null, null, null, 1);
        when(userProfileQueryService.getProfile(profileId)).thenReturn(profile);
        when(userProfileQueryService.getAccount(entraId)).thenReturn(account);
        when(emailValidationService.isValidEmailDomain("new@example.test")).thenReturn(true);
        var testSession = new MockHttpSession();
        var form = new EditUserDetailsForm();
        form.setFirstName("New");
        form.setLastName("Name");
        form.setEmail("new@example.test");
        userController.updateUserDetails(PROFILE_ID, form, new BeanPropertyBindingResult(form, "editUserDetailsForm"),
                testSession, model, redirectAttributes, authentication);
        assertThat(userController.apiEditDetailsConfirm(UUID.randomUUID().toString(), testSession, redirectAttributes))
                .endsWith("/details");
        verify(userProfileQueryService, never()).updateDetails(any());
        when(userProfileQueryService.updateDetails(any())).thenReturn(false);
        assertThat(userController.apiEditDetailsConfirm(PROFILE_ID, testSession, redirectAttributes))
                .isEqualTo("redirect:/admin/users/manage/" + PROFILE_ID);
        verify(redirectAttributes).addFlashAttribute(eq("errorMessage"), anyString());
        verify(redirectAttributes, never()).addFlashAttribute("isEditUserSuccess", true);
    }

    @Test
    void apiEditDetailsDoesNotWriteWhenTargetIdentityChanges() throws IOException {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        UUID profileId = UUID.fromString(PROFILE_ID);
        UUID entraId = UUID.randomUUID();
        var profile = new UserProfileDetailView(profileId, true,
                uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL, "old@example.test",
                "Old Name", "Firm", "firm", false, null, null, false, entraId, false, false, List.of(), List.of());
        var changed = new UserProfileDetailView(profileId, true,
                uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL, "old@example.test",
                "Old Name", "Firm", "firm", false, null, null, false, UUID.randomUUID(), false, false, List.of(), List.of());
        var account = new UserAccountSummaryView(entraId.toString(), "old@example.test", "Old", "Name",
                null, false, false, null, null, null, 1);
        when(userProfileQueryService.getProfile(profileId)).thenReturn(profile, changed);
        when(userProfileQueryService.getAccount(entraId)).thenReturn(account);
        when(emailValidationService.isValidEmailDomain("new@example.test")).thenReturn(true);
        var form = new EditUserDetailsForm();
        form.setFirstName("New");
        form.setLastName("Name");
        form.setEmail("new@example.test");
        var testSession = new MockHttpSession();
        userController.updateUserDetails(PROFILE_ID, form, new BeanPropertyBindingResult(form, "editUserDetailsForm"),
                testSession, model, redirectAttributes, authentication);
        assertThatThrownBy(() -> userController.apiEditDetailsConfirm(PROFILE_ID, testSession, redirectAttributes))
                .isInstanceOf(AccessDeniedException.class);
        verify(userProfileQueryService, never()).updateDetails(any());
        verify(userService, never()).updateUserDetails(any(), any(), any(), any(), any());
    }

    @Test
    void editAccessAppsShowsCandidateAppsGroupedForSelection() {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        ReflectionTestUtils.setField(userController, "assignRolesDataApiEnabled", true);
        UUID id = UUID.fromString(PROFILE_ID);
        var profile = new UserProfileDetailView(id, true, uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL,
                "bob@example.test", "Bob", "Legal Services", "12345", false, null, null, false,
                null, false, false, List.of(), List.of());
        UUID roleId = UUID.randomUUID();
        UUID otherRoleId = UUID.randomUUID();
        var options = List.of(new RoleAssignmentContract.Role(roleId, "Billing Approver", false),
                new RoleAssignmentContract.Role(otherRoleId, "Billing Viewer", false));
        var app = AppDto.builder().id(UUID.randomUUID().toString()).name("Billing").ordinal(0).build();
        var appRoleDto = AppRoleDto.builder().id(roleId.toString()).name("Billing Approver").ordinal(0).app(app).build();
        var otherAppRoleDto = AppRoleDto.builder().id(otherRoleId.toString()).name("Billing Viewer").ordinal(1).app(app).build();
        when(userProfileQueryService.getProfile(id)).thenReturn(profile);
        when(userProfileQueryService.assignableRoles(id)).thenReturn(options);
        when(appRoleService.getByIds(any())).thenReturn(List.of(appRoleDto, otherAppRoleDto));
        MockHttpSession testSession = new MockHttpSession();

        assertThat(userController.editApiRoleAssignmentApps(PROFILE_ID, null, model, testSession))
                .isEqualTo("assign-user-roles-api-apps");
        assertThat(model.getAttribute("assignableRoles")).isEqualTo(options);
        assertThat(model.getAttribute("apps")).isEqualTo(List.of(app));
    }

    @Test
    void editAccessAppsPreSelectsAppsWithAlreadyAssignedRoles() {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        ReflectionTestUtils.setField(userController, "assignRolesDataApiEnabled", true);
        UUID id = UUID.fromString(PROFILE_ID);
        var profile = new UserProfileDetailView(id, true, uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL,
                "bob@example.test", "Bob", "Legal Services", "12345", false, null, null, false,
                null, false, false, List.of(), List.of());
        UUID roleId = UUID.randomUUID();
        var options = List.of(new RoleAssignmentContract.Role(roleId, "Billing Approver", true));
        var app = AppDto.builder().id(UUID.randomUUID().toString()).name("Billing").ordinal(0).build();
        var appRoleDto = AppRoleDto.builder().id(roleId.toString()).name("Billing Approver").ordinal(0).app(app).build();
        when(userProfileQueryService.getProfile(id)).thenReturn(profile);
        when(userProfileQueryService.assignableRoles(id)).thenReturn(options);
        when(appRoleService.getByIds(any())).thenReturn(List.of(appRoleDto));
        MockHttpSession testSession = new MockHttpSession();

        userController.editApiRoleAssignmentApps(PROFILE_ID, null, model, testSession);

        @SuppressWarnings("unchecked")
        var renderedApps = (List<AppDto>) model.getAttribute("apps");
        assertThat(renderedApps).hasSize(1);
        assertThat(renderedApps.getFirst().isSelected()).isTrue();
    }

    @Test
    void editAccessRolesPreSelectsAlreadyAssignedRoleButLeavesItEditable() {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        ReflectionTestUtils.setField(userController, "assignRolesDataApiEnabled", true);
        UUID id = UUID.fromString(PROFILE_ID);
        var profile = new UserProfileDetailView(id, true, uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL,
                "bob@example.test", "Bob", "Legal Services", "12345", false, null, null, false,
                null, false, false, List.of(), List.of());
        UUID assignedRoleId = UUID.randomUUID();
        UUID addableRoleId = UUID.randomUUID();
        UUID secondAddableRoleId = UUID.randomUUID();
        var options = List.of(new RoleAssignmentContract.Role(assignedRoleId, "Billing Approver", true),
                new RoleAssignmentContract.Role(addableRoleId, "Billing Viewer", false),
                new RoleAssignmentContract.Role(secondAddableRoleId, "Billing Admin", false));
        var app = AppDto.builder().id(UUID.randomUUID().toString()).name("Billing").ordinal(0).build();
        var assignedAppRoleDto = AppRoleDto.builder().id(assignedRoleId.toString()).name("Billing Approver")
                .ordinal(0).app(app).build();
        var addableAppRoleDto = AppRoleDto.builder().id(addableRoleId.toString()).name("Billing Viewer")
                .ordinal(1).app(app).build();
        var secondAddableAppRoleDto = AppRoleDto.builder().id(secondAddableRoleId.toString()).name("Billing Admin")
                .ordinal(2).app(app).build();
        when(userProfileQueryService.getProfile(id)).thenReturn(profile);
        when(userProfileQueryService.assignableRoles(id)).thenReturn(options);
        when(appRoleService.getByIds(any())).thenReturn(List.of(assignedAppRoleDto, addableAppRoleDto, secondAddableAppRoleDto));
        MockHttpSession testSession = new MockHttpSession();
        userController.editApiRoleAssignmentApps(PROFILE_ID, null, model, testSession);
        userController.saveApiRoleAssignmentApps(PROFILE_ID, List.of(app.getId()), testSession);

        assertThat(userController.editApiRoleAssignmentRoles(PROFILE_ID, 0, model, testSession))
                .isEqualTo("assign-user-roles-api");

        @SuppressWarnings("unchecked")
        var renderedRoles = (List<AppRoleViewModel>) model.getAttribute("roles");
        var assignedRole = renderedRoles.stream().filter(r -> r.getId().equals(assignedRoleId.toString())).findFirst().orElseThrow();
        var addableRole = renderedRoles.stream().filter(r -> r.getId().equals(addableRoleId.toString())).findFirst().orElseThrow();
        assertThat(assignedRole.isSelected()).isTrue();
        assertThat(assignedRole.isChangeNotAllowed()).isFalse();
        assertThat(addableRole.isSelected()).isFalse();
        assertThat(addableRole.isChangeNotAllowed()).isFalse();
    }

    @Test
    void checkAnswerSubmitSendsBothTheNewlyCheckedRoleAndAnyAlreadyHeldRoleForTheApp() {
        // Guards against a request payload that drops the already-held role: the submitted
        // appRoleIds must include a role the user newly ticked on the roles page, alongside any
        // role they already held for that same app and left ticked.
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        ReflectionTestUtils.setField(userController, "assignRolesDataApiEnabled", true);
        UUID id = UUID.fromString(PROFILE_ID);
        var profile = new UserProfileDetailView(id, true, uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL,
                "bob@example.test", "Bob", "Legal Services", "12345", false, null, null, false,
                null, false, false, List.of(), List.of());
        UUID assignedRoleId = UUID.randomUUID();
        UUID newlySelectedRoleId = UUID.randomUUID();
        UUID notSelectedRoleId = UUID.randomUUID();
        var options = List.of(new RoleAssignmentContract.Role(assignedRoleId, "Billing Approver", true),
                new RoleAssignmentContract.Role(newlySelectedRoleId, "Billing Viewer", false),
                new RoleAssignmentContract.Role(notSelectedRoleId, "Billing Admin", false));
        var app = AppDto.builder().id(UUID.randomUUID().toString()).name("Billing").ordinal(0).build();
        var assignedAppRoleDto = AppRoleDto.builder().id(assignedRoleId.toString()).name("Billing Approver")
                .ordinal(0).app(app).build();
        var newlySelectedAppRoleDto = AppRoleDto.builder().id(newlySelectedRoleId.toString()).name("Billing Viewer")
                .ordinal(1).app(app).build();
        var notSelectedAppRoleDto = AppRoleDto.builder().id(notSelectedRoleId.toString()).name("Billing Admin")
                .ordinal(2).app(app).build();
        when(userProfileQueryService.getProfile(id)).thenReturn(profile);
        when(userProfileQueryService.assignableRoles(id)).thenReturn(options);
        when(appRoleService.getByIds(any())).thenReturn(List.of(assignedAppRoleDto, newlySelectedAppRoleDto, notSelectedAppRoleDto));
        MockHttpSession testSession = new MockHttpSession();
        userController.editApiRoleAssignmentApps(PROFILE_ID, null, model, testSession);
        userController.saveApiRoleAssignmentApps(PROFILE_ID, List.of(app.getId()), testSession);
        userController.editApiRoleAssignmentRoles(PROFILE_ID, 0, model, testSession);

        // Simulate the roles-page form POST: the already-assigned "Billing Approver" checkbox is
        // pre-checked but editable, so a real browser submits it alongside the newly ticked
        // "Billing Viewer" checkbox; "Billing Admin" is left unticked.
        var rolesRedirect = new RedirectAttributesModelMap();
        userController.saveApiRoleAssignmentRoles(PROFILE_ID,
                List.of(assignedRoleId.toString(), newlySelectedRoleId.toString()), 0, testSession, rolesRedirect);

        var checkAnswerRedirect = new RedirectAttributesModelMap();
        assertThat(userController.apiRoleAssignmentCheckAnswerSubmit(PROFILE_ID, testSession, checkAnswerRedirect))
                .isEqualTo("redirect:/admin/users/manage/" + id);

        verify(userProfileQueryService).updateRoles(eq(id), argThat(appsAndRoles -> {
            var roleIds = appsAndRoles.get(UUID.fromString(app.getId()));
            return roleIds != null && roleIds.containsAll(List.of(newlySelectedRoleId, assignedRoleId))
                    && !roleIds.contains(notSelectedRoleId);
        }));
    }

    @Test
    void checkAnswerDisplaysAlreadyAssignedRoleWhenNoNewRoleWasSelected() {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        ReflectionTestUtils.setField(userController, "assignRolesDataApiEnabled", true);
        UUID id = UUID.fromString(PROFILE_ID);
        var profile = new UserProfileDetailView(id, true, uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL,
                "bob@example.test", "Bob", "Legal Services", "12345", false, null, null, false,
                null, false, false, List.of(), List.of());
        UUID assignedRoleId = UUID.randomUUID();
        var options = List.of(new RoleAssignmentContract.Role(assignedRoleId, "Billing Approver", true));
        var app = AppDto.builder().id(UUID.randomUUID().toString()).name("Billing").ordinal(0).build();
        var assignedAppRoleDto = AppRoleDto.builder().id(assignedRoleId.toString()).name("Billing Approver")
                .ordinal(0).app(app).build();
        when(userProfileQueryService.getProfile(id)).thenReturn(profile);
        when(userProfileQueryService.assignableRoles(id)).thenReturn(options);
        when(appRoleService.getByIds(any())).thenReturn(List.of(assignedAppRoleDto));
        MockHttpSession testSession = new MockHttpSession();
        userController.editApiRoleAssignmentApps(PROFILE_ID, null, model, testSession);
        userController.saveApiRoleAssignmentApps(PROFILE_ID, List.of(app.getId()), testSession);
        // The roles page always shows so an already-assigned role can be reviewed/deselected.
        assertThat(userController.editApiRoleAssignmentRoles(PROFILE_ID, 0, model, testSession))
                .isEqualTo("assign-user-roles-api");
        var rolesRedirect = new RedirectAttributesModelMap();
        userController.saveApiRoleAssignmentRoles(PROFILE_ID, List.of(assignedRoleId.toString()), 0, testSession, rolesRedirect);

        assertThat(userController.apiRoleAssignmentCheckAnswer(PROFILE_ID, model, testSession))
                .isEqualTo("assign-user-roles-api-check-answer");

        @SuppressWarnings("unchecked")
        var selectedApps = (List<String>) model.getAttribute("selectedApps");
        assertThat(selectedApps).containsExactly("Billing");
        @SuppressWarnings("unchecked")
        var grouped = (Map<String, List<UserRole>>) model.getAttribute("selectedAppRolesGrouped");
        assertThat(grouped.get("Billing")).singleElement().satisfies(role -> {
            assertThat(role.getRoleName()).isEqualTo("Billing Approver");
            assertThat(role.isAlreadyAssigned()).isTrue();
        });
    }

    @Test
    void checkAnswerOmitsAnAlreadyAssignedRoleThatWasDeselectedOnTheRolesPage() {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        ReflectionTestUtils.setField(userController, "assignRolesDataApiEnabled", true);
        UUID id = UUID.fromString(PROFILE_ID);
        var profile = new UserProfileDetailView(id, true, uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL,
                "bob@example.test", "Bob", "Legal Services", "12345", false, null, null, false,
                null, false, false, List.of(), List.of());
        UUID assignedRoleId = UUID.randomUUID();
        UUID keptRoleId = UUID.randomUUID();
        var options = List.of(new RoleAssignmentContract.Role(assignedRoleId, "Billing Approver", true),
                new RoleAssignmentContract.Role(keptRoleId, "Billing Viewer", true));
        var app = AppDto.builder().id(UUID.randomUUID().toString()).name("Billing").ordinal(0).build();
        var assignedAppRoleDto = AppRoleDto.builder().id(assignedRoleId.toString()).name("Billing Approver")
                .ordinal(0).app(app).build();
        var keptAppRoleDto = AppRoleDto.builder().id(keptRoleId.toString()).name("Billing Viewer")
                .ordinal(1).app(app).build();
        when(userProfileQueryService.getProfile(id)).thenReturn(profile);
        when(userProfileQueryService.assignableRoles(id)).thenReturn(options);
        when(appRoleService.getByIds(any())).thenReturn(List.of(assignedAppRoleDto, keptAppRoleDto));
        MockHttpSession testSession = new MockHttpSession();
        userController.editApiRoleAssignmentApps(PROFILE_ID, null, model, testSession);
        userController.saveApiRoleAssignmentApps(PROFILE_ID, List.of(app.getId()), testSession);
        userController.editApiRoleAssignmentRoles(PROFILE_ID, 0, model, testSession);

        // Admin unchecks the already-assigned "Billing Approver" role, keeping only "Billing Viewer".
        var rolesRedirect = new RedirectAttributesModelMap();
        userController.saveApiRoleAssignmentRoles(PROFILE_ID, List.of(keptRoleId.toString()), 0, testSession, rolesRedirect);

        assertThat(userController.apiRoleAssignmentCheckAnswer(PROFILE_ID, model, testSession))
                .isEqualTo("assign-user-roles-api-check-answer");

        @SuppressWarnings("unchecked")
        var grouped = (Map<String, List<UserRole>>) model.getAttribute("selectedAppRolesGrouped");
        assertThat(grouped.get("Billing")).singleElement().satisfies(role ->
                assertThat(role.getRoleName()).isEqualTo("Billing Viewer"));
    }

    @Test
    void checkAnswerSubmitResendsAlreadyAssignedRolesWhenNoNewRoleWasSelected() {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        ReflectionTestUtils.setField(userController, "assignRolesDataApiEnabled", true);
        UUID id = UUID.fromString(PROFILE_ID);
        var profile = new UserProfileDetailView(id, true, uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL,
                "bob@example.test", "Bob", "Legal Services", "12345", false, null, null, false,
                null, false, false, List.of(), List.of());
        UUID assignedRoleId = UUID.randomUUID();
        var options = List.of(new RoleAssignmentContract.Role(assignedRoleId, "Billing Approver", true));
        var app = AppDto.builder().id(UUID.randomUUID().toString()).name("Billing").ordinal(0).build();
        var assignedAppRoleDto = AppRoleDto.builder().id(assignedRoleId.toString()).name("Billing Approver")
                .ordinal(0).app(app).build();
        when(userProfileQueryService.getProfile(id)).thenReturn(profile);
        when(userProfileQueryService.assignableRoles(id)).thenReturn(options);
        when(appRoleService.getByIds(any())).thenReturn(List.of(assignedAppRoleDto));
        MockHttpSession testSession = new MockHttpSession();
        userController.editApiRoleAssignmentApps(PROFILE_ID, null, model, testSession);
        userController.saveApiRoleAssignmentApps(PROFILE_ID, List.of(app.getId()), testSession);
        userController.editApiRoleAssignmentRoles(PROFILE_ID, 0, model, testSession);
        // Simulate confirming the roles page with the already-assigned checkbox left ticked.
        var rolesRedirect = new RedirectAttributesModelMap();
        userController.saveApiRoleAssignmentRoles(PROFILE_ID, List.of(assignedRoleId.toString()), 0, testSession, rolesRedirect);

        var redirect = new RedirectAttributesModelMap();
        assertThat(userController.apiRoleAssignmentCheckAnswerSubmit(PROFILE_ID, testSession, redirect))
                .isEqualTo("redirect:/admin/users/manage/" + id);
        verify(userProfileQueryService).updateRoles(id, Map.of(UUID.fromString(app.getId()), Set.of(assignedRoleId)));
    }

    @Test
    void checkAnswerSubmitRemovesRolesForAnAppThatWasDeselectedOnTheAppsStep() {
        // Guards against the additive-only bug: deselecting an app the profile already had access to
        // must actually revoke that app's roles via update-app-roles, not silently leave them in place.
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        ReflectionTestUtils.setField(userController, "assignRolesDataApiEnabled", true);
        UUID id = UUID.fromString(PROFILE_ID);
        var profile = new UserProfileDetailView(id, true, uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL,
                "bob@example.test", "Bob", "Legal Services", "12345", false, null, null, false,
                null, false, false, List.of(), List.of());
        UUID keptAssignedRoleId = UUID.randomUUID();
        UUID removedAssignedRoleId = UUID.randomUUID();
        var options = List.of(new RoleAssignmentContract.Role(keptAssignedRoleId, "Billing Approver", true),
                new RoleAssignmentContract.Role(removedAssignedRoleId, "Reporting Viewer", true));
        var keptApp = AppDto.builder().id(UUID.randomUUID().toString()).name("Billing").ordinal(0).build();
        var removedApp = AppDto.builder().id(UUID.randomUUID().toString()).name("Reporting").ordinal(1).build();
        var keptAppRoleDto = AppRoleDto.builder().id(keptAssignedRoleId.toString()).name("Billing Approver")
                .ordinal(0).app(keptApp).build();
        var removedAppRoleDto = AppRoleDto.builder().id(removedAssignedRoleId.toString()).name("Reporting Viewer")
                .ordinal(0).app(removedApp).build();
        when(userProfileQueryService.getProfile(id)).thenReturn(profile);
        when(userProfileQueryService.assignableRoles(id)).thenReturn(options);
        when(appRoleService.getByIds(any())).thenReturn(List.of(keptAppRoleDto, removedAppRoleDto));
        MockHttpSession testSession = new MockHttpSession();
        userController.editApiRoleAssignmentApps(PROFILE_ID, null, model, testSession);
        // Only "Billing" stays selected; "Reporting" - previously granted - is deselected here.
        userController.saveApiRoleAssignmentApps(PROFILE_ID, List.of(keptApp.getId()), testSession);
        userController.editApiRoleAssignmentRoles(PROFILE_ID, 0, model, testSession);
        // Confirm the roles page for "Billing" with its already-assigned role left ticked.
        var rolesRedirect = new RedirectAttributesModelMap();
        userController.saveApiRoleAssignmentRoles(PROFILE_ID, List.of(keptAssignedRoleId.toString()), 0, testSession, rolesRedirect);

        var redirect = new RedirectAttributesModelMap();
        assertThat(userController.apiRoleAssignmentCheckAnswerSubmit(PROFILE_ID, testSession, redirect))
                .isEqualTo("redirect:/admin/users/manage/" + id);
        verify(userProfileQueryService).updateRoles(id, Map.of(
                UUID.fromString(keptApp.getId()), Set.of(keptAssignedRoleId),
                UUID.fromString(removedApp.getId()), Set.of()));
    }

    @Test
    void checkAnswerSubmitRemovesAnIndividualRoleDeselectedWithinAKeptApp() {
        // Guards against the complementary bug: unchecking a single already-granted role on the
        // roles page (while keeping the app itself and its other roles selected) must actually
        // remove that one role via update-app-roles, not silently resurrect it.
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        ReflectionTestUtils.setField(userController, "assignRolesDataApiEnabled", true);
        UUID id = UUID.fromString(PROFILE_ID);
        var profile = new UserProfileDetailView(id, true, uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL,
                "bob@example.test", "Bob", "Legal Services", "12345", false, null, null, false,
                null, false, false, List.of(), List.of());
        UUID keptRoleId = UUID.randomUUID();
        UUID removedRoleId = UUID.randomUUID();
        var options = List.of(new RoleAssignmentContract.Role(keptRoleId, "Billing Approver", true),
                new RoleAssignmentContract.Role(removedRoleId, "Billing Viewer", true));
        var app = AppDto.builder().id(UUID.randomUUID().toString()).name("Billing").ordinal(0).build();
        var keptAppRoleDto = AppRoleDto.builder().id(keptRoleId.toString()).name("Billing Approver")
                .ordinal(0).app(app).build();
        var removedAppRoleDto = AppRoleDto.builder().id(removedRoleId.toString()).name("Billing Viewer")
                .ordinal(1).app(app).build();
        when(userProfileQueryService.getProfile(id)).thenReturn(profile);
        when(userProfileQueryService.assignableRoles(id)).thenReturn(options);
        when(appRoleService.getByIds(any())).thenReturn(List.of(keptAppRoleDto, removedAppRoleDto));
        MockHttpSession testSession = new MockHttpSession();
        userController.editApiRoleAssignmentApps(PROFILE_ID, null, model, testSession);
        userController.saveApiRoleAssignmentApps(PROFILE_ID, List.of(app.getId()), testSession);
        userController.editApiRoleAssignmentRoles(PROFILE_ID, 0, model, testSession);
        // Simulate unchecking "Billing Viewer" on the roles page while leaving "Billing Approver" ticked.
        var rolesRedirect = new RedirectAttributesModelMap();
        userController.saveApiRoleAssignmentRoles(PROFILE_ID, List.of(keptRoleId.toString()), 0, testSession, rolesRedirect);

        var redirect = new RedirectAttributesModelMap();
        assertThat(userController.apiRoleAssignmentCheckAnswerSubmit(PROFILE_ID, testSession, redirect))
                .isEqualTo("redirect:/admin/users/manage/" + id);
        verify(userProfileQueryService).updateRoles(id, Map.of(UUID.fromString(app.getId()), Set.of(keptRoleId)));
    }

    @Test
    void editAccessUsesTargetAwareRoleOptions() {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        ReflectionTestUtils.setField(userController, "assignRolesDataApiEnabled", true);
        UUID id = UUID.fromString(PROFILE_ID);
        var profile = new UserProfileDetailView(id, true, uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL,
                "bob@example.test", "Bob", "Legal Services", "12345", false, null, null, false,
                null, false, false, List.of(), List.of());
        UUID roleId = UUID.randomUUID();
        UUID otherRoleId = UUID.randomUUID();
        var options = List.of(new RoleAssignmentContract.Role(roleId, "Billing Approver", false),
                new RoleAssignmentContract.Role(otherRoleId, "Billing Viewer", false));
        var app = AppDto.builder().id(UUID.randomUUID().toString()).name("Billing").ordinal(0).build();
        var appRoleDto = AppRoleDto.builder().id(roleId.toString()).name("Billing Approver").ordinal(0).app(app).build();
        var otherAppRoleDto = AppRoleDto.builder().id(otherRoleId.toString()).name("Billing Viewer").ordinal(1).app(app).build();
        when(userProfileQueryService.getProfile(id)).thenReturn(profile);
        when(userProfileQueryService.assignableRoles(id)).thenReturn(options);
        when(appRoleService.getByIds(any())).thenReturn(List.of(appRoleDto, otherAppRoleDto));
        MockHttpSession testSession = new MockHttpSession();
        userController.editApiRoleAssignmentApps(PROFILE_ID, null, model, testSession);
        userController.saveApiRoleAssignmentApps(PROFILE_ID, List.of(app.getId()), testSession);

        assertThat(userController.editApiRoleAssignmentRoles(PROFILE_ID, 0, model, testSession))
                .isEqualTo("assign-user-roles-api");
        assertThat(model.getAttribute("currentApp")).isEqualTo(app);
    }

    @Test
    void editAccessAlwaysShowsRolesPageEvenWithASingleAddableRole() {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        ReflectionTestUtils.setField(userController, "assignRolesDataApiEnabled", true);
        UUID id = UUID.fromString(PROFILE_ID);
        var profile = new UserProfileDetailView(id, true, uk.gov.justice.laa.datauserapi.contracts.domain.UserType.EXTERNAL,
                "bob@example.test", "Bob", "Legal Services", "12345", false, null, null, false,
                null, false, false, List.of(), List.of());
        UUID roleId = UUID.randomUUID();
        var options = List.of(new RoleAssignmentContract.Role(roleId, "Billing Approver", false));
        var app = AppDto.builder().id(UUID.randomUUID().toString()).name("Billing").ordinal(0).build();
        var appRoleDto = AppRoleDto.builder().id(roleId.toString()).name("Billing Approver").ordinal(0).app(app).build();
        when(userProfileQueryService.getProfile(id)).thenReturn(profile);
        when(userProfileQueryService.assignableRoles(id)).thenReturn(options);
        when(appRoleService.getByIds(any())).thenReturn(List.of(appRoleDto));
        MockHttpSession testSession = new MockHttpSession();
        userController.editApiRoleAssignmentApps(PROFILE_ID, null, model, testSession);
        userController.saveApiRoleAssignmentApps(PROFILE_ID, List.of(app.getId()), testSession);

        assertThat(userController.editApiRoleAssignmentRoles(PROFILE_ID, 0, model, testSession))
                .isEqualTo("assign-user-roles-api");
    }

    @Test
    void saveAccessStoresSelectionAndMovesToCheckAnswers() {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        ReflectionTestUtils.setField(userController, "assignRolesDataApiEnabled", true);
        UUID id = UUID.fromString(PROFILE_ID);
        UUID role = UUID.randomUUID();
        var redirect = new RedirectAttributesModelMap();
        MockHttpSession testSession = new MockHttpSession();
        var app = AppDto.builder().id(UUID.randomUUID().toString()).name("Billing").ordinal(0).build();
        testSession.setAttribute("apiRoleAssignmentProfileId", id);
        testSession.setAttribute("apiRoleAssignmentApps", List.of(app));

        assertThat(userController.saveApiRoleAssignmentRoles(PROFILE_ID, List.of(role.toString()), 0, testSession, redirect))
                .isEqualTo("redirect:/admin/users/manage/" + id + "/assign-roles/check-answer");
        verify(userProfileQueryService, never()).updateRoles(any(), any());
        verify(userProfileQueryService, never()).assignableRoles(any());
    }

    @Test
    void checkAnswerSubmitDelegatesToCommandAndDoesNotUseOptionsAsAuthorization() {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        ReflectionTestUtils.setField(userController, "assignRolesDataApiEnabled", true);
        UUID id = UUID.fromString(PROFILE_ID);
        UUID role = UUID.randomUUID();
        var redirect = new RedirectAttributesModelMap();
        MockHttpSession testSession = new MockHttpSession();
        var app = AppDto.builder().id(UUID.randomUUID().toString()).name("Billing").ordinal(0).build();
        testSession.setAttribute("apiRoleAssignmentProfileId", id);
        testSession.setAttribute("apiRoleAssignmentApps", List.of(app));
        testSession.setAttribute("apiRoleAssignmentSelectedRoles", Map.of(0, List.of(role.toString())));

        assertThat(userController.apiRoleAssignmentCheckAnswerSubmit(PROFILE_ID, testSession, redirect))
                .isEqualTo("redirect:/admin/users/manage/" + id);
        assertThat(redirect.getFlashAttributes()).containsKey("roleAssignmentSuccess");
        verify(userProfileQueryService).updateRoles(id, Map.of(UUID.fromString(app.getId()), Set.of(role)));
        verify(userProfileQueryService, never()).assignableRoles(any());
    }

    @Test
    void checkAnswerSubmitRejectsSessionBelongingToDifferentProfile() {
        ReflectionTestUtils.setField(userController, "manageUsersDataApiEnabled", true);
        ReflectionTestUtils.setField(userController, "assignRolesDataApiEnabled", true);
        UUID id = UUID.fromString(PROFILE_ID);
        UUID role = UUID.randomUUID();
        var redirect = new RedirectAttributesModelMap();
        MockHttpSession testSession = new MockHttpSession();
        // Wizard state belongs to a different profile than the one in the URL - e.g. a second tab or a
        // hand-edited URL - so it must not be applied to this profile.
        testSession.setAttribute("apiRoleAssignmentProfileId", UUID.randomUUID());
        testSession.setAttribute("apiRoleAssignmentSelectedRoles", Map.of(0, List.of(role.toString())));

        assertThat(userController.apiRoleAssignmentCheckAnswerSubmit(PROFILE_ID, testSession, redirect))
                .isEqualTo("redirect:/admin/users/manage/" + id + "/assign-roles");
        verify(userProfileQueryService, never()).updateRoles(any(), any());
    }

    @Test
    void displayAllUsers() {
        PaginatedUsers paginatedUsers = new PaginatedUsers();
        paginatedUsers.setUsers(new ArrayList<>());
        paginatedUsers.setNextPageLink("nextPageLink");
        paginatedUsers.setPreviousPageLink("previousPageLink");
        paginatedUsers.setTotalUsers(100);
        paginatedUsers.setTotalPages(10);
        EntraUser entraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        when(loginService.getCurrentEntraUser(any())).thenReturn(entraUser);
        when(userService.isInternal(any(UUID.class))).thenReturn(false);
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(false);
        when(session.getAttribute("successMessage")).thenReturn(null);
        when(session.getAttribute("firmSearchForm")).thenReturn(null);
        FirmDto firmDto = new FirmDto();
        firmDto.setId(UUID.randomUUID());
        when(firmService.getUserFirm(any())).thenReturn(Optional.of(firmDto));
        when(userService.getPageOfUsersBySearch(any(UserSearchCriteria.class), anyInt(), anyInt(), any(),
                any())).thenReturn(paginatedUsers);

        String view = userController.displayAllUsers(10, 1, null, null, null, "", false, false, false,
                firmSearchForm,
                model,
                session,
                authentication);

        assertThat(view).isEqualTo("users");
        assertThat(model.getAttribute("users")).isEqualTo(paginatedUsers.getUsers());
        assertThat(model.getAttribute("requestedPageSize")).isEqualTo(10);
        assertThat(model.getAttribute("page")).isEqualTo(1);
        assertThat(model.getAttribute("totalUsers")).isEqualTo(100L);
        assertThat(model.getAttribute("totalPages")).isEqualTo(10);
    }

    @Test
    void givenUsersExist_whenDisplayAllUsers_thenPopulatesModelAndReturnsUsersView() {
        // Arrange
        PaginatedUsers mockPaginatedUsers = new PaginatedUsers();
        UserSearchResultsDto userSearchResultsDto1 = new UserSearchResultsDto(UUID.randomUUID(), true,
                UserType.EXTERNAL,
                UUID.randomUUID(), UserProfileStatus.COMPLETE, UserProfileSilasStatus.NO_ACCESS_ASSIGNED, false, "Test", "User",
                "Test User",
                "test@example.com", SilasAccountStatus.ACTIVE, "Test Firm", InvitationStatus.INVITE_SENT, true, true);
        UserSearchResultsDto userSearchResultsDto2 = new UserSearchResultsDto(UUID.randomUUID(), true,
                UserType.EXTERNAL,
                UUID.randomUUID(), UserProfileStatus.COMPLETE, UserProfileSilasStatus.COMPLETE, false, "Test", "User",
                "Test User",
                "test@example.com", SilasAccountStatus.ACTIVE, "Test Firm", InvitationStatus.INVITE_SENT, true, true);
        mockPaginatedUsers.setUsers(List.of(userSearchResultsDto1, userSearchResultsDto2));
        mockPaginatedUsers.setNextPageLink("nextLink123");
        mockPaginatedUsers.setPreviousPageLink("prevLink456");
        FirmDto firmDto = new FirmDto();
        firmDto.setId(UUID.randomUUID());
        when(firmService.getUserFirm(any())).thenReturn(Optional.of(firmDto));
        when(loginService.getCurrentEntraUser(any())).thenReturn(EntraUser.builder().id(UUID.randomUUID()).build());
        when(userService.isInternal(any(UUID.class))).thenReturn(false);
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(false);
        when(session.getAttribute("successMessage")).thenReturn(null);
        when(session.getAttribute("firmSearchForm")).thenReturn(null);
        when(userService.getPageOfUsersBySearch(any(UserSearchCriteria.class), anyInt(), anyInt(), any(),
                any())).thenReturn(mockPaginatedUsers);

        // Act
        String viewName = userController.displayAllUsers(10, 1, null, null, null,
                "", false, false, false, firmSearchForm, model, session, authentication);

        // Assert
        assertThat(viewName).isEqualTo("users");
        assertThat(model.getAttribute("users")).isEqualTo(mockPaginatedUsers.getUsers());
        assertThat(model.getAttribute("userProfileStatusClasses")).isEqualTo(Map.of(
                "ACTIVATION_REQUIRED", "govuk-tag--grey",
                "UNKNOWN", "govuk-tag--grey",
                "COMPLETE", "govuk-tag--green",
                "NO_ACCESS_ASSIGNED", "govuk-tag--yellow",
                "NO_FIRMS_LINKED", "govuk-tag--orange"));
        assertThat(model.getAttribute("requestedPageSize")).isEqualTo(10);
        verify(userService).getPageOfUsersBySearch(any(UserSearchCriteria.class),
                eq(1), eq(10), anyString(), anyString());
    }

    @Test
    void editUser() {
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setFullName("Test User");

        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .build();

        List<AppRoleDto> roles = List.of(new AppRoleDto());

        when(userService.getUserProfileById(anyString())).thenReturn(Optional.of(userProfile));
        when(userService.getUserAppRolesByUserId(anyString())).thenReturn(roles);

        String view = userController.editUser("userId", model);

        assertThat(view).isEqualTo("edit-user");
        assertThat(model.getAttribute("user")).isEqualTo(userProfile);
    }

    @Test
    void givenNoUsers_whenDisplayAllUsers_thenReturnsEmptyListInModel() {
        // Arrange
        PaginatedUsers mockPaginatedUsers = new PaginatedUsers();
        mockPaginatedUsers.setUsers(new ArrayList<>());
        mockPaginatedUsers.setNextPageLink(null);
        mockPaginatedUsers.setPreviousPageLink(null);
        FirmDto firmDto = new FirmDto();
        firmDto.setId(UUID.randomUUID());
        when(firmService.getUserFirm(any())).thenReturn(Optional.of(firmDto));
        when(userService.getPageOfUsersBySearch(any(UserSearchCriteria.class), anyInt(), anyInt(),
                any(), any())).thenReturn(mockPaginatedUsers);
        when(loginService.getCurrentEntraUser(any())).thenReturn(EntraUser.builder().id(UUID.randomUUID()).build());
        when(userService.isInternal(any(UUID.class))).thenReturn(false);
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(false);
        when(session.getAttribute("successMessage")).thenReturn(null);
        when(session.getAttribute("firmSearchForm")).thenReturn(null);
        // Act
        String viewName = userController.displayAllUsers(10, 1, null, null, null, null, false, false, false,
                firmSearchForm,
                model, session,
                authentication);

        // Assert
        assertThat(viewName).isEqualTo("users");
        assertThat(model.getAttribute("users")).isEqualTo(new ArrayList<>());
        verify(userService).getPageOfUsersBySearch(any(UserSearchCriteria.class), eq(1), eq(10), anyString(),
                anyString());
    }

    @Test
    void testDisplayAllUsersSearchesUsersWithSortWhenSearchTermIswhen() {
        // Arrange
        PaginatedUsers mockPaginatedUsers = new PaginatedUsers();
        mockPaginatedUsers.setUsers(new ArrayList<>());
        when(userService.getPageOfUsersBySearch(any(UserSearchCriteria.class), anyInt(), anyInt(),
                any(), any())).thenReturn(mockPaginatedUsers);
        FirmDto firmDto = new FirmDto();
        firmDto.setId(UUID.randomUUID());
        when(firmService.getUserFirm(any())).thenReturn(Optional.of(firmDto));
        when(loginService.getCurrentEntraUser(any())).thenReturn(EntraUser.builder().build());
        // Act
        String viewName = userController.displayAllUsers(10, 1, "firstName", null, null, "", false, false, false,
                firmSearchForm, model,
                session,
                authentication);

        // Assert
        assertThat(viewName).isEqualTo("users");
        assertThat(model.getAttribute("users")).isEqualTo(new ArrayList<>());
        verify(userService).getPageOfUsersBySearch(any(UserSearchCriteria.class), eq(1), eq(10),
                eq("firstName"), anyString());
    }

    @Test
    void testDisplayAllUsersDoesNotSearchUsersWhenSearchTermIsEmpty() {
        // Arrange
        PaginatedUsers mockPaginatedUsers = new PaginatedUsers();
        mockPaginatedUsers.setUsers(new ArrayList<>());
        when(loginService.getCurrentEntraUser(any())).thenReturn(EntraUser.builder().id(UUID.randomUUID()).build());
        when(userService.isInternal(any(UUID.class))).thenReturn(false);
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(false);
        when(session.getAttribute("successMessage")).thenReturn(null);
        when(session.getAttribute("firmSearchForm")).thenReturn(null);
        FirmDto firmDto = new FirmDto();
        firmDto.setId(UUID.randomUUID());
        when(firmService.getUserFirm(any())).thenReturn(Optional.of(firmDto));
        when(userService.getPageOfUsersBySearch(any(), anyInt(), anyInt(),
                any(), any())).thenReturn(mockPaginatedUsers);

        // Act
        String viewName = userController.displayAllUsers(10, 1, "firstname", "desc", null, "",
                false, false, false, firmSearchForm, model, session, authentication);

        // Assert
        assertThat(viewName).isEqualTo("users");
        assertThat(model.getAttribute("users")).isEqualTo(new ArrayList<>());
        verify(userService).getPageOfUsersBySearch(any(UserSearchCriteria.class),
                eq(1), eq(10), eq("firstname"), eq("desc"));
    }

    @Test
    void displayAllUsers_withBackButtonTrue_shouldRestoreFiltersFromSession() {
        PaginatedUsers paginatedUsers = new PaginatedUsers();
        paginatedUsers.setUsers(new ArrayList<>());

        Map<String, Object> existingFilters = new HashMap<>();
        existingFilters.put("size", 25);
        existingFilters.put("page", 3);
        existingFilters.put("sort", "lastName");
        existingFilters.put("direction", "desc");
        existingFilters.put("search", "test@example.com");
        existingFilters.put("usertype", "external");
        existingFilters.put("showFirmAdmins", true);
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("userListFilters", existingFilters);

        EntraUser entraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        when(loginService.getCurrentEntraUser(any())).thenReturn(entraUser);
        when(userService.isInternal(any(UUID.class))).thenReturn(false);
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(false);
        FirmDto firmDto = new FirmDto();
        firmDto.setId(UUID.randomUUID());
        when(firmService.getUserFirm(any())).thenReturn(Optional.of(firmDto));
        when(userService.getPageOfUsersBySearch(any(), anyInt(), anyInt(), any(), any()))
                .thenReturn(paginatedUsers);

        // backButton is true, no new filter parameters provided
        String view = userController.displayAllUsers(10, 1, null, null, null, "", false,
                true, false, firmSearchForm, model, testSession, authentication);

        assertThat(view).isEqualTo("users");
        // Verify filters were restored from session
        verify(userService).getPageOfUsersBySearch(any(), eq(3), eq(25), eq("lastName"), eq("desc"));
    }

    @Test
    void givenValidUserId_whenEditUser_thenFetchesUserAndReturnsEditView() {
        // Arrange
        String userId = "123e4567-e89b-12d3-a456-426614174000";
        UserProfileDto mockUser = new UserProfileDto();
        mockUser.setId(UUID.fromString(userId));
        // Create EntraUserDto with fullName
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setFullName("Test User");
        mockUser.setEntraUser(entraUser);

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(mockUser));
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());

        // Act
        String viewName = userController.editUser(userId, model);

        // Assert
        assertThat(viewName).isEqualTo("edit-user");
        assertThat(model.getAttribute("user")).isEqualTo(mockUser);
        verify(userService).getUserProfileById(userId);
    }

    @Test
    void givenInvalidUserId_whenEditUser_thenReturnsEditViewWithErrorOrRedirect() {

        // Arrange
        String userId = "invalid-user";
        when(userService.getUserProfileById(userId)).thenReturn(Optional.empty());

        // Act
        String viewName = userController.editUser(userId, model);

        assertThat(viewName).isEqualTo("edit-user");
        verify(userService).getUserProfileById(userId);
    }

    @Test
    void manageUser_shouldAddUserAndLastLoggedInToModelAndReturnManageUserView() {
        // Arrange
        // Given - Editor is an Internal user
        EntraUser editorEntraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        UserProfile editorUserProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .entraUser(editorEntraUser)
                .appRoles(Set.of())
                .offices(Set.of())
                .userType(UserType.INTERNAL)
                .build();
        String userId = UUID.randomUUID().toString();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);
        entraUser.setFullName("Managed User");

        AppRoleDto appRoleDto = AppRoleDto.builder().app(AppDto.builder().enabled(true).build()).build();
        UserProfileDto mockUser = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .appRoles(List.of(appRoleDto))
                .offices(List.of(OfficeDto.builder()
                        .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440001"))
                        .code("Test Office")
                        .address(OfficeDto.AddressDto.builder().addressLine1("Test Address").build())
                        .build()))
                .userType(UserType.EXTERNAL)
                .build();

        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(mockUser));
        when(userService.calculateSilasStatusForUserProfile(any(UserProfileDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);

        // Act
        String view = userController.manageUser(userId, model, session, authentication);

        // Assert
        assertThat(view).isEqualTo("manage-user");
        assertThat(model.getAttribute("user")).isEqualTo(mockUser);
        StatusTagClassUtil statusTagClassUtil = new StatusTagClassUtil();
        assertThat(model.getAttribute("userProfileStatusClasses")).isEqualTo(statusTagClassUtil.userProfileStatusClasses());
        assertThat(model.getAttribute("accountStatusClasses")).isEqualTo(statusTagClassUtil.accountStatusClasses());
        assertThat(model.getAttribute("reactivationRequestStatusClasses"))
                .isEqualTo(statusTagClassUtil.reactivationRequestStatusClasses());
        assertThat(model.getAttribute("hasFilters")).isEqualTo(false);
        assertThat(model.getAttribute("canViewAllProfiles")).isEqualTo(false);
        assertThat(model.getAttribute("showEditButton")).isEqualTo(false);
        verify(userService).getUserProfileById(userId);
    }

    @Test
    void manageUser_shouldSetSilasUserTypeToInternalForInternalUser() {
        AppRoleDto providerAdminRole = AppRoleDto.builder()
                .name(FIRM_USER_MANAGER.getDescription())
                .app(AppDto.builder().enabled(true).build())
                .build();

        assertSilasUserType(true, true, List.of(providerAdminRole), "Internal");
    }

    @Test
    void manageUser_shouldSetSilasUserTypeToThirdPartyForMultiFirmUser() {
        AppRoleDto providerAdminRole = AppRoleDto.builder()
                .name(FIRM_USER_MANAGER.getDescription())
                .app(AppDto.builder().enabled(true).build())
                .build();

        assertSilasUserType(false, true, List.of(providerAdminRole), "3rd Party");
    }

    @Test
    void manageUser_shouldSetSilasUserTypeToFirmAdminForProviderAdmin() {
        AppRoleDto providerAdminRole = AppRoleDto.builder()
                .name(FIRM_USER_MANAGER.getDescription())
                .app(AppDto.builder().enabled(true).build())
                .build();

        assertSilasUserType(false, false, List.of(providerAdminRole), "Provider Admin");
    }

    @Test
    void manageUser_shouldSetSilasUserTypeToProviderByDefault() {
        assertSilasUserType(false, false, null, "Provider");
    }

    private void assertSilasUserType(boolean internalUser, boolean multiFirmUser,
            List<AppRoleDto> appRoles, String expectedUserType) {
        String userId = UUID.randomUUID().toString();
        EntraUserDto entraUser = EntraUserDto.builder()
                .id(userId)
                .fullName("Managed User")
                .multiFirmUser(multiFirmUser)
                .enabled(true)
                .build();
        UserProfileDto managedUser = UserProfileDto.builder()
                .id(UUID.randomUUID())
                .entraUser(entraUser)
                .appRoles(appRoles)
                .userType(internalUser ? UserType.INTERNAL : UserType.EXTERNAL)
                .build();
        UserProfile editorUser = UserProfile.builder()
                .id(UUID.randomUUID())
                .userType(UserType.INTERNAL)
                .build();

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(managedUser));
        when(userService.calculateSilasStatusForUserProfile(managedUser))
                .thenReturn(UserProfileSilasStatus.COMPLETE);
        when(userService.isInternal(userId)).thenReturn(internalUser);
        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUser);

        String view = userController.manageUser(userId, model, session, authentication);

        assertThat(view).isEqualTo("manage-user");
        assertThat(model.getAttribute("silasUserType")).isEqualTo(expectedUserType);
    }

    @Test
    void manageUser_shouldSeeEditButtonExternalUserAdmin() {
        // Arrange
        // Given - Editor is an Internal user
        EntraUser editorEntraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        UserProfile editorUserProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .entraUser(editorEntraUser)
                .appRoles(Set.of())
                .offices(Set.of())
                .userType(UserType.EXTERNAL)
                .build();
        String userId = UUID.randomUUID().toString();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);
        entraUser.setFullName("External User Admin");

        AppRoleDto appRoleDto = AppRoleDto.builder().app(AppDto.builder().enabled(true).build()).build();
        UserProfileDto mockUser = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .appRoles(List.of(appRoleDto))
                .offices(List.of(OfficeDto.builder()
                        .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440001"))
                        .code("Test Office")
                        .address(OfficeDto.AddressDto.builder().addressLine1("Test Address").build())
                        .build()))
                .userType(UserType.EXTERNAL)
                .build();

        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(mockUser));
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(false);
        when(accessControlService.authenticatedUserHasPermission(eq(Permission.EDIT_USER_DETAILS))).thenReturn(true);
        userController.editUserDetailFeatureEnabled = true;
        when(userService.calculateSilasStatusForUserProfile(any(UserProfileDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);
        // Act
        String view = userController.manageUser(userId, model, session, authentication);

        // Assert
        assertThat(view).isEqualTo("manage-user");
        assertThat(model.getAttribute("user")).isEqualTo(mockUser);
        assertThat(model.getAttribute("hasFilters")).isEqualTo(false);
        assertThat(model.getAttribute("canViewAllProfiles")).isEqualTo(false);
        assertThat(model.getAttribute("showEditButton")).isEqualTo(true);
        verify(userService).getUserProfileById(userId);
    }

    @Test
    void manageUser_shouldAddActiveFiltersToModelWhenFiltersArePresent() {
        // Arrange
        String userId = UUID.randomUUID().toString();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);
        entraUser.setFullName("Managed User");

        Map<String, Object> nonDefaultUserListFilters = new HashMap<>();
        nonDefaultUserListFilters.put("search", "test");
        nonDefaultUserListFilters.put("usertype", UserType.INTERNAL.toString());
        nonDefaultUserListFilters.put("sort", "userProfileStatus");
        nonDefaultUserListFilters.put("direction", "asc");
        nonDefaultUserListFilters.put("showFirmAdmins", true);
        nonDefaultUserListFilters.put("showMultiFirmUsers", true);
        nonDefaultUserListFilters.put("size", 5);
        nonDefaultUserListFilters.put("page", 3);
        nonDefaultUserListFilters.put("firmSearchForm",
                FirmSearchForm.builder().firmSearch("test").selectedFirmId(UUID.randomUUID()).build());

        AppRoleDto appRoleDto = AppRoleDto.builder().app(AppDto.builder().enabled(true).build()).build();
        UserProfileDto mockUser = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .appRoles(List.of(appRoleDto))
                .offices(List.of(OfficeDto.builder()
                        .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440001"))
                        .code("Test Office")
                        .address(OfficeDto.AddressDto.builder().addressLine1("Test Address").build())
                        .build()))
                .userType(UserType.EXTERNAL)
                .build();

        // Given - Editor is an Internal user
        EntraUser editorEntraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        UserProfile editorUserProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .entraUser(editorEntraUser)
                .appRoles(Set.of())
                .offices(Set.of())
                .silasStatus(UserProfileSilasStatus.COMPLETE)
                .userType(UserType.INTERNAL)
                .build();

        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(mockUser));

        // Act
        for (String filterKey : nonDefaultUserListFilters.keySet()) {
            Map<String, Object> userListFilters = new HashMap<>();
            userListFilters.put(filterKey, nonDefaultUserListFilters.get(filterKey));
            when(session.getAttribute("userListFilters")).thenReturn(userListFilters);
            when(userService.calculateSilasStatusForUserProfile(any(UserProfileDto.class)))
                    .thenReturn(UserProfileSilasStatus.COMPLETE);

            String view = userController.manageUser(userId, model, session, authentication);

            // Assert
            assertThat(view).isEqualTo("manage-user");
            assertThat(model.getAttribute("user")).isEqualTo(mockUser);
            assertThat(model.getAttribute("hasFilters")).isEqualTo(true);
        }

        verify(userService, atLeastOnce()).getUserProfileById(userId);

    }

    @Test
    void manageUser_resendVerificationEmailShouldProcessAndRemainToModelAndReturnManageUserView() {
        // Arrange
        String userId = "user42";
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);
        entraUser.setFullName("Managed User");

        AppRoleDto appRoleDto = AppRoleDto.builder().app(AppDto.builder().enabled(true).build()).build();
        UserProfileDto mockUser = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .appRoles(List.of(appRoleDto))
                .offices(List.of(OfficeDto.builder()
                        .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440001"))
                        .code("Test Office")
                        .address(OfficeDto.AddressDto.builder().addressLine1("Test Address").build())
                        .build()))
                .userType(UserType.EXTERNAL)
                .build();

        when(userService.getUserProfileById(mockUser.getId().toString())).thenReturn(Optional.of(mockUser));
        UserProfile editorUserProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .userType(UserType.EXTERNAL)
                .appRoles(new HashSet<>())
                .build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(accessControlService.canSendVerificationEmail(mockUser.getId().toString())).thenReturn(true);
        when(userService.calculateSilasStatusForUserProfile(any(UserProfileDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);

        // Act
        String view = userController.manageUser(mockUser.getId().toString(), model, session, authentication);

        // Assert
        assertThat(view).isEqualTo("manage-user");
        assertThat(model.getAttribute("user")).isEqualTo(mockUser);
        assertThat(model.getAttribute("isAccessGranted")).isNotNull();
        assertThat(model.getAttribute("externalUser")).isNotNull();
        assertThat(model.getAttribute("showOfficesTab")).isNotNull();
        assertThat(model.getAttribute("canManageOffices")).isNotNull();
        assertThat(model.getAttribute("canEditUser")).isNotNull();
        assertThat(model.getAttribute("showResendVerificationLink")).isNotNull();
        assertThat(model.getAttribute("canConvertUserToMultiFirm")).isNotNull();
        verify(userService).getUserProfileById(mockUser.getId().toString());
    }

    @Test
    void deleteExternalUser_whenValidReason_shouldRedirectToCheckAnswer() {

        String userProfileId = UUID.randomUUID().toString();
        String reasonId = UUID.randomUUID().toString();

        UserProfileDto profile = UserProfileDto.builder()
                .id(UUID.fromString(userProfileId))
                .build();

        DeleteUserReason deleteReason = DeleteUserReason.builder()
                .label("Test reason")
                .build();

        deleteReason.setId(UUID.fromString(reasonId));

        UserProfile currentProfile = UserProfile.builder()
                .userType(UserType.INTERNAL)
                .build();

        when(userService.getUserProfileById(userProfileId))
                .thenReturn(Optional.of(profile));

        when(loginService.getCurrentProfile(authentication))
                .thenReturn(currentProfile);

        when(userService.getDeleteUserReasons(true))
                .thenReturn(List.of(deleteReason));

        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String view = userController.deleteExternalUser(
                userProfileId,
                reasonId,
                authentication,
                session,
                model, redirectAttributes);

        assertThat(view).isEqualTo("redirect:/admin/users/manage/{id}/delete/check-answer");
        verify(redirectAttributes).addAttribute("id", userProfileId);
        verify(session).setAttribute("deleteReasonId", UUID.fromString(reasonId));
    }

    @Test
    void deleteUserCheckAnswer_shouldDisplayPage() {

        UUID reasonId = UUID.randomUUID();
        String userProfileId = UUID.randomUUID().toString();
        DeleteUserReason deleteReason = DeleteUserReason.builder().label("Test reason").build();
        deleteReason.setId(reasonId);

        when(session.getAttribute("deleteReasonId")).thenReturn(reasonId);

        UserProfile currentProfile = UserProfile.builder().userType(UserType.INTERNAL).build();
        UserProfileDto profile = UserProfileDto.builder().id(UUID.fromString(userProfileId)).build();

        when(loginService.getCurrentProfile(authentication)).thenReturn(currentProfile);
        when(userService.getUserProfileById(userProfileId)).thenReturn(Optional.of(profile));
        when(userService.getDeleteUserReasons(true)).thenReturn(List.of(deleteReason));

        String view = userController.deleteUserCheckAnswer(userProfileId, authentication, session, model, mock(RedirectAttributes.class));

        assertThat(view).isEqualTo("delete-user-check-answer");
        assertThat(model.getAttribute("deleteReason")).isEqualTo(deleteReason);
    }

    @Test
    void deleteUserCheckAnswer_whenReasonMissing_shouldRedirect() {

        String userProfileId = UUID.randomUUID().toString();

        when(session.getAttribute("deleteReasonId")).thenReturn(null);

        UserProfileDto profile = UserProfileDto.builder().id(UUID.fromString(userProfileId)).build();

        when(userService.getUserProfileById(userProfileId)).thenReturn(Optional.of(profile));

        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String view = userController.deleteUserCheckAnswer(userProfileId, authentication, session, model, redirectAttributes);

        assertThat(view).isEqualTo("redirect:/admin/users/manage/{id}/delete/reason");
        verify(redirectAttributes).addAttribute("id", userProfileId);
    }

    @Test
    void confirmDeleteExternalUser_whenServiceSucceeds_returnsSuccessView() {

        UUID reasonId = UUID.randomUUID();
        String userProfileId = UUID.randomUUID().toString();

        when(session.getAttribute("deleteReasonId")).thenReturn(reasonId);

        UserProfileDto profile = UserProfileDto.builder().id(UUID.fromString(userProfileId)).build();

        DeleteUserReason deleteReason = DeleteUserReason.builder().label("Test reason").build();
        deleteReason.setId(reasonId);

        EntraUser currentUser = EntraUser.builder().entraOid(UUID.randomUUID().toString()).build();

        DeletedUser deletedUser = mock(DeletedUser.class);

        when(deletedUser.getDeleteReasonLabel()).thenReturn("Test reason");
        when(userService.getUserProfileById(userProfileId)).thenReturn(Optional.of(profile));
        when(loginService.getCurrentEntraUser(authentication)).thenReturn(currentUser);
        when(loginService.getCurrentProfile(authentication)).thenReturn(UserProfile.builder().userType(UserType.INTERNAL).build());
        when(userService.getDeleteUserReasons(true)).thenReturn(List.of(deleteReason));
        when(userService.deleteExternalUser(anyString(), any(UUID.class), anyString())).thenReturn(deletedUser);

        String view = userController.confirmDeleteExternalUser(userProfileId, authentication, session, model,
                mock(RedirectAttributes.class), mock(HttpServletResponse.class));

        assertThat(view).isEqualTo("delete-user-success");
        verify(session).removeAttribute("deleteReasonId");
        verify(eventService).logEvent(any(DeleteUserSuccessAuditEvent.class));
    }

    @Test
    void confirmDeleteExternalUser_whenDeleteFails_returnsCheckAnswerView() {
        UUID reasonId = UUID.randomUUID();
        when(session.getAttribute("deleteReasonId")).thenReturn(reasonId);

        EntraUserDto entraUserDto = new EntraUserDto();
        entraUserDto.setId(UUID.randomUUID().toString());
        entraUserDto.setFullName("Delete Target");
        String userProfileId = UUID.randomUUID().toString();

        UserProfileDto profile = UserProfileDto.builder().id(UUID.fromString(userProfileId)).entraUser(entraUserDto)
                .userType(UserType.EXTERNAL)
                .build();

        DeleteUserReason deleteReason = DeleteUserReason.builder().label("Test reason").build();
        deleteReason.setId(reasonId);

        EntraUser currentUser = EntraUser.builder().id(UUID.randomUUID()).entraOid(UUID.randomUUID().toString()).build();

        when(userService.getUserProfileById(userProfileId)).thenReturn(Optional.of(profile));
        when(loginService.getCurrentEntraUser(authentication)).thenReturn(currentUser);
        when(loginService.getCurrentProfile(authentication)).thenReturn(UserProfile.builder().userType(UserType.INTERNAL).build());
        when(userService.getDeleteUserReasons(true)).thenReturn(List.of(deleteReason));
        when(userService.deleteExternalUser(
                anyString(),
                any(UUID.class),
                anyString()))
                .thenThrow(new RuntimeException("Tech Services unavailable"));

        String view = userController.confirmDeleteExternalUser(userProfileId, authentication, session, model,
                mock(RedirectAttributes.class), mock(HttpServletResponse.class));

        assertThat(view).isEqualTo("delete-user-check-answer");
        verify(eventService).logEvent(any(DeleteUserAttemptAuditEvent.class));
    }

    @Test
    void confirmDeleteExternalUser_whenApiEnabled_deletesEntraUserAndDoesNotUseLegacyDeletion() {
        UUID reasonId = UUID.randomUUID();
        String userProfileId = UUID.randomUUID().toString();
        String targetEntraOid = UUID.randomUUID().toString();
        when(session.getAttribute("deleteReasonId")).thenReturn(reasonId);
        EntraUserDto entraUser = EntraUserDto.builder().entraOid(targetEntraOid).build();
        UserProfileDto profile = UserProfileDto.builder().id(UUID.fromString(userProfileId)).entraUser(entraUser).build();
        DeleteUserReason reason = DeleteUserReason.builder().code("LeftFirm").label("Left Firm").build();
        reason.setId(reasonId);

        when(userDeletionApiService.isEnabled()).thenReturn(true);
        when(userService.getUserProfileById(userProfileId)).thenReturn(Optional.of(profile));
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().userType(UserType.INTERNAL).build());
        when(userService.getDeleteUserReasons(true)).thenReturn(List.of(reason));

        String view = userController.confirmDeleteExternalUser(userProfileId, authentication, session, model,
                mock(RedirectAttributes.class), mock(HttpServletResponse.class));

        assertThat(view).isEqualTo("delete-user-success");
        verify(userDeletionApiService).deleteUser(authentication, targetEntraOid, "LeftFirm");
        verify(userService, never()).deleteExternalUser(anyString(), any(UUID.class), anyString());
        verify(eventService, never()).logEvent(any());
        verify(session).removeAttribute("deleteReasonId");
    }

    @Test
    void confirmDeleteExternalUser_whenApiValidationFails_showsErrorAndDoesNotUseLegacyDeletion() {
        UUID reasonId = UUID.randomUUID();
        String userProfileId = UUID.randomUUID().toString();
        String targetEntraOid = UUID.randomUUID().toString();
        when(session.getAttribute("deleteReasonId")).thenReturn(reasonId);
        EntraUserDto entraUser = EntraUserDto.builder().entraOid(targetEntraOid).build();
        UserProfileDto profile = UserProfileDto.builder().id(UUID.fromString(userProfileId)).entraUser(entraUser).build();
        DeleteUserReason reason = DeleteUserReason.builder().code("LeftFirm").label("Left Firm").build();
        reason.setId(reasonId);

        when(userDeletionApiService.isEnabled()).thenReturn(true);
        when(userService.getUserProfileById(userProfileId)).thenReturn(Optional.of(profile));
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().userType(UserType.INTERNAL).build());
        when(userService.getDeleteUserReasons(true)).thenReturn(List.of(reason));
        doThrow(new UserDataApiClientException("Data API returned status 400", 400))
                .when(userDeletionApiService).deleteUser(authentication, targetEntraOid, "LeftFirm");

        String view = userController.confirmDeleteExternalUser(userProfileId, authentication, session, model,
                mock(RedirectAttributes.class), mock(HttpServletResponse.class));

        assertThat(view).isEqualTo("delete-user-check-answer");
        assertThat(model.getAttribute("globalErrorMessage"))
                .isEqualTo("The user could not be deleted. Check the deletion reason and try again.");
        assertThat(model.getAttribute("user")).isSameAs(profile);
        verify(userService, never()).deleteExternalUser(anyString(), any(UUID.class), anyString());
        verify(eventService, never()).logEvent(any());
        verify(session, never()).removeAttribute("deleteReasonId");
    }

    @Test
    void manageUser_shouldReturnApprolesInOrdinalSortingOrder() {
        // Given - Editor is an Internal user
        EntraUser editorEntraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        UserProfile editorUserProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .entraUser(editorEntraUser)
                .appRoles(Set.of())
                .offices(Set.of())
                .userType(UserType.INTERNAL)
                .build();
        // Arrange
        String userId = UUID.randomUUID().toString();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);
        entraUser.setFullName("Managed User");

        AppDto appDto = AppDto.builder().enabled(true).build();
        AppRoleDto appRoleDto1 = AppRoleDto.builder().name("Role One").ordinal(3).app(appDto).build();
        AppRoleDto appRoleDto2 = AppRoleDto.builder().name("Role Two").ordinal(2).app(appDto).build();
        AppRoleDto appRoleDto3 = AppRoleDto.builder().name("Role Three").ordinal(1).app(appDto).build();

        UserProfileDto mockUser = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .appRoles(List.of(appRoleDto1, appRoleDto2, appRoleDto3))
                .offices(List.of(OfficeDto.builder()
                        .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440001"))
                        .code("Test Office")
                        .address(OfficeDto.AddressDto.builder().addressLine1("Test Address").build())
                        .build()))
                .userType(UserType.EXTERNAL)
                .build();

        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(mockUser));
        when(userService.calculateSilasStatusForUserProfile(any(UserProfileDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);

        // Act
        String view = userController.manageUser(userId, model, session, authentication);

        // Assert
        assertThat(view).isEqualTo("manage-user");
        assertThat(model.getAttribute("user")).isEqualTo(mockUser);
        assertThat(model.getAttribute("userAppRoles")).isNotNull();
        List<AppRoleDto> appRoles = (List<AppRoleDto>) model.getAttribute("userAppRoles");
        assertThat(appRoles.stream().map(AppRoleDto::getName))
                .containsExactly("Role Three", "Role Two", "Role One");
        verify(userService).getUserProfileById(userId);
    }

    @Test
    void manageUser_shouldReturnNoApprolesFromDisabledApp() {
        // Given - Editor is an Internal user
        EntraUser editorEntraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        UserProfile editorUserProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .entraUser(editorEntraUser)
                .appRoles(Set.of())
                .offices(Set.of())
                .userType(UserType.INTERNAL)
                .build();
        // Arrange
        String userId = UUID.randomUUID().toString();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);
        entraUser.setFullName("Managed User");

        AppDto appDto = AppDto.builder().enabled(false).build();
        AppRoleDto appRoleDto1 = AppRoleDto.builder().name("Role One").ordinal(3).app(appDto).build();
        AppRoleDto appRoleDto2 = AppRoleDto.builder().name("Role Two").ordinal(2).app(appDto).build();
        AppRoleDto appRoleDto3 = AppRoleDto.builder().name("Role Three").ordinal(1).app(appDto).build();

        UserProfileDto mockUser = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .appRoles(List.of(appRoleDto1, appRoleDto2, appRoleDto3))
                .offices(List.of(OfficeDto.builder()
                        .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440001"))
                        .code("Test Office")
                        .address(OfficeDto.AddressDto.builder().addressLine1("Test Address").build())
                        .build()))
                .userType(UserType.EXTERNAL)
                .build();

        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(mockUser));
        when(userService.calculateSilasStatusForUserProfile(any(UserProfileDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);

        // Act
        String view = userController.manageUser(userId, model, session, authentication);

        // Assert
        assertThat(view).isEqualTo("manage-user");
        assertThat(model.getAttribute("user")).isEqualTo(mockUser);
        assertThat(model.getAttribute("userAppRoles")).isNotNull();
        List<AppRoleDto> appRoles = (List<AppRoleDto>) model.getAttribute("userAppRoles");
        assertThat(appRoles).isEmpty();
        verify(userService).getUserProfileById(userId);
    }

    @Test
    void manageUser_whenUserNotFound_shouldAddNullUserAndReturnManageUserView() {
        // Arrange
        String userId = "notfound";
        when(userService.getUserProfileById(userId)).thenReturn(Optional.empty());

        // Act & Assert
        Assertions.assertThrows(NoSuchElementException.class,
                () -> userController.manageUser(userId, model, session, authentication));

        verify(userService).getUserProfileById(userId);
    }

    @Test
    void createNewUser() {
        when(session.getAttribute("user")).thenReturn(null);
        when(session.getAttribute("selectedUserType")).thenReturn(null);
        UserDetailsForm userDetailsForm = new UserDetailsForm();
        String view = userController.createUser(userDetailsForm, session, model);
        assertThat(model.getAttribute("user")).isNotNull();
        assertThat(view).isEqualTo("add-user-details");
    }

    @Test
    void createUserFromSession() {
        EntraUserDto mockUser = new EntraUserDto();
        mockUser.setFullName("Test User");
        when(session.getAttribute("user")).thenReturn(mockUser);
        when(session.getAttribute("selectedUserType")).thenReturn(UserType.EXTERNAL);
        UserDetailsForm userDetailsForm = new UserDetailsForm();
        String view = userController.createUser(userDetailsForm, session, model);
        assertThat(model.getAttribute("user")).isNotNull();
        EntraUserDto sessionUser = (EntraUserDto) session.getAttribute("user");
        assertThat(sessionUser.getFullName()).isEqualTo("Test User");
        assertThat(view).isEqualTo("add-user-details");
    }

    @Test
    void createUser_withLegacyUserProfileInSession_startsWithEmptyUser() {
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("user", new UserProfileDto());

        String view = userController.createUser(new UserDetailsForm(), testSession, model);

        assertThat(view).isEqualTo("add-user-details");
        assertThat(model.getAttribute("user")).isInstanceOf(EntraUserDto.class);
        UserDetailsForm form = (UserDetailsForm) model.getAttribute("userDetailsForm");
        assertThat(form.getFirstName()).isNull();
        assertThat(form.getLastName()).isNull();
        assertThat(form.getEmail()).isNull();
    }

    @Test
    void postNewUser() {
        UserDetailsForm userDetailsForm = new UserDetailsForm();
        userDetailsForm.setFirstName("firstName");
        userDetailsForm.setLastName("lastName");
        userDetailsForm.setEmail("email");
        userDetailsForm.setUserManager(true);
        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        HttpSession session = new MockHttpSession();
        String redirectUrl = userController.postUser(userDetailsForm, bindingResult, session, model);
        EntraUserDto sessionUser = (EntraUserDto) session.getAttribute("user");
        assertThat(sessionUser.getFirstName()).isEqualTo("firstName");
        assertThat(sessionUser.getLastName()).isEqualTo("lastName");
        assertThat(sessionUser.getFullName()).isEqualTo("firstName lastName");
        assertThat(sessionUser.getEmail()).isEqualTo("email");
        boolean isUserManager = (boolean) session.getAttribute("isUserManager");
        assertThat(isUserManager).isEqualTo(true);
        assertThat(redirectUrl).isEqualTo("redirect:/admin/user/create/multi-firm");
    }

    @Test
    void postSessionUser() {
        EntraUserDto mockUser = new EntraUserDto();
        mockUser.setFullName("Test User");
        HttpSession session = new MockHttpSession();
        session.setAttribute("user", mockUser);
        UserDetailsForm userDetailsForm = new UserDetailsForm();
        userDetailsForm.setFirstName("firstName");
        userDetailsForm.setLastName("lastName");
        userDetailsForm.setEmail("email");
        userDetailsForm.setUserManager(true);
        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        String redirectUrl = userController.postUser(userDetailsForm, bindingResult, session, model);
        EntraUserDto sessionUser = (EntraUserDto) session.getAttribute("user");
        assertThat(sessionUser.getFirstName()).isEqualTo("firstName");
        assertThat(sessionUser.getLastName()).isEqualTo("lastName");
        assertThat(sessionUser.getFullName()).isEqualTo("firstName lastName");
        assertThat(sessionUser.getEmail()).isEqualTo("email");
        assertThat(redirectUrl).isEqualTo("redirect:/admin/user/create/multi-firm");
        boolean isUserManager = (boolean) session.getAttribute("isUserManager");
        assertThat(isUserManager).isEqualTo(true);
    }

    @Test
    void editSessionUser() {
        EntraUserDto mockUser = new EntraUserDto();
        mockUser.setFullName("Test User");
        FirmDto firmDto = new FirmDto();
        HttpSession session = new MockHttpSession();
        session.setAttribute("user", mockUser);
        session.setAttribute("firm", firmDto);
        UserDetailsForm userDetailsForm = new UserDetailsForm();
        userDetailsForm.setFirstName("firstName");
        userDetailsForm.setLastName("lastName");
        userDetailsForm.setEmail("email");
        userDetailsForm.setUserManager(true);
        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        String redirectUrl = userController.postUser(userDetailsForm, bindingResult, session, model);
        assertThat(redirectUrl).isEqualTo("redirect:/admin/user/create/multi-firm");
    }

    @Test
    void addUserCheckAnswersGet() {
        HttpSession session = new MockHttpSession();
        session.setAttribute("user", new EntraUserDto());
        FirmDto selectedFirm = new FirmDto();
        UUID firmId = UUID.randomUUID();
        selectedFirm.setId(firmId);
        selectedFirm.setName("Test Firm");
        session.setAttribute("firm", selectedFirm);
        session.setAttribute("isUserManager", true);
        String view = userController.getUserCheckAnswers(model, session);
        assertThat(view).isEqualTo("add-user-check-answers");
        assertThat(model.getAttribute("user")).isNotNull();
        assertThat(model.getAttribute("firm")).isEqualTo(selectedFirm);
        assertThat(model.getAttribute("isUserManager")).isEqualTo(true);

    }

    @Test
    void addUserCheckAnswersGetThrowsExceptionWhenNoUserPresent() {
        HttpSession session = new MockHttpSession();
        assertThrows(CreateUserDetailsIncompleteException.class,
                () -> userController.getUserCheckAnswers(model, session));
    }

    @Test
    void addUserCheckAnswersGetFirmAdmin() {
        HttpSession session = new MockHttpSession();
        FirmDto firmDto = FirmDto.builder().id(UUID.randomUUID()).build();
        session.setAttribute("user", new EntraUserDto());
        session.setAttribute("isUserManager", false);
        session.setAttribute("firm", firmDto);
        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setName("tester");
        when(loginService.getCurrentUser(authentication)).thenReturn(currentUserDto);
        EntraUser user = EntraUser.builder().userProfiles(Set.of(UserProfile.builder().build())).build();
        when(userService.createUser(any(), any(), anyBoolean(), any(), anyBoolean())).thenReturn(user);
        String redirectUrl = userController.addUserCheckAnswers(session, authentication, model);
        assertThat(redirectUrl).isEqualTo("redirect:/admin/user/create/confirmation");
        assertThat(session.getAttribute("user")).isNotNull();
        assertThat(session.getAttribute("userProfile")).isNotNull();
    }

    @Test
    void addUserCheckAnswersGet_NoAppsProvided() {
        UserRole userRole = new UserRole();
        userRole.setAppRoleId("app1-tester");
        userRole.setAppId("app1");
        UserRole userRole2 = new UserRole();
        userRole2.setAppRoleId("app1-dev");
        userRole2.setAppId("app1");
        List<String> selectedRoles = List.of("app1-dev");
        HttpSession session = new MockHttpSession();
        session.setAttribute("roles", selectedRoles);
        session.setAttribute("user", new EntraUserDto());
        session.setAttribute("officeData", new OfficeData());
        session.setAttribute("firm", FirmDto.builder().id(UUID.randomUUID()).build());
        session.setAttribute("isUserManager", false);
        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setName("tester");
        when(loginService.getCurrentUser(authentication)).thenReturn(currentUserDto);
        EntraUser user = EntraUser.builder().userProfiles(Set.of(UserProfile.builder().build())).build();
        when(userService.createUser(any(), any(), anyBoolean(), any(), anyBoolean())).thenReturn(user);
        String redirectUrl = userController.addUserCheckAnswers(session, authentication, model);
        assertThat(redirectUrl).isEqualTo("redirect:/admin/user/create/confirmation");
        assertThat(session.getAttribute("user")).isNotNull();
        assertThat(session.getAttribute("userProfile")).isNotNull();
    }

    @Test
    void addUserCheckAnswersPost() {
        HttpSession session = new MockHttpSession();
        EntraUserDto userDto = new EntraUserDto();
        session.setAttribute("user", userDto);
        session.setAttribute("firm", FirmDto.builder().id(UUID.randomUUID()).name("test firm").build());
        session.setAttribute("isUserManager", true);
        EntraUser entraUser = EntraUser.builder().build();
        when(userService.createUser(any(), any(), anyBoolean(), any(), anyBoolean())).thenReturn(entraUser);
        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setName("tester");
        when(loginService.getCurrentUser(authentication)).thenReturn(currentUserDto);
        EntraUser user = EntraUser.builder().userProfiles(Set.of(UserProfile.builder().build())).build();
        when(userService.createUser(any(), any(), anyBoolean(), any(), anyBoolean())).thenReturn(user);
        String redirectUrl = userController.addUserCheckAnswers(session, authentication, model);
        assertThat(redirectUrl).isEqualTo("redirect:/admin/user/create/confirmation");
        assertThat(session.getAttribute("user")).isNotNull();
        assertThat(session.getAttribute("userProfile")).isNotNull();
        assertThat(session.getAttribute("firm")).isNull();
        assertThat(session.getAttribute("userType")).isNull();
        verify(eventService).logEvent(any());
    }

    @Test
    void addUserCheckAnswersPost_NoUserProvided() {
        HttpSession session = new MockHttpSession();
        List<String> roles = List.of("app1");
        session.setAttribute("roles", roles);
        List<String> selectedApps = List.of("app1");
        session.setAttribute("apps", selectedApps);
        session.setAttribute("isUserManager", true);
        // Add list appender to logger to verify logs
        ListAppender<ILoggingEvent> listAppender = LogMonitoring.addListAppenderToLogger(UserController.class);
        String redirectUrl = userController.addUserCheckAnswers(session, authentication, model);
        assertThat(redirectUrl).isEqualTo("redirect:/admin/users");
        assertThat(model.getAttribute("roles")).isNull();
        assertThat(model.getAttribute("apps")).isNull();
        assertThat(session.getAttribute("userProfile")).isNull();
        List<ILoggingEvent> logEvents = LogMonitoring.getLogsByLevel(listAppender, Level.ERROR);
        assertThat(logEvents).hasSize(1);
    }

    @Test
    void addUserCreated() {
        HttpSession session = new MockHttpSession();
        EntraUserDto user = new EntraUserDto();
        session.setAttribute("user", user);
        UserProfileDto userProfile = UserProfileDto.builder().id(UUID.randomUUID()).build();
        session.setAttribute("userProfile", userProfile);
        String view = userController.addUserCreated(model, session);
        assertThat(model.getAttribute("user")).isNotNull();
        assertThat(session.getAttribute("userProfile")).isNull();
        assertThat(model.getAttribute("userProfile")).isNotNull();
        assertThat(view).isEqualTo("add-user-created");
    }

    @Test
    void addUserCreated_NoUserProvided() {
        HttpSession session = new MockHttpSession();
        ListAppender<ILoggingEvent> listAppender = LogMonitoring.addListAppenderToLogger(UserController.class);
        String view = userController.addUserCreated(model, session);
        assertThat(view).isEqualTo("redirect:/admin/users");
        List<ILoggingEvent> logEvents = LogMonitoring.getLogsByLevel(listAppender, Level.WARN);
        assertThat(logEvents).hasSize(1);
    }

    @Test
    public void testEditUserRolesOutputMatchesInput() {
        // Given
        final String userId = "12345";
        // Setup test user call
        EntraUserDto entraUser = new EntraUserDto();
        UserProfileDto testUser = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .userType(UserType.EXTERNAL)
                .build();
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(testUser));
        // Setup test user roles
        AppRoleDto testUserRole = new AppRoleDto();
        testUserRole.setId("testUserAppRoleId");
        List<AppRoleDto> testUserRoles = List.of(testUserRole);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(testUserRoles);
        // setup app
        String appId = String.valueOf(UUID.randomUUID());
        AppDto currentApp = new AppDto();
        currentApp.setId(appId);
        currentApp.setName("testAppName");
        // Setup all available roles
        AppRoleDto testRole1 = new AppRoleDto();
        testRole1.setId(UUID.randomUUID().toString());
        testRole1.setUserTypeRestriction(new UserType[] { UserType.EXTERNAL });
        testRole1.setApp(currentApp);
        AppRoleDto testRole2 = new AppRoleDto();
        testRole2.setId(UUID.randomUUID().toString());
        testRole2.setApp(currentApp);
        testRole2.setUserTypeRestriction(new UserType[] { UserType.EXTERNAL });
        AppRoleDto testRole3 = new AppRoleDto();
        testRole3.setId(UUID.randomUUID().toString());
        testRole3.setUserTypeRestriction(new UserType[] { UserType.EXTERNAL });
        testRole3.setApp(currentApp);
        AppRoleDto testRole4 = new AppRoleDto();
        testRole4.setId(UUID.randomUUID().toString());
        testRole4.setUserTypeRestriction(new UserType[] { UserType.EXTERNAL });
        testRole4.setApp(currentApp);

        List<String> selectedApps = List.of(currentApp.getId());
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("selectedApps", selectedApps);
        List<AppRoleDto> allRoles = List.of(testRole1, testRole2, testRole3, testRole4);
        when(userService.getAppByAppId(currentApp.getId())).thenReturn(Optional.of(currentApp));
        when(userService.getAppRolesByAppIdAndUserType(eq(currentApp.getId()), any(), eq(null))).thenReturn(allRoles);
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(allRoles);
        // When
        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String view = userController.editUserRoles(userId, 0, new RolesForm(), null, authentication, model,
                testSession, redirectAttributes);

        // Then
        Assertions.assertEquals("edit-user-roles", view);
        Assertions.assertSame(model.getAttribute("user"), testUser);
    }

    @Test
    public void testEditUserRolesWithOneRoleAppOutputMatchesInput() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440000";
        // Setup test user call
        EntraUserDto entraUser = new EntraUserDto();
        UserProfileDto testUser = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .userType(UserType.EXTERNAL)
                .build();
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(testUser));
        // Setup test user roles
        AppRoleDto testUserRole = new AppRoleDto();
        testUserRole.setId("testUserAppRoleId");
        List<AppRoleDto> testUserRoles = List.of(testUserRole);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(testUserRoles);
        // setup app
        String appId = String.valueOf(UUID.randomUUID());
        AppDto currentApp = new AppDto();
        currentApp.setId(appId);
        currentApp.setName("testAppName");
        // Setup all available roles
        AppRoleDto testRole1 = new AppRoleDto();
        testRole1.setId(UUID.randomUUID().toString());
        testRole1.setUserTypeRestriction(new UserType[] { UserType.EXTERNAL });
        testRole1.setApp(currentApp);

        List<String> selectedApps = List.of(currentApp.getId());
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("selectedApps", selectedApps);
        List<AppRoleDto> allRoles = List.of(testRole1);
        when(userService.getAppRolesByAppIdAndUserType(eq(currentApp.getId()), any(), eq(null))).thenReturn(allRoles);
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(allRoles);
        // When
        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String view = userController.editUserRoles(userId, 0, new RolesForm(), null, authentication, model,
                testSession, redirectAttributes);

        // Then
        Assertions.assertEquals("redirect:/admin/users/edit/" + userId + "/roles-check-answer", view);
    }

    @Test
    public void testEditUserRoles_view_external_user() {
        // Given
        final String userId = "12345";
        // Setup test user call
        UserProfileDto testUserProfile = new UserProfileDto();
        testUserProfile.setUserType(UserType.EXTERNAL);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(testUserProfile));
        // setup App
        AppDto currentApp = new AppDto();
        currentApp.setId("testAppId");
        currentApp.setName("testAppName");
        // Setup test user roles
        AppRoleDto testUserRole = new AppRoleDto();
        testUserRole.setId("testUserAppRoleId");
        testUserRole.setApp(currentApp);
        // Ensure no currently assigned app roles to avoid skip-by-retained-role in this deterministic test
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        // Setup all available roles
        AppRoleDto testRole1 = new AppRoleDto();
        testRole1.setId(UUID.randomUUID().toString());
        testRole1.setUserTypeRestriction(new UserType[] { UserType.EXTERNAL });
        testRole1.setApp(currentApp);
        AppRoleDto testRole2 = new AppRoleDto();
        testRole2.setId(UUID.randomUUID().toString());
        testRole2.setUserTypeRestriction(new UserType[] { UserType.EXTERNAL });
        testRole2.setApp(currentApp);
        AppRoleDto testRole3 = new AppRoleDto();
        testRole3.setId(UUID.randomUUID().toString());
        testRole3.setUserTypeRestriction(new UserType[] { UserType.INTERNAL, UserType.EXTERNAL });
        testRole3.setApp(currentApp);

        List<String> selectedApps = List.of(currentApp.getId());
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("selectedApps", selectedApps);
        List<AppRoleDto> allRoles = List.of(testRole1, testRole2, testRole3);
        when(userService.getAppRolesByAppIdAndUserType(currentApp.getId(), UserType.EXTERNAL, null))
                .thenReturn(allRoles);
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(allRoles);
        // When
        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        when(userService.getAppByAppId(currentApp.getId())).thenReturn(Optional.of(currentApp));
        String view = userController.editUserRoles(userId, 0, new RolesForm(), null, authentication, model,
                testSession, redirectAttributes);

        List<AppRoleViewModel> appRoleViewModels = (List<AppRoleViewModel>) model.getAttribute("roles");
        Assertions.assertEquals(3, appRoleViewModels.size());
        assertThat(view).isEqualTo("edit-user-roles");
    }

    @Test
    public void testEditUserRoles_skipsWhenNoAssignableButRetainedRoles() {
        // Given
        final String userId = "skip-test-123";
        // Setup test user call
        UserProfileDto testUserProfile = new UserProfileDto();
        testUserProfile.setUserType(UserType.EXTERNAL);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(testUserProfile));

        // setup App
        AppDto currentApp = new AppDto();
        currentApp.setId("skipAppId");
        currentApp.setName("skipAppName");

        List<String> selectedApps = List.of(currentApp.getId());
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("selectedApps", selectedApps);

        // No assignable roles for this app
        when(userService.getAppRolesByAppIdAndUserType(eq(currentApp.getId()), eq(UserType.EXTERNAL), eq(null)))
                .thenReturn(Collections.emptyList());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());

        // User currently has a role on this app which cannot be assigned by the editor (retained)
        AppRoleDto retainedRole = new AppRoleDto();
        retainedRole.setId("retainedRoleId");
        retainedRole.setApp(currentApp);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of(retainedRole));

        // When
        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String view = userController.editUserRoles(userId, 0, new RolesForm(), null, authentication, model,
                testSession, redirectAttributes);

        // Then - should skip to check-answer
        assertThat(view).isEqualTo("redirect:/admin/users/edit/{id}/roles-check-answer");

        @SuppressWarnings("unchecked")
        Map<Integer, List<String>> allSelectedRoles = (Map<Integer, List<String>>) testSession
                .getAttribute("editUserAllSelectedRoles");
        assertThat(allSelectedRoles).isNotNull();
        assertThat(allSelectedRoles.get(0)).containsExactly(retainedRole.getId());
    }

    @Test
    public void testEditUserRoles_view_internal_user() {
        // Given
        final String userId = "12345";
        // Setup test user call
        UserProfileDto testUserProfile = new UserProfileDto();
        testUserProfile.setUserType(UserType.INTERNAL);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(testUserProfile));
        // Setup test user roles
        AppRoleDto testUserRole = new AppRoleDto();
        testUserRole.setId(UUID.randomUUID().toString());
        List<AppRoleDto> testUserRoles = List.of(testUserRole);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(testUserRoles);
        AppDto currentApp = new AppDto();
        currentApp.setId(UUID.randomUUID().toString());
        currentApp.setName("testAppName");
        // Setup all available roles
        AppRoleDto testRole1 = new AppRoleDto();
        testRole1.setId(UUID.randomUUID().toString());
        testRole1.setUserTypeRestriction(new UserType[] { UserType.EXTERNAL });
        testRole1.setApp(currentApp);
        AppRoleDto testRole2 = new AppRoleDto();
        testRole2.setId(UUID.randomUUID().toString());
        testRole2.setUserTypeRestriction(new UserType[] { UserType.EXTERNAL });
        testRole2.setApp(currentApp);
        AppRoleDto testRole3 = new AppRoleDto();
        testRole3.setId(UUID.randomUUID().toString());
        testRole3.setUserTypeRestriction(new UserType[] { UserType.INTERNAL, UserType.EXTERNAL });
        testRole3.setApp(currentApp);
        AppRoleDto testRole4 = new AppRoleDto();
        testRole4.setId(UUID.randomUUID().toString());
        testRole4.setUserTypeRestriction(new UserType[] { UserType.INTERNAL });
        testRole4.setApp(currentApp);

        List<String> selectedApps = List.of(currentApp.getId());
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("selectedApps", selectedApps);
        List<AppRoleDto> allRoles = List.of(testRole1, testRole2, testRole3, testRole4);
        when(userService.getAppByAppId(currentApp.getId())).thenReturn(Optional.of(currentApp));
        when(userService.getAppRolesByAppIdAndUserType(currentApp.getId(), UserType.INTERNAL, null))
                .thenReturn(allRoles);
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(allRoles);
        // When
        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String view = userController.editUserRoles(userId, 0, new RolesForm(), null, authentication, model,
                testSession, redirectAttributes);

        // Then
        List<AppRoleViewModel> appRoleViewModels = (List<AppRoleViewModel>) model.getAttribute("roles");
        Assertions.assertEquals(appRoleViewModels.size(), 4);
        assertThat(view).isEqualTo("edit-user-roles");
    }

    @Test
    public void testEditUserRolesThrowsExceptionWhenNoUserProvided() {
        // Given
        final String userId = "12345";
        when(userService.getUserProfileById(userId)).thenReturn(Optional.empty());
        // When
        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        Assertions.assertThrows(NoSuchElementException.class,
                () -> userController.editUserRoles(userId, 0, new RolesForm(), null, authentication, model, session,
                        redirectAttributes));
    }

    @Test
    public void testEditUserAppsReturnsCorrectViewAndAttributes() throws ServletException {
        // Given
        final UUID userId = UUID.randomUUID();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId.toString());
        entraUser.setFullName("Test User");

        UUID appId = UUID.randomUUID();
        AppDto testApp = AppDto.builder().id(appId.toString()).name("Test App").enabled(true).build();

        UUID appId2 = UUID.randomUUID();
        AppDto testApp2 = AppDto.builder().id(appId2.toString()).name("Test App 2").enabled(true).build();

        UserProfileDto userProfile = UserProfileDto.builder()
                .id(userId)
                .entraUser(entraUser)
                .userType(UserType.EXTERNAL)
                .build();

        UserProfile editorUserProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .userType(UserType.EXTERNAL)
                .appRoles(new HashSet<>())
                .build();

        when(userService.getUserProfileById(userId.toString())).thenReturn(Optional.of(userProfile));
        when(userService.getUserAppsByUserId(userId.toString())).thenReturn(Set.of(testApp, testApp2));
        when(userService.getAppsByUserType(any())).thenReturn(List.of(testApp, testApp2));
        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(roleAssignmentService.canUserAssignRolesForApp(any(), any())).thenReturn(true);

        // When
        String view = userController.editUserApps(userId.toString(), null, model, session, authentication);

        // Then
        assertThat(view).isEqualTo("edit-user-apps");
        assertThat(model.getAttribute("user")).isNotNull();
        UserProfileDto returnedUser = (UserProfileDto) model.getAttribute("user");
        Assertions.assertEquals(userProfile.getId(), returnedUser.getId());
        Assertions.assertEquals(userProfile.getFullName(), returnedUser.getFullName());

        // Check the correct model attribute name "apps"
        assertThat(model.getAttribute("apps")).isNotNull();
        @SuppressWarnings("unchecked")
        List<AppDto> apps = (List<AppDto>) model.getAttribute("apps");
        assertThat(apps).hasSize(2);
        assertThat(apps.getFirst().isSelected()).isTrue(); // Should be selected because user has this app
        assertThat(apps.get(1).isSelected()).isTrue();
    }

    @Test
    public void testEditUserAppsReturnsEnabledAppsOnly() throws ServletException {
        // Given
        final UUID userId = UUID.randomUUID();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId.toString());
        entraUser.setFullName("Test User");

        UUID appId = UUID.randomUUID();
        AppDto testApp = AppDto.builder().id(appId.toString()).name("Test App").enabled(true).build();

        UUID appId2 = UUID.randomUUID();
        AppDto testApp2 = AppDto.builder().id(appId2.toString()).name("Test App 2").enabled(false).build();

        UserProfileDto userProfile = UserProfileDto.builder()
                .id(userId)
                .entraUser(entraUser)
                .userType(UserType.EXTERNAL)
                .build();

        UserProfile editorUserProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .userType(UserType.EXTERNAL)
                .appRoles(new HashSet<>())
                .build();

        when(userService.getUserProfileById(userId.toString())).thenReturn(Optional.of(userProfile));
        when(userService.getUserAppsByUserId(userId.toString())).thenReturn(Set.of(testApp, testApp2));
        when(userService.getAppsByUserType(any())).thenReturn(List.of(testApp, testApp2));
        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(roleAssignmentService.canUserAssignRolesForApp(any(), any())).thenReturn(true);

        // When
        String view = userController.editUserApps(userId.toString(), null, model, session, authentication);

        // Then
        assertThat(view).isEqualTo("edit-user-apps");
        assertThat(model.getAttribute("user")).isNotNull();
        UserProfileDto returnedUser = (UserProfileDto) model.getAttribute("user");
        Assertions.assertEquals(userProfile.getId(), returnedUser.getId());
        Assertions.assertEquals(userProfile.getFullName(), returnedUser.getFullName());

        // Check the correct model attribute name "apps"
        assertThat(model.getAttribute("apps")).isNotNull();
        @SuppressWarnings("unchecked")
        List<AppDto> apps = (List<AppDto>) model.getAttribute("apps");
        assertThat(apps).hasSize(1);
        assertThat(apps.getFirst().isSelected()).isTrue();
    }

    @Test
    public void testEditUserAppsReturnsCorrectViewAndAttributes_hide_non_editable_app() throws ServletException {
        // Given
        final UUID userId = UUID.randomUUID();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId.toString());
        entraUser.setFullName("Test User");

        UserProfile editorUserProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .userType(UserType.EXTERNAL)
                .appRoles(new HashSet<>())
                .build();
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(userId)
                .entraUser(entraUser)
                .userType(UserType.EXTERNAL)
                .build();

        UUID appId = UUID.randomUUID();
        AppDto testApp = AppDto.builder().id(appId.toString()).name("Test App").enabled(true).build();
        UUID appId2 = UUID.randomUUID();
        AppDto testApp2 = AppDto.builder().id(appId2.toString()).name("Test App 2").enabled(true).build();

        when(userService.getUserProfileById(userId.toString())).thenReturn(Optional.of(userProfile));
        when(userService.getUserAppsByUserId(userId.toString())).thenReturn(Set.of(testApp, testApp2));
        when(userService.getAppsByUserType(any())).thenReturn(List.of(testApp, testApp2));
        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(roleAssignmentService.canUserAssignRolesForApp(editorUserProfile, testApp)).thenReturn(true);
        when(roleAssignmentService.canUserAssignRolesForApp(editorUserProfile, testApp2)).thenReturn(false);

        // When
        String view = userController.editUserApps(userId.toString(), null, model, session, authentication);

        // Then
        assertThat(view).isEqualTo("edit-user-apps");
        assertThat(model.getAttribute("user")).isNotNull();
        UserProfileDto returnedUser = (UserProfileDto) model.getAttribute("user");
        Assertions.assertEquals(userProfile.getId(), returnedUser.getId());
        Assertions.assertEquals(userProfile.getFullName(), returnedUser.getFullName());

        // Check the correct model attribute name "apps"
        assertThat(model.getAttribute("apps")).isNotNull();
        @SuppressWarnings("unchecked")
        List<AppDto> apps = (List<AppDto>) model.getAttribute("apps");
        assertThat(apps).hasSize(1);
        assertThat(apps.get(0).isSelected()).isTrue(); // Should be selected because user has this app
    }

    @Test
    public void testSetSelectedAppsEditReturnsCorrectRedirectAndAttributes() {
        // Given
        UUID userId = UUID.randomUUID();
        UUID appId = UUID.randomUUID();
        List<String> apps = List.of(appId.toString());
        HttpSession session = new MockHttpSession();

        // Mock AppDto object with ordinal for sorting
        AppDto app = AppDto.builder().id(appId.toString()).ordinal(1).build();
        when(userService.getAppByAppId(appId.toString())).thenReturn(Optional.of(app));

        // When
        RedirectView redirectView = userController.setSelectedAppsEdit(userId.toString(), apps, session);

        // Then
        assertThat(redirectView.getUrl()).isEqualTo(String.format("/admin/users/edit/%s/roles", userId));
        assertThat(session.getAttribute("selectedApps")).isNotNull();
        List<String> returnedApps = (List<String>) session.getAttribute("selectedApps");
        assertThat(returnedApps).hasSize(1);
        assertThat(returnedApps.getFirst()).isEqualTo(appId.toString());
    }

    @Test
    public void testSetSelectedAppsEdit_shouldHandleNoAppsSelected() {
        // Given
        UUID userId = UUID.randomUUID();
        HttpSession session = new MockHttpSession();
        // When - passing null for apps (simulates no checkboxes selected)
        RedirectView redirectView = userController.setSelectedAppsEdit(userId.toString(), null, session);

        // Then - should redirect to manage user page when no apps selected
        assertThat(redirectView.getUrl()).isEqualTo(String.format("/admin/users/edit/%s/roles-check-answer", userId));
        assertThat(session.getAttribute("selectedApps")).isNotNull();
        assertThat(session.getAttribute("editUserAllSelectedRoles")).isNotNull();
        @SuppressWarnings("unchecked")
        List<String> returnedApps = (List<String>) session.getAttribute("selectedApps");
        assertThat(returnedApps).isEmpty();
        Map editUserAllSelectedRoles = (Map) session.getAttribute("editUserAllSelectedRoles");
        assertThat(editUserAllSelectedRoles).isEmpty();
    }

    @Test
    public void testSetSelectedAppsEdit_shouldHandleEmptyAppsList() {
        // Given
        UUID userId = UUID.randomUUID();
        List<String> apps = new ArrayList<>(); // Empty list
        HttpSession session = new MockHttpSession();
        // When
        RedirectView redirectView = userController.setSelectedAppsEdit(userId.toString(), apps, session);

        // Then - should redirect to cya page when empty apps list
        assertThat(redirectView.getUrl()).isEqualTo(String.format("/admin/users/edit/%s/roles-check-answer", userId));
        assertThat(session.getAttribute("selectedApps")).isNotNull();
        assertThat(session.getAttribute("editUserAllSelectedRoles")).isNotNull();
        @SuppressWarnings("unchecked")
        List<String> returnedApps = (List<String>) session.getAttribute("selectedApps");
        assertThat(returnedApps).isEmpty();
        Map editUserAllSelectedRoles = (Map) session.getAttribute("editUserAllSelectedRoles");
        assertThat(editUserAllSelectedRoles).isEmpty();
    }

    @Test
    public void testSetSelectedAppsEdit_shouldCleanUpRoleDataWhenAppsDeselected() {
        // Given
        String app1Id = "app1";
        String app2Id = "app2";
        String app3Id = "app3";

        MockHttpSession session = new MockHttpSession();

        // Mock AppDto objects with ordinals for sorting (only for selected apps)
        AppDto app1 = AppDto.builder().id(app1Id).ordinal(1).build();
        AppDto app3 = AppDto.builder().id(app3Id).ordinal(3).build();
        when(userService.getAppByAppId(app1Id)).thenReturn(Optional.of(app1));
        when(userService.getAppByAppId(app3Id)).thenReturn(Optional.of(app3));

        // Setup initial state: 3 apps selected with role data
        session.setAttribute("selectedApps", List.of(app1Id, app2Id, app3Id));
        Map<Integer, List<String>> existingRoles = new HashMap<>();
        existingRoles.put(0, List.of("role1", "role2")); // app1 roles
        existingRoles.put(1, List.of("role3")); // app2 roles
        existingRoles.put(2, List.of("role4", "role5")); // app3 roles
        session.setAttribute("editUserAllSelectedRoles", existingRoles);

        // When - user deselects app2, keeping only app1 and app3
        List<String> newApps = List.of(app1Id, app3Id);
        UUID userId = UUID.randomUUID();
        RedirectView redirectView = userController.setSelectedAppsEdit(userId.toString(), newApps, session);

        // Then
        assertThat(redirectView.getUrl()).isEqualTo(String.format("/admin/users/edit/%s/roles", userId));

        @SuppressWarnings("unchecked")
        List<String> updatedApps = (List<String>) session.getAttribute("selectedApps");
        assertThat(updatedApps).containsExactly(app1Id, app3Id);

        @SuppressWarnings("unchecked")
        Map<Integer, List<String>> updatedRoles = (Map<Integer, List<String>>) session
                .getAttribute("editUserAllSelectedRoles");
        assertThat(updatedRoles).hasSize(2);
        assertThat(updatedRoles.get(0)).containsExactly("role1", "role2"); // app1 roles preserved at index 0
        assertThat(updatedRoles.get(1)).containsExactly("role4", "role5"); // app3 roles moved to index 1
        assertThat(updatedRoles.get(2)).isNull(); // app2 roles removed
    }

    @Test
    public void testSetSelectedAppsEdit_shouldHandleNoExistingRoleData() {
        // Given
        UUID userId = UUID.randomUUID();
        String app1Id = "app1";
        String app2Id = "app2";

        MockHttpSession session = new MockHttpSession();

        // Mock AppDto objects with ordinals for sorting
        AppDto app1 = AppDto.builder().id(app1Id).ordinal(1).build();
        AppDto app2 = AppDto.builder().id(app2Id).ordinal(2).build();
        when(userService.getAppByAppId(app1Id)).thenReturn(Optional.of(app1));
        when(userService.getAppByAppId(app2Id)).thenReturn(Optional.of(app2));

        // Setup initial state: no previous selectedApps or role data
        List<String> newApps = List.of(app1Id, app2Id);

        // When
        RedirectView redirectView = userController.setSelectedAppsEdit(userId.toString(), newApps, session);

        // Then
        assertThat(redirectView.getUrl()).isEqualTo(String.format("/admin/users/edit/%s/roles", userId));

        @SuppressWarnings("unchecked")
        List<String> updatedApps = (List<String>) session.getAttribute("selectedApps");
        assertThat(updatedApps).containsExactly(app1Id, app2Id);

        // Should not have created editUserAllSelectedRoles since there was no existing
        // data to clean
        assertThat(session.getAttribute("editUserAllSelectedRoles")).isNull();
    }

    @Test
    void editUserRolesCheckAnswer() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440000"; // Valid UUID
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString(userId))
                .userType(UserType.EXTERNAL)
                .build();
        when(userService.getUserProfileById(userId.toString())).thenReturn(Optional.ofNullable(userProfile));

        MockHttpSession testSession = new MockHttpSession();

        // Simulate roles for previous apps already selected
        Map<Integer, List<String>> existingRoles = new HashMap<>();
        UUID role1 = UUID.randomUUID();
        UUID role2 = UUID.randomUUID();
        UUID appId1 = UUID.randomUUID();
        UUID appId2 = UUID.randomUUID();
        testSession.setAttribute("selectedApps", List.of(appId1.toString(), appId2.toString()));
        existingRoles.put(0, List.of(role1.toString(), role2.toString()));
        existingRoles.put(1, List.of());
        UUID role3 = UUID.randomUUID();
        UUID appId3 = UUID.randomUUID();
        AppDto app1 = AppDto.builder().id(appId1.toString()).name("app1").enabled(true).build();
        AppDto app2 = AppDto.builder().id(appId2.toString()).name("app2").enabled(true).build();
        AppDto app3 = AppDto.builder().id(appId3.toString()).name("app3").enabled(true).build();
        AppRoleDto app1Role1Dto = AppRoleDto.builder().id(role1.toString())
                .app(app1).name("role1").description("role1").build();
        AppRoleDto app1Role2Dto = AppRoleDto.builder().id(role2.toString())
                .app(app1).name("role2").description("role2").build();
        AppRoleDto app1Role3Dto = AppRoleDto.builder().id(role2.toString())
                .app(app1).name("role3").description("role3").build();
        Map<String, AppRoleDto> app1Roles = Map.of(role1.toString(), app1Role1Dto, role2.toString(), app1Role2Dto,
                role3.toString(), app1Role3Dto);
        testSession.setAttribute("editUserAllSelectedRoles", existingRoles);
        when(userService.getRolesByIdIn(any())).thenReturn(app1Roles);
        when(userService.getAppsByUserType(any())).thenReturn(List.of(app1, app2, app3));
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.canUserAssignRolesForApp(any(), any())).thenReturn(true, true, false);
        // When
        model = new ExtendedModelMap();
        String view = userController.editUserRolesCheckAnswer(userId, null, model, testSession, authentication);

        // Then - should complete editing and redirect to manage user
        assertThat(view).isEqualTo("edit-user-roles-check-answer");
        Map<String, List<UserRole>> selectedAppRolesGrouped = (Map<String, List<UserRole>>) model
                .getAttribute("selectedAppRolesGrouped");
        assertThat(selectedAppRolesGrouped).hasSize(2);
        assertThat(selectedAppRolesGrouped.get("app1")).isNotNull();
        assertThat(selectedAppRolesGrouped.get("app1").size()).isEqualTo(2);
        assertThat(selectedAppRolesGrouped.get("app2")).isNotNull();
        assertThat(selectedAppRolesGrouped.get("app2").size()).isEqualTo(1);
    }

    @Test
    void editUserRolesCheckAnswerWithDisabledApps() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440000"; // Valid UUID
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString(userId))
                .userType(UserType.EXTERNAL)
                .build();
        when(userService.getUserProfileById(userId.toString())).thenReturn(Optional.ofNullable(userProfile));

        MockHttpSession testSession = new MockHttpSession();

        // Simulate roles for previous apps already selected
        Map<Integer, List<String>> existingRoles = new HashMap<>();
        final UUID role1 = UUID.randomUUID();
        final UUID role2 = UUID.randomUUID();
        final UUID role3 = UUID.randomUUID();
        final UUID appId1 = UUID.randomUUID();
        final UUID appId2 = UUID.randomUUID();
        testSession.setAttribute("selectedApps", List.of(appId1.toString(), appId2.toString()));
        existingRoles.put(0, List.of(role1.toString(), role3.toString()));
        existingRoles.put(1, List.of());
        UUID appId3 = UUID.randomUUID();
        AppDto app1 = AppDto.builder().id(appId1.toString()).name("app1").enabled(true).build();
        AppDto app2 = AppDto.builder().id(appId2.toString()).name("app2").enabled(true).build();
        AppDto app3 = AppDto.builder().id(appId3.toString()).name("app3").enabled(false).build();
        AppRoleDto app1Role1Dto = AppRoleDto.builder().id(role1.toString())
                .app(app1).name("role1").build();
        AppRoleDto app1Role2Dto = AppRoleDto.builder().id(role2.toString())
                .app(app1).name("role2").build();
        AppRoleDto app1Role3Dto = AppRoleDto.builder().id(role2.toString())
                .app(app3).name("role3").build();
        Map<String, AppRoleDto> app1Roles = Map.of(role1.toString(), app1Role1Dto, role2.toString(), app1Role2Dto,
                role3.toString(), app1Role3Dto);
        testSession.setAttribute("editUserAllSelectedRoles", existingRoles);
        when(userService.getRolesByIdIn(any())).thenReturn(app1Roles);
        when(userService.getAppsByUserType(any())).thenReturn(List.of(app1, app2, app3));
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.canUserAssignRolesForApp(any(), any())).thenReturn(true, true, false);
        // When
        model = new ExtendedModelMap();
        String view = userController.editUserRolesCheckAnswer(userId, null, model, testSession, authentication);

        // Then - should complete editing and redirect to manage user
        assertThat(view).isEqualTo("edit-user-roles-check-answer");
        Map<String, List<UserRole>> selectedAppRolesGrouped = (Map<String, List<UserRole>>) model
                .getAttribute("selectedAppRolesGrouped");
        assertThat(selectedAppRolesGrouped).hasSize(3);
        assertThat(selectedAppRolesGrouped.get("app1")).isNotNull();
        assertThat(selectedAppRolesGrouped.get("app2")).isNotNull();
        assertThat(selectedAppRolesGrouped.get("app3")).isNotNull();
    }

    @Test
    void editUserRolesCheckAnswer_index_error() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440000"; // Valid UUID
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString(userId))
                .userType(UserType.EXTERNAL)
                .build();
        when(userService.getUserProfileById(userId.toString())).thenReturn(Optional.ofNullable(userProfile));

        MockHttpSession testSession = new MockHttpSession();

        // Simulate roles for previous apps already selected
        Map<Integer, List<String>> existingRoles = new HashMap<>();
        UUID role1 = UUID.randomUUID();
        UUID role2 = UUID.randomUUID();
        UUID appId1 = UUID.randomUUID();
        testSession.setAttribute("selectedApps", List.of(appId1.toString()));
        existingRoles.put(0, List.of(role1.toString(), role2.toString()));
        existingRoles.put(1, List.of());
        UUID role3 = UUID.randomUUID();
        UUID appId3 = UUID.randomUUID();
        AppDto app1 = AppDto.builder().id(appId1.toString()).name("app1").enabled(true).build();
        UUID appId2 = UUID.randomUUID();
        AppDto app2 = AppDto.builder().id(appId2.toString()).name("app2").enabled(true).build();
        AppDto app3 = AppDto.builder().id(appId3.toString()).name("app3").enabled(true).build();
        AppRoleDto app1Role1Dto = AppRoleDto.builder().id(role1.toString())
                .app(app1).name("role1").description("role1").build();
        AppRoleDto app1Role2Dto = AppRoleDto.builder().id(role2.toString())
                .app(app1).name("role2").description("role2").build();
        AppRoleDto app1Role3Dto = AppRoleDto.builder().id(role2.toString())
                .app(app1).name("role3").description("role3").build();
        Map<String, AppRoleDto> app1Roles = Map.of(role1.toString(), app1Role1Dto, role2.toString(), app1Role2Dto,
                role3.toString(), app1Role3Dto);
        testSession.setAttribute("editUserAllSelectedRoles", existingRoles);
        when(userService.getRolesByIdIn(any())).thenReturn(app1Roles);
        when(userService.getAppsByUserType(any())).thenReturn(List.of(app1, app2, app3));
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.canUserAssignRolesForApp(any(), any())).thenReturn(true, true, false);
        // When
        model = new ExtendedModelMap();
        String view = userController.editUserRolesCheckAnswer(userId, null, model, testSession, authentication);

        // Then - should complete editing and redirect to manage user
        assertThat(view).isEqualTo("edit-user-roles-check-answer");
        Map<String, List<UserRole>> selectedAppRolesGrouped = (Map<String, List<UserRole>>) model
                .getAttribute("selectedAppRolesGrouped");
        assertThat(selectedAppRolesGrouped).hasSize(2);
        assertThat(selectedAppRolesGrouped.get("Unknown app")).isNotNull();
        assertThat(selectedAppRolesGrouped.get("app1")).isNotNull();
        String error = model.getAttribute("errorMessage").toString();
        assertThat(error).isEqualTo("Unknown app selected, please re-select apps");
    }

    @Test
    void editUserRolesCheckAnswer_shouldRedirectIfEmpty() {
        UUID userId = UUID.randomUUID();
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(userId)
                .userType(UserType.EXTERNAL)
                .build();
        when(userService.getUserProfileById(userId.toString())).thenReturn(Optional.ofNullable(userProfile));
        HttpSession session = new MockHttpSession();
        // When
        String redirect = userController.editUserRolesCheckAnswer(userId.toString(), null, model, session,
                authentication);

        // Then - should redirect back when role coverage exception thrown
        assertThat(redirect).isEqualTo("redirect:/admin/journey-completed");
    }

    @Test
    public void editUserRolesCheckAnswerSubmit() {
        // Given
        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("tester");
        when(loginService.getCurrentUser(authentication)).thenReturn(currentUserDto);
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        UUID userId = UUID.randomUUID();
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(userId)
                .userType(UserType.EXTERNAL)
                .build();
        when(userService.getUserProfileById(userId.toString())).thenReturn(Optional.ofNullable(userProfile));
        HttpSession session = new MockHttpSession();
        when(roleAssignmentService.canAssignRole(any(), any())).thenReturn(true);
        when(userService.updateUserRoles(userId.toString(), new ArrayList<>(), new ArrayList<>(),
                currentUserDto.getUserId())).thenReturn(Map.of("diff", "changed"));
        session.setAttribute("editUserAllSelectedRoles", new HashMap<>());
        // When
        String redirect = userController.editUserRolesCheckAnswerSubmit(userId.toString(), session, authentication);

        // Then
        assertThat(redirect).isEqualTo("redirect:/admin/users/edit/" + userId + "/confirmation");
        verify(userService).updateUserRoles(eq(userId.toString()), any(), any(), any());
        verify(eventService).logEvent(any());
    }

    @Test
    public void editUserRolesCheckAnswerSubmit_shouldRedirectIfEmpty() {
        UUID userId = UUID.randomUUID();
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(userId)
                .userType(UserType.EXTERNAL)
                .build();
        when(userService.getUserProfileById(userId.toString())).thenReturn(Optional.ofNullable(userProfile));
        HttpSession session = new MockHttpSession();
        // When
        String redirect = userController.editUserRolesCheckAnswerSubmit(userId.toString(), session, authentication);

        // Then - should redirect back when role coverage exception thrown
        assertThat(redirect).isEqualTo("redirect:/admin/journey-completed");
    }

    @Test
    public void editUserRolesCheckAnswerSubmit_shouldHandleException() {
        // Given
        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("tester");
        when(loginService.getCurrentUser(authentication)).thenReturn(currentUserDto);
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        UUID userId = UUID.randomUUID();
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(userId)
                .userType(UserType.EXTERNAL)
                .build();
        when(userService.getUserProfileById(userId.toString())).thenReturn(Optional.ofNullable(userProfile));
        HttpSession session = new MockHttpSession();
        when(roleAssignmentService.canAssignRole(any(), any())).thenReturn(true);
        when(userService.updateUserRoles(userId.toString(), new ArrayList<>(), new ArrayList<>(),
                currentUserDto.getUserId()))
                .thenReturn(
                        Map.of("error", "Attempt to remove own External User Manager, from user profile " + userId));
        session.setAttribute("editUserAllSelectedRoles", new HashMap<>());
        // When
        String redirect = userController.editUserRolesCheckAnswerSubmit(userId.toString(), session, authentication);

        // Then - should redirect back when role coverage exception thrown
        assertThat(redirect).isEqualTo(String.format("redirect:/admin/users/edit/%s/roles-check-answer?errorMessage=%s",
                userId, UriUtils.encodeQueryParam(
                        "Attempt to remove own External User Manager, from user profile " + userId,
                        StandardCharsets.UTF_8)));
    }

    @Test
    public void editUserRolesCheckAnswerSubmit_shouldRedirectToConfirmation_whenDuplicateRoleViolationOccurs() {
        // Given
        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("tester");
        when(loginService.getCurrentUser(authentication)).thenReturn(currentUserDto);
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        UUID userId = UUID.randomUUID();
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(userId)
                .userType(UserType.EXTERNAL)
                .build();
        when(userService.getUserProfileById(userId.toString())).thenReturn(Optional.ofNullable(userProfile));
        HttpSession session = new MockHttpSession();
        session.setAttribute("editUserAllSelectedRoles", new HashMap<>());
        when(roleAssignmentService.canAssignRole(any(), any())).thenReturn(true);
        when(userService.updateUserRoles(any(), any(), any(), any()))
                .thenThrow(new DataIntegrityViolationException(
                        "could not execute statement; constraint [user_profile_app_role_pkey]"));

        // When
        String redirect = userController.editUserRolesCheckAnswerSubmit(userId.toString(), session, authentication);

        // Then - duplicate key violation is handled gracefully; user still reaches
        // confirmation
        assertThat(redirect).isEqualTo("redirect:/admin/users/edit/" + userId + "/confirmation");
    }

    @Test
    public void editUserRolesCheckAnswerSubmit_shouldRedirectToConfirmation_whenTechServicesExceptionOccurs() {
        // Given
        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("tester");
        when(loginService.getCurrentUser(authentication)).thenReturn(currentUserDto);
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        UUID userId = UUID.randomUUID();
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(userId)
                .userType(UserType.EXTERNAL)
                .build();
        when(userService.getUserProfileById(userId.toString())).thenReturn(Optional.ofNullable(userProfile));
        HttpSession session = new MockHttpSession();
        session.setAttribute("editUserAllSelectedRoles", new HashMap<>());
        when(roleAssignmentService.canAssignRole(any(), any())).thenReturn(true);
        when(userService.updateUserRoles(any(), any(), any(), any()))
                .thenThrow(new TechServicesClientException(
                        "Error while sending security group changes to Tech Services."));

        // When
        String redirect = userController.editUserRolesCheckAnswerSubmit(userId.toString(), session, authentication);

        // Then - concurrent Tech Services failure is handled gracefully; user still
        // reaches confirmation
        assertThat(redirect).contains("redirect:/admin/users/edit/" + userId + "/roles-check-answer");
    }

    // ===== NEW EDIT USER FUNCTIONALITY TESTS =====

    @Test
    void editUserDetails_shouldPopulateFormAndReturnView() {
        // Given
        String userId = "user123";
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);
        entraUser.setFirstName("John");
        entraUser.setLastName("Doe");
        entraUser.setEmail("john.doe@example.com");

        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .build();

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));

        // When
        String view = userController.editUserDetails(userId, model, session);

        // Then
        assertThat(view).isEqualTo("edit-user-details");
        assertThat(model.getAttribute("user")).isEqualTo(userProfile);

        EditUserDetailsForm form = (EditUserDetailsForm) model.getAttribute("editUserDetailsForm");
        assertThat(form).isNotNull();
        assertThat(form.getFirstName()).isEqualTo("John");
        assertThat(form.getLastName()).isEqualTo("Doe");
        assertThat(form.getEmail()).isEqualTo("john.doe@example.com");

        verify(userService).getUserProfileById(userId);
    }

    @Test
    void editUserDetails_shouldThrowExceptionWhenUserNotFound() {
        // Given
        String userId = "nonexistent";
        when(userService.getUserProfileById(userId)).thenReturn(Optional.empty());

        // When & Then
        Assertions.assertThrows(NoSuchElementException.class,
                () -> userController.editUserDetails(userId, model, session));
    }

    @Test
    void updateUserDetails_shouldUpdateUserAndRedirectWithSameEmail() throws IOException {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440000";
        EditUserDetailsForm form = new EditUserDetailsForm();
        form.setFirstName("Jane");
        form.setLastName("Smith");
        form.setEmail("jane.smith@example.com");

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(false);
        MockHttpSession testSession = new MockHttpSession();
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(EntraUserDto.builder()
                        .email("jane.smith@example.com").build())
                .build();
        RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));

        // When
        String view = userController.updateUserDetails(userId, form, bindingResult, testSession, model,
                redirectAttributes, authentication);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/users/manage/" + userId);
        assertThat(testSession.getAttribute("editUserDetailsForm")).isNull();
        assertThat(redirectAttributes.getFlashAttributes().get("isEditUserSuccess"))
                .isEqualTo(true);
    }

    @Test
    void updateUserDetails_ShouldUpdateUserAndRedirectWithDifferentEmail() throws IOException {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440000";
        EditUserDetailsForm form = new EditUserDetailsForm();
        form.setFirstName("Jane");
        form.setLastName("Smith");
        form.setEmail("jane.test@example.com");

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(false);
        MockHttpSession testSession = new MockHttpSession();
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(EntraUserDto.builder()
                        .email("jane.smith@example.com").build())
                .build();
        RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));

        // When
        String view = userController.updateUserDetails(userId, form, bindingResult, testSession, model,
                redirectAttributes, authentication);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/users/manage/" + userId);
        assertThat(testSession.getAttribute("editUserDetailsForm")).isNull();
        assertThat(redirectAttributes.getFlashAttributes().get("isEditUserSuccess"))
                .isEqualTo(true);
    }

    @Test
    void updateUserDetails_shouldReturnToFormOnValidationErrors_InvalidDomain() throws IOException {
        // Given
        final String userId = "user123";
        EditUserDetailsForm form = new EditUserDetailsForm();
        form.setFirstName("Jane");
        form.setLastName("Smith");
        form.setEmail("invalidDomain");

        EntraUserDto entraUser = new EntraUserDto();
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .build();
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);
        MockHttpSession testSession = new MockHttpSession();

        // When
        String view = userController.updateUserDetails(userId, form, bindingResult, testSession, model,
                redirectAttributes, authentication);

        // Then
        assertThat(view).isEqualTo("edit-user-details");
        verify(bindingResult).rejectValue("email", "email.invalidDomain",
                "The email address domain is not valid or cannot receive emails.");
    }

    @Test
    void updateUserDetails_shouldReturnToFormOnValidationErrors_emailAddressIsAlreadyAssociatedWithAnotherUser()
            throws IOException {
        // Given
        final String userId = "user123";
        EditUserDetailsForm form = new EditUserDetailsForm();
        form.setFirstName("Jane");
        form.setLastName("Smith");
        form.setEmail("jane.smith@example.com");

        EntraUserDto entraUser = new EntraUserDto();
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .build();
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));
        when(userService.userExistsByEmail(anyString())).thenReturn(true);
        when(emailValidationService.isValidEmailDomain(anyString())).thenReturn(true);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);
        MockHttpSession testSession = new MockHttpSession();

        // When
        String view = userController.updateUserDetails(userId, form, bindingResult, testSession, model,
                redirectAttributes, authentication);

        // Then
        assertThat(view).isEqualTo("edit-user-details");
        verify(bindingResult).rejectValue("email", "error.email",
                "This email address is already associated with another user.");
    }

    @Test
    void updateUserDetails_shouldReturnToFormOnValidationErrors_emailAddressIsAlreadyRegisteredMultiFirmUser()
            throws IOException {
        // Given
        final String userId = "user123";
        EditUserDetailsForm form = new EditUserDetailsForm();
        form.setFirstName("Jane");
        form.setLastName("Smith");
        form.setEmail("jane.smith@example.com");

        EntraUserDto entraUser = new EntraUserDto();
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .build();
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));
        when(userService.userExistsByEmail(anyString())).thenReturn(true);
        when(userService.isMultiFirmUserByEmail(anyString())).thenReturn(true);
        when(emailValidationService.isValidEmailDomain(anyString())).thenReturn(true);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);
        MockHttpSession testSession = new MockHttpSession();

        // When
        String view = userController.updateUserDetails(userId, form, bindingResult, testSession, model,
                redirectAttributes, authentication);

        // Then
        assertThat(view).isEqualTo("edit-user-details");
        verify(bindingResult).rejectValue("email", "error.email",
                "This email address is already registered as a multi-firm user.");
    }

    @Test
    void editUserApps_shouldPopulateAppsAndReturnView() {
        // Given
        String userId = "user123";
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);

        AppDto app1 = new AppDto();
        app1.setId("app1");
        app1.setName("App 1");
        app1.setEnabled(true);

        AppDto app2 = new AppDto();
        app2.setId("app2");
        app2.setName("App 2");
        app2.setEnabled(true);

        Set<AppDto> userApps = Set.of(app1);
        List<AppDto> allApps = List.of(app1, app2);

        final UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .userType(UserType.EXTERNAL)
                .build();

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));
        when(userService.getUserAppsByUserId(userId)).thenReturn(userApps);
        when(userService.getAppsByUserType(UserType.EXTERNAL)).thenReturn(allApps);
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.canUserAssignRolesForApp(any(), any())).thenReturn(true);

        // When
        String view = userController.editUserApps(userId, null, model, session, authentication);

        // Then
        assertThat(view).isEqualTo("edit-user-apps");
        assertThat(model.getAttribute("user")).isEqualTo(userProfile);

        @SuppressWarnings("unchecked")
        List<AppDto> apps = (List<AppDto>) model.getAttribute("apps");
        assertThat(apps).hasSize(2);
        assertThat(apps.get(0).isSelected()).isTrue(); // app1 should be selected
        assertThat(apps.get(1).isSelected()).isFalse(); // app2 should not be selected
    }

    @Test
    void setSelectedAppsEdit_shouldStoreAppsInSessionAndRedirect() {
        // Given
        String userId = "550e8400-e29b-41d4-a716-446655440000"; // Valid UUID
        List<String> apps = List.of("app1", "app2");
        MockHttpSession testSession = new MockHttpSession();

        AppDto app1 = AppDto.builder().id("app1").ordinal(1).build();
        AppDto app2 = AppDto.builder().id("app2").ordinal(2).build();
        when(userService.getAppByAppId("app1")).thenReturn(Optional.of(app1));
        when(userService.getAppByAppId("app2")).thenReturn(Optional.of(app2));

        // When
        RedirectView redirectView = userController.setSelectedAppsEdit(userId, apps, testSession);

        // Then
        assertThat(redirectView.getUrl()).isEqualTo("/admin/users/edit/" + userId + "/roles");
        assertThat(testSession.getAttribute("selectedApps")).isEqualTo(apps);
    }

    @Test
    void editUserOffices_shouldPopulateOfficesAndReturnView() {
        // Given
        String userId = "user123";
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);

        UserProfileDto userProfileDto = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .build();

        Office.Address address = Office.Address.builder().addressLine1("addressLine1").city("city").postcode("pst_code")
                .build();
        Office office1 = Office.builder().id(UUID.randomUUID()).address(address).build();
        OfficeDto office1Dto = OfficeDto.builder().id(office1.getId())
                .address(OfficeDto.AddressDto.builder().addressLine1(address.getAddressLine1())
                        .city(address.getCity()).postcode(address.getPostcode()).build())
                .build();
        Office office2 = Office.builder().id(UUID.randomUUID()).address(address).build();
        List<Office> allOffices = List.of(office1, office2);

        List<OfficeDto> userOffices = List.of(office1Dto);

        // Mock user firms for the new firmService call
        FirmDto firmDto = FirmDto.builder().id(UUID.randomUUID()).build();
        List<FirmDto> userFirms = List.of(firmDto);

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfileDto));
        when(firmService.getUserFirmsByUserId(userId)).thenReturn(userFirms);
        when(officeService.getOfficesByFirms(anyList())).thenReturn(allOffices);
        when(userService.getUserOfficesByUserId(userId)).thenReturn(userOffices);
        UserProfile userProfile = UserProfile.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .appRoles(Set.of(
                        AppRole.builder()
                                .name("Firm User Manager")
                                .build()))
                .build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(userProfile);

        MockHttpSession testSession = new MockHttpSession();

        // When
        String view = userController.editUserOffices(userId, model, authentication, testSession);

        // Then
        assertThat(view).isEqualTo("edit-user-offices");
        assertThat(model.getAttribute("user")).isEqualTo(userProfileDto);
        assertThat(model.getAttribute("hasAllOffices")).isEqualTo(false);
        assertThat(model.getAttribute("hasNoOffices")).isEqualTo(false);
        assertThat(model.getAttribute("shouldShowNoOffice")).isEqualTo(false);

        @SuppressWarnings("unchecked")
        List<OfficeModel> offices = (List<OfficeModel>) model.getAttribute("officeData");
        assertThat(offices).hasSize(2);
        assertThat(offices.get(0).isSelected()).isTrue(); // office1 should be selected
        assertThat(offices.get(1).isSelected()).isFalse(); // office2 should not be selected
    }

    @Test
    void editUserOffices_shouldHandleAccessToAllOffices() {
        // Given
        String userId = "user123";
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);

        UserProfileDto userProfileDto = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .unrestrictedOfficeAccess(true)
                .build();

        Office.Address address = Office.Address.builder().addressLine1("addressLine1").city("city").postcode("pst_code")
                .build();
        Office office1 = Office.builder().id(UUID.randomUUID()).address(address).build();
        Office office2 = Office.builder().id(UUID.randomUUID()).address(address).build();
        List<Office> allOffices = List.of(office1, office2);

        List<OfficeDto> userOffices = List.of(); // User has access to all offices

        // Mock user firms for the new firmService call
        FirmDto firmDto = FirmDto.builder().id(UUID.randomUUID()).build();
        List<FirmDto> userFirms = List.of(firmDto);

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfileDto));
        when(firmService.getUserFirmsByUserId(userId)).thenReturn(userFirms);
        when(officeService.getOfficesByFirms(anyList())).thenReturn(allOffices);
        when(userService.getUserOfficesByUserId(userId)).thenReturn(userOffices);
        MockHttpSession testSession = new MockHttpSession();
        UserProfile userProfile = UserProfile.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .appRoles(Set.of(
                        AppRole.builder()
                                .name("Firm User Manager")
                                .build()))
                .build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(userProfile);

        // When
        String view = userController.editUserOffices(userId, model, authentication, testSession);

        // Then
        assertThat(view).isEqualTo("edit-user-offices");
        assertThat(model.getAttribute("hasAllOffices")).isEqualTo(true);
        assertThat(model.getAttribute("hasNoOffices")).isEqualTo(false);
        assertThat(model.getAttribute("shouldShowNoOffice")).isEqualTo(false);

        @SuppressWarnings("unchecked")
        List<OfficeModel> offices = (List<OfficeModel>) model.getAttribute("officeData");
        assertThat(offices).hasSize(2);
        // All offices should be selected when user has access to all
        assertThat(offices.get(0).isSelected()).isFalse();
        assertThat(offices.get(1).isSelected()).isFalse();
    }

    @Test
    void editUserOffices_shouldHandleAccessToNoOffices() {
        // Given
        String userId = "user123";
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);

        UserProfileDto userProfileDto = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .unrestrictedOfficeAccess(false)
                .build();

        Office.Address address = Office.Address.builder().addressLine1("addressLine1").city("city").postcode("pst_code")
                .build();
        Office office1 = Office.builder().id(UUID.randomUUID()).address(address).build();
        Office office2 = Office.builder().id(UUID.randomUUID()).address(address).build();
        List<Office> allOffices = List.of(office1, office2);

        List<OfficeDto> userOffices = List.of(); // User has access to all offices

        // Mock user firms for the new firmService call
        FirmDto firmDto = FirmDto.builder().id(UUID.randomUUID()).build();
        List<FirmDto> userFirms = List.of(firmDto);

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfileDto));
        when(firmService.getUserFirmsByUserId(userId)).thenReturn(userFirms);
        when(officeService.getOfficesByFirms(anyList())).thenReturn(allOffices);
        when(userService.getUserOfficesByUserId(userId)).thenReturn(userOffices);
        MockHttpSession testSession = new MockHttpSession();
        UserProfile userProfile = UserProfile.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .appRoles(Set.of(
                        AppRole.builder()
                                .name("Firm User Manager")
                                .build()))
                .build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(userProfile);

        // When
        String view = userController.editUserOffices(userId, model, authentication, testSession);

        // Then
        assertThat(view).isEqualTo("edit-user-offices");
        assertThat(model.getAttribute("hasAllOffices")).isEqualTo(false);
        assertThat(model.getAttribute("hasNoOffices")).isEqualTo(true);
        assertThat(model.getAttribute("shouldShowNoOffice")).isEqualTo(false);

        @SuppressWarnings("unchecked")
        List<OfficeModel> offices = (List<OfficeModel>) model.getAttribute("officeData");
        assertThat(offices).hasSize(2);
        // All offices should be selected when user has access to all
        assertThat(offices.get(0).isSelected()).isFalse();
        assertThat(offices.get(1).isSelected()).isFalse();
    }

    @Test
    void editUserOffices_shouldShowNoOfficesWithExternalUserAdmin() {
        // Given
        String userId = "user123";
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);
        entraUser.setMultiFirmUser(false);

        UserProfileDto userProfileDto = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .userProfileStatus(UserProfileStatus.COMPLETE)
                .unrestrictedOfficeAccess(false)
                .appRoles(List.of(AppRoleDto.builder()
                        .name("other role")
                        .build()))
                .build();

        Office.Address address = Office.Address.builder().addressLine1("addressLine1").city("city").postcode("pst_code")
                .build();
        Office office1 = Office.builder().id(UUID.randomUUID()).address(address).build();
        Office office2 = Office.builder().id(UUID.randomUUID()).address(address).build();
        List<Office> allOffices = List.of(office1, office2);

        List<OfficeDto> userOffices = List.of(); // User has access to all offices

        // Mock user firms for the new firmService call
        FirmDto firmDto = FirmDto.builder().id(UUID.randomUUID()).build();
        List<FirmDto> userFirms = List.of(firmDto);

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfileDto));
        when(firmService.getUserFirmsByUserId(userId)).thenReturn(userFirms);
        when(officeService.getOfficesByFirms(anyList())).thenReturn(allOffices);
        when(userService.getUserOfficesByUserId(userId)).thenReturn(userOffices);
        MockHttpSession testSession = new MockHttpSession();
        UserProfile userProfile = UserProfile.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .userProfileStatus(UserProfileStatus.PENDING)
                .appRoles(Set.of(
                        AppRole.builder()
                                .name(EXTERNAL_USER_ADMIN.getDescription())
                                .build()))
                .build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(userProfile);

        // When
        String view = userController.editUserOffices(userId, model, authentication, testSession);

        // Then
        assertThat(view).isEqualTo("edit-user-offices");
        assertThat(model.getAttribute("hasAllOffices")).isEqualTo(false);
        assertThat(model.getAttribute("hasNoOffices")).isEqualTo(true);
        assertThat(model.getAttribute("shouldShowNoOffice")).isEqualTo(true);

        @SuppressWarnings("unchecked")
        List<OfficeModel> offices = (List<OfficeModel>) model.getAttribute("officeData");
        assertThat(offices).hasSize(2);
        // All offices should be selected when user has access to all
        assertThat(offices.get(0).isSelected()).isFalse();
        assertThat(offices.get(1).isSelected()).isFalse();
    }

    @Test
    void editUserOffices_shouldNotShowNoOfficesWithExternalUserAdmin() {
        // Given
        String userId = "user123";
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);
        entraUser.setMultiFirmUser(false);

        UserProfileDto userProfileDto = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .userProfileStatus(UserProfileStatus.COMPLETE)
                .unrestrictedOfficeAccess(false)
                .appRoles(List.of(AppRoleDto.builder()
                        .name(FIRM_USER_MANAGER.getDescription())
                        .build()))
                .build();

        Office.Address address = Office.Address.builder().addressLine1("addressLine1").city("city").postcode("pst_code")
                .build();
        Office office1 = Office.builder().id(UUID.randomUUID()).address(address).build();
        Office office2 = Office.builder().id(UUID.randomUUID()).address(address).build();
        List<Office> allOffices = List.of(office1, office2);

        List<OfficeDto> userOffices = List.of(); // User has access to all offices

        // Mock user firms for the new firmService call
        FirmDto firmDto = FirmDto.builder().id(UUID.randomUUID()).build();
        List<FirmDto> userFirms = List.of(firmDto);

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfileDto));
        when(firmService.getUserFirmsByUserId(userId)).thenReturn(userFirms);
        when(officeService.getOfficesByFirms(anyList())).thenReturn(allOffices);
        when(userService.getUserOfficesByUserId(userId)).thenReturn(userOffices);
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("allSelectedRoles", Set.of(FIRM_USER_MANAGER.getDescription()));
        UserProfile userProfile = UserProfile.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .userProfileStatus(UserProfileStatus.PENDING)
                .appRoles(Set.of(
                        AppRole.builder()
                                .name(EXTERNAL_USER_ADMIN.getDescription())
                                .build()))
                .build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(userProfile);

        // When
        String view = userController.editUserOffices(userId, model, authentication, testSession);

        // Then
        assertThat(view).isEqualTo("edit-user-offices");
        assertThat(model.getAttribute("hasAllOffices")).isEqualTo(false);
        assertThat(model.getAttribute("hasNoOffices")).isEqualTo(true);
        assertThat(model.getAttribute("shouldShowNoOffice")).isEqualTo(false);

        @SuppressWarnings("unchecked")
        List<OfficeModel> offices = (List<OfficeModel>) model.getAttribute("officeData");
        assertThat(offices).hasSize(2);
        // All offices should be selected when user has access to all
        assertThat(offices.get(0).isSelected()).isFalse();
        assertThat(offices.get(1).isSelected()).isFalse();
    }

    @Test
    void updateUserOffices_shouldSaveOfficeForm() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440000";
        OfficesForm form = new OfficesForm();
        form.setOffices(List.of("ALL")); // Special value for "Access to all offices"

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(false);
        MockHttpSession testSession = new MockHttpSession();
        // When
        String view = userController.updateUserOffices(userId, form, bindingResult, model, testSession);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/users/edit/" + userId + "/offices-check-answer");
        assertThat(testSession.getAttribute("officesForm")).isNotNull();
    }

    @Test
    void updateUserOffices_shouldReturnToFormOnValidationErrors() {
        // Given
        final String userId = "user123";
        OfficesForm form = new OfficesForm();
        form.setOffices(List.of("office1"));

        EntraUserDto user = new EntraUserDto();
        OfficeModel.Address address = OfficeModel.Address.builder().addressLine1("addressLine1").city("city")
                .postcode("pst_code").build();
        List<OfficeModel> officeData = List.of(new OfficeModel("Test Office", address, "office1", true));

        Model sessionModel = new ExtendedModelMap();
        sessionModel.addAttribute("user", user);
        sessionModel.addAttribute("officeData", officeData);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("editUserOfficesModel", sessionModel);

        // When
        String view = userController.updateUserOffices(userId, form, bindingResult, model, testSession);

        // Then
        assertThat(view).isEqualTo("edit-user-offices");
        assertThat(model.getAttribute("user")).isEqualTo(user);
        assertThat(model.getAttribute("officeData")).isEqualTo(officeData);
    }

    @Test
    void updateUserOfficesCheck_shouldRedirectNullSessionForm() {
        // Given
        final String userId = "user123";
        MockHttpSession testSession = new MockHttpSession();
        // When
        String view = userController.updateUserOfficesCheck(userId, model, testSession);
        // Then
        assertThat(view).isEqualTo("redirect:/admin/journey-completed");
    }

    @ParameterizedTest
    @CsvSource({"ALL, false", "ALL, true", "office1, false", "office1, true"})
    void updateUserOfficesCheck_shouldRedirectWhenSessionModelIsMissingOrInvalid(
            String selectedOffice, boolean invalidModel) {
        MockHttpSession testSession = new MockHttpSession();
        OfficesForm form = new OfficesForm();
        form.setOffices(List.of(selectedOffice));
        testSession.setAttribute("officesForm", form);
        if (invalidModel) {
            testSession.setAttribute("editUserOfficesModel", "invalid");
        }
        String userId = UUID.randomUUID().toString();

        String view = userController.updateUserOfficesCheck(userId, model, testSession);

        assertThat(view).isEqualTo("redirect:/admin/users/edit/" + userId + "/offices");
    }

    @Test
    void updateUserOfficesCheck_All_shouldDisplay() {
        // Given
        final String userId = "user123";
        MockHttpSession testSession = new MockHttpSession();
        OfficesForm form = new OfficesForm();
        form.setOffices(List.of("ALL"));
        testSession.setAttribute("officesForm", form);
        Model modelFromSession = new ExtendedModelMap();
        modelFromSession.addAttribute("user", UserProfile.builder().build());
        testSession.setAttribute("editUserOfficesModel", modelFromSession);
        // When
        String view = userController.updateUserOfficesCheck(userId, model, testSession);
        // Then
        assertThat(view).isEqualTo("edit-user-offices-check-answer");
        assertThat(model.getAttribute("user")).isNotNull();
        assertThat(model.getAttribute("userOffices")).isNotNull();
        assertThat((List) model.getAttribute("userOffices")).isEmpty();
    }

    @Test
    void updateUserOfficesCheck_Selected_shouldDisplay() {
        // Given
        OfficeModel.Address address = OfficeModel.Address.builder().addressLine1("addressLine1").city("city")
                .postcode("pst_code").build();
        OfficeModel of1 = new OfficeModel();
        of1.setId("office1");
        of1.setAddress(address);
        OfficeModel of2 = new OfficeModel();
        of2.setId("office2");
        of2.setAddress(address);
        final String userId = "user123";
        MockHttpSession testSession = new MockHttpSession();
        OfficesForm form = new OfficesForm();
        form.setOffices(List.of("office1"));
        testSession.setAttribute("officesForm", form);
        Model modelFromSession = new ExtendedModelMap();
        modelFromSession.addAttribute("user", UserProfile.builder().build());
        List<OfficeModel> officeData = List.of(of1, of2);
        modelFromSession.addAttribute("officeData", officeData);
        testSession.setAttribute("editUserOfficesModel", modelFromSession);
        // When
        String view = userController.updateUserOfficesCheck(userId, model, testSession);
        // Then
        assertThat(view).isEqualTo("edit-user-offices-check-answer");
        assertThat(model.getAttribute("user")).isNotNull();
        assertThat(model.getAttribute("userOffices")).isNotNull();
        List<OfficeModel> selectOfficesDisplay = (List<OfficeModel>) model.getAttribute("userOffices");
        assertThat(selectOfficesDisplay).isNotEmpty();
        assertThat(selectOfficesDisplay.getFirst().getId()).isEqualTo(of1.getId());
        Map<String, List<OfficeModel>> officesByCity = (Map<String, List<OfficeModel>>) model
                .getAttribute("officesByCity");
        assertThat(officesByCity).isNotNull();
        assertThat(officesByCity).containsKey("city");
        assertThat(officesByCity.get("city")).containsExactly(of1);
    }

    @Test
    void updateUserOfficesCheck_Selected_shouldSortCitiesAlphabeticallyWithOtherCitiesLast() {
        // Given
        OfficeModel.Address londonAddress = OfficeModel.Address.builder().city("London").build();
        OfficeModel londonOffice = new OfficeModel();
        londonOffice.setId("office-london");
        londonOffice.setAddress(londonAddress);
        OfficeModel.Address birminghamAddress = OfficeModel.Address.builder().city("Birmingham").build();
        OfficeModel birminghamOffice = new OfficeModel();
        birminghamOffice.setId("office-birmingham");
        birminghamOffice.setAddress(birminghamAddress);
        OfficeModel.Address noCity = OfficeModel.Address.builder().build();
        OfficeModel noCityOffice = new OfficeModel();
        noCityOffice.setId("office-no-city");
        noCityOffice.setAddress(noCity);
        final String userId = "user123";
        MockHttpSession testSession = new MockHttpSession();
        OfficesForm form = new OfficesForm();
        form.setOffices(List.of("office-london", "office-birmingham", "office-no-city"));
        testSession.setAttribute("officesForm", form);
        Model modelFromSession = new ExtendedModelMap();
        modelFromSession.addAttribute("user", UserProfile.builder().build());
        modelFromSession.addAttribute("officeData", List.of(londonOffice, birminghamOffice, noCityOffice));
        testSession.setAttribute("editUserOfficesModel", modelFromSession);
        // When
        userController.updateUserOfficesCheck(userId, model, testSession);
        // Then
        Map<String, List<OfficeModel>> officesByCity = (Map<String, List<OfficeModel>>) model
                .getAttribute("officesByCity");
        assertThat(officesByCity).isNotNull();
        assertThat(officesByCity.keySet()).containsExactly("Birmingham", "London", "Other cities");
    }

    @Test
    void updateUserOfficesSubmit_shouldRedirectNullSessionForm() throws IOException {
        // Given
        final String userId = "user123";
        MockHttpSession testSession = new MockHttpSession();
        // When
        String view = userController.updateUserOfficesSubmit(userId, authentication, testSession);
        // Then
        assertThat(view).isEqualTo("redirect:/admin/journey-completed");
    }

    @Test
    void updateUserOfficesSubmit_shouldUpdateAndRedirectToConfirmation() throws IOException {
        // Given
        OfficesForm form = new OfficesForm();
        form.setOffices(List.of("office1", "office2"));

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("officesForm", form);
        testSession.setAttribute("editUserOfficesModel", model);
        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("tester");
        when(loginService.getCurrentUser(authentication)).thenReturn(currentUserDto);
        String userId = "550e8400-e29b-41d4-a716-446655440000";
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);

        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .build();
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));
        // When
        String view = userController.updateUserOfficesSubmit(userId, authentication, testSession);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/users/edit/" + userId + "/confirmation");
        verify(userService).updateUserOffices(userId, List.of("office1", "office2"));
        ArgumentCaptor<UpdateUserAuditEvent> captor = ArgumentCaptor.forClass(UpdateUserAuditEvent.class);
        verify(eventService).logEvent(captor.capture());
        UpdateUserAuditEvent updateUserAuditEvent = captor.getValue();
        assertThat(updateUserAuditEvent.getField()).isEqualTo("office");
        assertThat(testSession.getAttribute("editUserOfficesModel")).isNull();
        assertThat(testSession.getAttribute("officesForm")).isNull();
    }

    @Test
    void cancelUserEdit_shouldClearSessionAndRedirect() {
        // Given
        String userId = "550e8400-e29b-41d4-a716-446655440000";
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("selectedApps", List.of("app1"));
        testSession.setAttribute("editUserOfficesModel", new ExtendedModelMap());
        testSession.setAttribute("user", UserProfile.builder().build());
        testSession.setAttribute("officesForm", new OfficesForm());
        testSession.setAttribute("editUserAllSelectedRoles", new HashMap<>());
        testSession.setAttribute("editUserDetailsForm", new EditUserDetailsForm());
        // When
        String view = userController.cancelUserEdit(userId, testSession);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/users/manage/" + userId);
        assertThat(testSession.getAttribute("selectedApps")).isNull();
        assertThat(testSession.getAttribute("user")).isNull();
        assertThat(testSession.getAttribute("officesForm")).isNull();
        assertThat(testSession.getAttribute("editUserAllSelectedRoles")).isNull();
        assertThat(testSession.getAttribute("editUserDetailsForm")).isNull();
    }

    @Test
    void displayAllUsers_withBackButtonFalse_shouldUseNewFiltersAndStoreInSession() {
        PaginatedUsers paginatedUsers = new PaginatedUsers();
        paginatedUsers.setUsers(new ArrayList<>());

        MockHttpSession testSession = new MockHttpSession();
        // Pre-existing filters that should be overwritten
        Map<String, Object> oldFilters = Map.of("search", "old@test.com", "page", 5);
        testSession.setAttribute("userListFilters", oldFilters);

        EntraUser entraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        when(loginService.getCurrentEntraUser(any())).thenReturn(entraUser);
        when(userService.isInternal(any(UUID.class))).thenReturn(true);
        when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_INTERNAL_USER)).thenReturn(true);
        when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_EXTERNAL_USER)).thenReturn(false);
        when(userService.getPageOfUsersBySearch(any(UserSearchCriteria.class), anyInt(), anyInt(), any(), any()))
                .thenReturn(paginatedUsers);

        // backButton is false, new filter parameters provided
        String view = userController.displayAllUsers(20, 2, "firstName", "asc", "internal",
                "new@test.com", false, false, false, firmSearchForm, model, testSession, authentication);

        assertThat(view).isEqualTo("users");
        // Verify new filters were used - for internal user with VIEW_INTERNAL_USER
        // permission
        verify(userService).getPageOfUsersBySearch(
                any(UserSearchCriteria.class), eq(2), eq(20), eq("firstName"), eq("asc"));

        // Verify new filters were stored in session
        @SuppressWarnings("unchecked")
        Map<String, Object> storedFilters = (Map<String, Object>) testSession.getAttribute("userListFilters");
        assertThat(storedFilters.get("search")).isEqualTo("new@test.com");
        assertThat(storedFilters.get("page")).isEqualTo(2);
        assertThat(storedFilters.get("size")).isEqualTo(20);
        assertThat(storedFilters.get("sort")).isEqualTo("firstName");
        assertThat(storedFilters.get("direction")).isEqualTo("asc");
        assertThat(storedFilters.get("usertype")).isEqualTo("internal");
        assertThat(storedFilters.get("showFirmAdmins")).isEqualTo(false);
        assertThat(storedFilters.get("showMultiFirmUsers")).isEqualTo(false);
    }

    @Test
    void displayAllUsers_withBackButtonTrueButNoSessionFilters_shouldUseDefaults() {
        PaginatedUsers paginatedUsers = new PaginatedUsers();
        paginatedUsers.setUsers(new ArrayList<>());

        EntraUser entraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        when(loginService.getCurrentEntraUser(any())).thenReturn(entraUser);
        when(userService.isInternal(any(UUID.class))).thenReturn(false);
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(false);
        FirmDto firmDto = new FirmDto();
        firmDto.setId(UUID.randomUUID());
        when(firmService.getUserFirm(any())).thenReturn(Optional.of(firmDto));
        when(userService.getPageOfUsersBySearch(any(), anyInt(), anyInt(), any(), any()))
                .thenReturn(paginatedUsers);

        MockHttpSession testSession = new MockHttpSession();
        // No existing filters in session
        String view = userController.displayAllUsers(10, 1, null, null, null, "",
                false, true, false, firmSearchForm, model, testSession, authentication);

        assertThat(view).isEqualTo("users");
        verify(userService).getPageOfUsersBySearch(any(UserSearchCriteria.class), eq(1), eq(10), anyString(),
                anyString());
    }

    @Test
    void displayAllUsers_shouldHandleExternalUserWithFirms() {
        // Given
        PaginatedUsers paginatedUsers = new PaginatedUsers();
        paginatedUsers.setUsers(new ArrayList<>());
        paginatedUsers.setTotalUsers(5);
        paginatedUsers.setTotalPages(1);

        EntraUser externalUser = EntraUser.builder().id(UUID.randomUUID()).build();
        FirmDto userFirm = FirmDto.builder().id(UUID.randomUUID()).name("Firm 1").build();

        when(loginService.getCurrentEntraUser(authentication)).thenReturn(externalUser);
        when(userService.isInternal(any(UUID.class))).thenReturn(false);
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(false);
        when(firmService.getUserFirm(externalUser)).thenReturn(Optional.of(userFirm));
        when(session.getAttribute("userListFilters")).thenReturn(null);
        when(session.getAttribute("firmSearchForm")).thenReturn(null);
        when(userService.getPageOfUsersBySearch(any(), eq(1), eq(10), anyString(),
                anyString()))
                .thenReturn(paginatedUsers);

        when(session.getAttribute("successMessage")).thenReturn("User added successfully");

        String view = userController.displayAllUsers(10, 1, null, null, null, "",
                true, true, true, firmSearchForm, model, session, authentication);

        // Then
        assertThat(view).isEqualTo("users");
        assertThat(model.getAttribute("internal")).isEqualTo(false);
        assertThat(model.getAttribute("showFirmAdmins")).isEqualTo(true);
        assertThat(model.getAttribute("allowCreateUser")).isEqualTo(false);
        assertThat(model.getAttribute("showMultiFirmUsers")).isEqualTo(true);
        verify(firmService).getUserFirm(externalUser);
    }

    @Test
    void editUserRoles_shouldAutoPopulateSelectedAppsFromUserApps() {
        // Given
        String userId = "user123";
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);

        AppDto userApp1 = new AppDto();
        userApp1.setId("app1");
        AppDto userApp2 = new AppDto();
        userApp2.setId("app2");
        Set<AppDto> userApps = new LinkedHashSet<>();
        userApps.add(userApp1);
        userApps.add(userApp2);

        AppDto currentApp = new AppDto();
        currentApp.setId("app1");
        currentApp.setName("App 1");

        AppRoleDto role1 = new AppRoleDto();
        role1.setId(UUID.randomUUID().toString());
        role1.setUserTypeRestriction(new UserType[] { UserType.EXTERNAL });
        role1.setApp(currentApp);
        AppRoleDto role2 = new AppRoleDto();
        role2.setId(UUID.randomUUID().toString());
        role2.setUserTypeRestriction(new UserType[] { UserType.EXTERNAL });
        role2.setApp(currentApp);
        List<AppRoleDto> appRoles = List.of(role1, role2);

        final UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .userType(UserType.EXTERNAL)
                .build();

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));
        when(userService.getUserAppsByUserId(userId)).thenReturn(userApps);
        when(userService.getAppByAppId("app1")).thenReturn(Optional.of(currentApp));
        lenient().when(userService.getAppByAppId("app2")).thenReturn(Optional.of(userApp2));
        when(userService.getAppRolesByAppIdAndUserType(eq("app1"), any(), eq(null))).thenReturn(appRoles);
        lenient().when(userService.getAppRolesByAppId("app2")).thenReturn(List.of());
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());

        MockHttpSession testSession = new MockHttpSession(); // No selectedApps in session

        // When
        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String view = userController.editUserRoles(userId, 0, new RolesForm(), null, authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("edit-user-roles");
        @SuppressWarnings("unchecked")
        List<String> selectedApps = (List<String>) testSession.getAttribute("selectedApps");
        assertThat(selectedApps).containsExactlyInAnyOrder("app1", "app2");
    }

    @Test
    void editUserRoles_shouldShowAppsAndRolesInOrder() {
        // Given
        String userId = "user123";
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);

        AppDto app1 = AppDto.builder().id("app-one").name("app-one").ordinal(2).build();
        AppDto app2 = AppDto.builder().id("app-two").name("app-two").ordinal(1).build();
        AppDto app3 = AppDto.builder().id("app-three").name("app-three").ordinal(3).build();

        AppRoleDto a1r1 = AppRoleDto.builder().id(UUID.randomUUID().toString()).name("a1r1")
                .userTypeRestriction(new UserType[] { UserType.EXTERNAL }).app(app1).ordinal(3).build();
        AppRoleDto a1r2 = AppRoleDto.builder().id(UUID.randomUUID().toString()).name("a1r2")
                .userTypeRestriction(new UserType[] { UserType.EXTERNAL }).app(app1).ordinal(4).build();
        AppRoleDto a1r3 = AppRoleDto.builder().id(UUID.randomUUID().toString()).name("a1r3")
                .userTypeRestriction(new UserType[] { UserType.EXTERNAL }).app(app1).ordinal(1).build();
        AppRoleDto a1r4 = AppRoleDto.builder().id(UUID.randomUUID().toString()).name("a1r4")
                .userTypeRestriction(new UserType[] { UserType.EXTERNAL }).app(app1).ordinal(2).build();
        AppRoleDto a2r1 = AppRoleDto.builder().id(UUID.randomUUID().toString()).name("a2r1")
                .userTypeRestriction(new UserType[] { UserType.EXTERNAL }).app(app2).ordinal(2).build();
        AppRoleDto a2r2 = AppRoleDto.builder().id(UUID.randomUUID().toString()).name("a2r2")
                .userTypeRestriction(new UserType[] { UserType.EXTERNAL }).app(app2).ordinal(3).build();
        AppRoleDto a2r3 = AppRoleDto.builder().id(UUID.randomUUID().toString()).name("a2r3")
                .userTypeRestriction(new UserType[] { UserType.EXTERNAL }).app(app2).ordinal(1).build();

        Set<AppDto> userApps = new LinkedHashSet<>(Arrays.asList(app1, app2, app3));

        List<AppRoleDto> appRoles = List.of(a1r1, a1r2, a1r3, a1r4);

        final UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .userType(UserType.EXTERNAL)
                .build();

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));
        when(userService.getUserAppsByUserId(userId)).thenReturn(userApps);
        when(userService.getAppByAppId("app-one")).thenReturn(Optional.of(app1));
        lenient().when(userService.getAppByAppId("app-two")).thenReturn(Optional.of(app2));
        when(userService.getAppRolesByAppIdAndUserType(eq("app-one"), any(), eq(null))).thenReturn(appRoles);
        lenient().when(userService.getAppRolesByAppId("app-two")).thenReturn(List.of(a2r1, a2r2, a2r3));
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(appRoles);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());

        MockHttpSession testSession = new MockHttpSession(); // No selectedApps in session

        // When
        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String view = userController.editUserRoles(userId, 0, new RolesForm(), null, authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("edit-user-roles");
        assertThat(model.getAttribute("roles")).isNotNull();
        List<AppRoleViewModel> roles = (List<AppRoleViewModel>) model.getAttribute("roles");
        assertThat(roles.stream().map(AppRoleViewModel::getName)).containsExactly("a1r3", "a1r4", "a1r1", "a1r2");
    }

    @Test
    void updateUserRoles_shouldHandleMultipleAppsNavigation() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440000"; // Valid UUID
        RolesForm rolesForm = new RolesForm();
        rolesForm.setRoles(List.of("role1", "role2"));

        Model sessionModel = new ExtendedModelMap();
        AppRoleViewModel role = new AppRoleViewModel();
        role.setId("role1");
        sessionModel.addAttribute("roles", List.of(role));

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("selectedApps", List.of("app1", "app2"));
        testSession.setAttribute("editProfileUserRolesModel", sessionModel);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);

        // When - updating roles for first app (index 0)
        String view = userController.updateUserRoles(userId, rolesForm, bindingResult,
                0, testSession, model, authentication);

        // Then - should redirect to next app (index 1)
        assertThat(view).isEqualTo("redirect:/admin/users/edit/" + userId + "/roles?selectedAppIndex=1");

        @SuppressWarnings("unchecked")
        Map<Integer, List<String>> allRoles = (Map<Integer, List<String>>) testSession
                .getAttribute("editUserAllSelectedRoles");
        assertThat(allRoles).isNotNull();
        assertThat(allRoles.get(0)).containsExactlyInAnyOrder("role1", "role2");
    }

    @Test
    void updateUserRoles_shouldCompleteEditingOnLastApp() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440000"; // Valid UUID
        RolesForm rolesForm = new RolesForm();
        rolesForm.setRoles(List.of("role3"));

        Model sessionModel = new ExtendedModelMap();
        AppRoleViewModel role = new AppRoleViewModel();
        role.setId("role3");
        sessionModel.addAttribute("roles", List.of(role));

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("selectedApps", List.of("app1", "app2"));
        testSession.setAttribute("editProfileUserRolesModel", sessionModel);

        // Simulate roles for previous apps already selected
        Map<Integer, List<String>> existingRoles = new HashMap<>();
        existingRoles.put(0, List.of("role1", "role2"));
        existingRoles.put(1, null);
        testSession.setAttribute("editUserAllSelectedRoles", existingRoles);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        // When - updating roles for last app (index 1)
        String view = userController.updateUserRoles(userId, rolesForm, bindingResult,
                1, testSession, model, authentication);

        // Then - should complete editing and redirect to manage user
        assertThat(view).isEqualTo("redirect:/admin/users/edit/" + userId + "/roles-check-answer");

        Map<Integer, List<String>> allSelectedRolesByPage = (Map<Integer, List<String>>) testSession
                .getAttribute("editUserAllSelectedRoles");
        assertThat(allSelectedRolesByPage).hasSize(2);
        assertThat(allSelectedRolesByPage.get(1).getFirst()).isEqualTo("role3");
    }

    @Test
    void updateUserRoles_whenNoRolesAvailableAndValidationErrors_shouldProceedToNextApp() {
        // Given - no roles available for this app (empty list in session)
        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);

        Model modelFromSession = new ExtendedModelMap();
        modelFromSession.addAttribute("roles", Collections.emptyList());
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("editProfileUserRolesModel", modelFromSession);
        testSession.setAttribute("selectedApps", List.of("app1", "app2"));

        String userId = "550e8400-e29b-41d4-a716-446655440000";
        RolesForm rolesForm = new RolesForm();

        // When
        String view = userController.updateUserRoles(userId, rolesForm, bindingResult, 0, testSession, model,
                authentication);

        // Then - should skip validation and proceed to next app rather than
        // re-rendering the empty form
        assertThat(view).isEqualTo("redirect:/admin/users/edit/" + userId + "/roles?selectedAppIndex=1");
    }

    @Test
    void updateUserRoles_whenNoRolesAvailableOnLastApp_shouldRedirectToCheckAnswer() {
        // Given - no roles available for last app (empty list in session)
        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);

        Model modelFromSession = new ExtendedModelMap();
        modelFromSession.addAttribute("roles", Collections.emptyList());
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("editProfileUserRolesModel", modelFromSession);
        testSession.setAttribute("selectedApps", List.of("app1"));

        String userId = "550e8400-e29b-41d4-a716-446655440000";
        RolesForm rolesForm = new RolesForm();

        // When
        String view = userController.updateUserRoles(userId, rolesForm, bindingResult, 0, testSession, model,
                authentication);

        // Then - last app, so should redirect to check-answer
        assertThat(view).isEqualTo("redirect:/admin/users/edit/" + userId + "/roles-check-answer");
    }

    @Test
    void updateUserRoles_whenSessionModelMissingAndValidationErrors_shouldProceedRatherThanThrow() {
        // Given - session model is absent entirely (e.g. session expired or user posted
        // directly)
        String userId = "550e8400-e29b-41d4-a716-446655440000";
        RolesForm rolesForm = new RolesForm();

        BindingResult bindingResult = Mockito.mock(BindingResult.class);

        MockHttpSession testSession = new MockHttpSession(); // no editProfileUserRolesModel in session
        testSession.setAttribute("selectedApps", List.of("app1", "app2"));

        // When
        String view = userController.updateUserRoles(userId, rolesForm, bindingResult, 0, testSession, model,
                authentication);

        // Then - redirects back to GET to rebuild the session model safely
        assertThat(view).isEqualTo("redirect:/admin/users/edit/" + userId + "/roles?selectedAppIndex=0");
    }

    @Test
    void updateUserRoles_whenValidationErrors_shouldReturnEditUserRolesView() {
        // Arrange
        RolesForm rolesForm = new RolesForm();
        rolesForm.setRoles(Arrays.asList("role1", "role2"));

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);
        when(bindingResult.getAllErrors()).thenReturn(Collections.emptyList());

        AppRoleViewModel role1 = AppRoleViewModel.builder().name("role1").selected(true).build();
        AppRoleViewModel role2 = AppRoleViewModel.builder().name("role2").selected(true).build();
        List<AppRoleViewModel> roles = List.of(role1, role2);

        Model modelFromSession = new ExtendedModelMap();
        modelFromSession.addAttribute("roles", roles);
        modelFromSession.addAttribute("entraUser", "entraUserMock");
        modelFromSession.addAttribute("editUserRolesCurrentApp", "currentAppMock");
        HttpSession mockHttpSession = new MockHttpSession();
        mockHttpSession.setAttribute("editProfileUserRolesModel", modelFromSession);
        mockHttpSession.setAttribute("roleSelectableAppIndexes", Set.of(0, 1));

        int selectedAppIndex = 1;
        String userId = "123e4567-e89b-12d3-a456-426614174000";
        UserProfileDto userProfileDto = new UserProfileDto(); // populate as needed
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfileDto));

        // Act
        String viewName = userController.updateUserRoles(userId, rolesForm, bindingResult,
                selectedAppIndex, mockHttpSession, model, authentication);

        // Assert
        assertThat(viewName).isEqualTo("edit-user-roles");
        assertThat(model.getAttribute("user")).isEqualTo(userProfileDto);
        assertThat(model.getAttribute("roles")).isEqualTo(roles);
        assertThat(model.getAttribute("entraUser")).isEqualTo("entraUserMock");
        assertThat(model.getAttribute("editUserRolesSelectedAppIndex")).isEqualTo(selectedAppIndex);
        assertThat(model.getAttribute("editUserRolesCurrentApp")).isEqualTo("currentAppMock");
        assertThat(model.getAttribute("backUrl"))
                .isEqualTo("/admin/users/edit/123e4567-e89b-12d3-a456-426614174000/roles?selectedAppIndex=0");
    }

    @Test
    void updateUserRoles_whenRetainedHiddenRoleExists_shouldProceedToCheckAnswer() {

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);

        AppDto app = AppDto.builder().id("app-1").name("Manage Your Users").enabled(true).build();
        AppRoleDto externalUserAdminRole = AppRoleDto.builder().id(UUID.randomUUID().toString())
                .name("External User Admin").app(app).build();
        AppRoleViewModel visibleRole = AppRoleViewModel.builder().id(externalUserAdminRole.getId())
                .name("External User Admin").selected(true).build();

        Model modelFromSession = new ExtendedModelMap();
        modelFromSession.addAttribute("roles", List.of(visibleRole));

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("editProfileUserRolesModel", modelFromSession);
        testSession.setAttribute("selectedApps", List.of("app-1"));

        UserProfile editorProfile = UserProfile.builder().appRoles(new HashSet<>()).build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(editorProfile);
        String userId = "123e4567-e89b-12d3-a456-426614174000";
        AppRoleDto securityResponseRole = AppRoleDto.builder().id(UUID.randomUUID().toString()).name("Security Response").app(app).build();
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of(externalUserAdminRole, securityResponseRole));
        when(roleAssignmentService.canAssignRole(eq(editorProfile.getAppRoles()), anyList()))
                .thenAnswer(inv -> !((List<String>) inv.getArgument(1)).contains(securityResponseRole.getId()));

        // When
        RolesForm rolesForm = new RolesForm();
        String view = userController.updateUserRoles(userId, rolesForm, bindingResult, 0, testSession, model,
                authentication);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/users/edit/" + userId + "/roles-check-answer");
        @SuppressWarnings("unchecked")
        Map<Integer, List<String>> allSelectedRolesByPage = (Map<Integer, List<String>>) testSession
                .getAttribute("editUserAllSelectedRoles");
        assertThat(allSelectedRolesByPage).containsKey(0);
        assertThat(allSelectedRolesByPage.get(0)).isEmpty();
    }

    @Test
    void updateUserRoles_whenHiddenRoleIsNotRetained_shouldReturnEditUserRolesView() {
        // Given
        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);
        when(bindingResult.getAllErrors()).thenReturn(Collections.emptyList());

        AppDto app = AppDto.builder().id("app-1").name("Manage Your Users").enabled(true).build();
        AppRoleDto externalUserAdminRole = AppRoleDto.builder().id(UUID.randomUUID().toString())
                .name("External User Admin").app(app).build();
        AppRoleViewModel visibleRole = AppRoleViewModel.builder().id(externalUserAdminRole.getId())
                .name("External User Admin").selected(true).build();

        Model modelFromSession = new ExtendedModelMap();
        modelFromSession.addAttribute("roles", List.of(visibleRole));
        modelFromSession.addAttribute("entraUser", "entraUserMock");
        modelFromSession.addAttribute("editUserRolesCurrentApp", app);

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("editProfileUserRolesModel", modelFromSession);
        testSession.setAttribute("selectedApps", List.of("app-1"));
        testSession.setAttribute("roleSelectableAppIndexes", Set.of(0));

        UserProfile editorProfile = UserProfile.builder().appRoles(new HashSet<>()).build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(editorProfile);
        String userId = "123e4567-e89b-12d3-a456-426614174000";
        AppRoleDto securityResponseRole = AppRoleDto.builder().id(UUID.randomUUID().toString()).name("Security Response").app(app).build();
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of(externalUserAdminRole, securityResponseRole));
        when(roleAssignmentService.canAssignRole(eq(editorProfile.getAppRoles()), anyList())).thenReturn(true);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(new UserProfileDto()));

        // When
        RolesForm rolesForm = new RolesForm();
        String view = userController.updateUserRoles(userId, rolesForm, bindingResult, 0, testSession, model,
                authentication);

        // Then
        assertThat(view).isEqualTo("edit-user-roles");
    }

    @Test
    void editUserConfirmation() {
        // Given
        String userId = "550e8400-e29b-41d4-a716-446655440000"; // Valid UUID
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);
        entraUser.setFullName("testUserName");
        final UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .build();
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));
        // When
        String view = userController.editUserConfirmation(userId, model);
        // Then
        assertThat(view).isEqualTo("edit-user-confirmation");
        assertThat(model.getAttribute("user")).isEqualTo(userProfile);
        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("User updated - testUserName");
    }

    @Test
    void confirmCancelEditUserApps() {
        // Given
        String userId = "550e8400-e29b-41d4-a716-446655440000";
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);
        entraUser.setFullName("testUserName");
        final UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .build();
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));
        // When
        String view = userController.confirmCancelEditUserApps(userId, model);
        // Then
        assertThat(view).isEqualTo("cancel-edit-user-confirmation");
        assertThat(model.getAttribute("user")).isEqualTo(userProfile);
    }

    @Test
    void confirmCancelEditUserOffices() {
        // Given
        String userId = "550e8400-e29b-41d4-a716-446655440000";
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);
        entraUser.setFullName("testUserName");
        final UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .build();
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));
        // When
        String view = userController.confirmCancelEditUserOffices(userId, model);
        // Then
        assertThat(view).isEqualTo("cancel-edit-user-firm-confirmation");
        assertThat(model.getAttribute("user")).isEqualTo(userProfile);
    }

    @Test
    void displayAllUsers_shouldHandleInternalUserWithUserType() {
        // Given
        PaginatedUsers paginatedUsers = new PaginatedUsers();
        paginatedUsers.setUsers(new ArrayList<>());
        FirmSearchForm firmSearchForm = FirmSearchForm.builder().firmSearch("admin").build();
        EntraUser internalUser = EntraUser.builder()
                .id(UUID.randomUUID())
                .build();

        when(loginService.getCurrentEntraUser(authentication)).thenReturn(internalUser);
        when(userService.isInternal(any(UUID.class))).thenReturn(true);
        when(userService.getPageOfUsersBySearch(any(UserSearchCriteria.class), eq(1), eq(10), anyString(), anyString()))
                .thenReturn(paginatedUsers);
        when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_INTERNAL_USER)).thenReturn(true);
        when(accessControlService.authenticatedUserHasPermission(Permission.CREATE_EXTERNAL_USER)).thenReturn(true);
        when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_EXTERNAL_USER)).thenReturn(false);

        // When
        String view = userController.displayAllUsers(10, 1, null, null, "internal", "",
                false, false, false, firmSearchForm, model, session, authentication);

        // Then
        assertThat(view).isEqualTo("users");
        assertThat(model.getAttribute("usertype")).isEqualTo("internal");
        assertThat(model.getAttribute("internal")).isEqualTo(true);
        assertThat(model.getAttribute("allowCreateUser")).isEqualTo(true);
    }

    @Test
    void displayAllUsers_shouldHandleNullSuccessMessage() {
        // Given
        PaginatedUsers paginatedUsers = new PaginatedUsers();
        paginatedUsers.setUsers(new ArrayList<>());
        EntraUser entraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        when(loginService.getCurrentEntraUser(authentication)).thenReturn(entraUser);
        when(userService.isInternal(any(UUID.class))).thenReturn(false);
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(false);
        FirmDto firmDto = new FirmDto();
        firmDto.setId(UUID.randomUUID());
        when(firmService.getUserFirm(any())).thenReturn(Optional.of(firmDto));
        when(userService.getPageOfUsersBySearch(any(), anyInt(), anyInt(), any(), any()))
                .thenReturn(paginatedUsers);
        when(session.getAttribute("successMessage")).thenReturn(null);
        when(session.getAttribute("firmSearchForm")).thenReturn(null);
        // When
        String view = userController.displayAllUsers(10, 1, null, null, null, "",
                false, false, false, firmSearchForm, model, session, authentication);

        // Then
        assertThat(view).isEqualTo("users");
        assertThat(model.getAttribute("successMessage")).isNull();
        verify(session, Mockito.never()).removeAttribute("successMessage");
    }

    @Test
    void getUserCheckAnswers_shouldHandleEmptySelectedApps() {
        // Given
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("apps", new ArrayList<String>()); // Empty apps list
        testSession.setAttribute("user", new EntraUserDto());
        testSession.setAttribute("officeData", new OfficeData());
        testSession.setAttribute("isUserManager", false);

        // When
        String view = userController.getUserCheckAnswers(model, testSession);

        // Then
        assertThat(view).isEqualTo("add-user-check-answers");
        assertThat(model.getAttribute("roles")).isNull();
    }

    @Test
    void manageUser_shouldAddUserAppRolesAndOfficesToModel() {
        // Given - Editor is an Internal user
        EntraUser editorEntraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        UserProfile editorUserProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .entraUser(editorEntraUser)
                .appRoles(Set.of())
                .offices(Set.of())
                .userType(UserType.INTERNAL)
                .build();

        String userId = UUID.randomUUID().toString();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);
        AppRoleDto appRoleDto = AppRoleDto.builder().app(AppDto.builder().enabled(true).build()).build();
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .appRoles(List.of(appRoleDto))
                .offices(List.of(OfficeDto.builder()
                        .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440001"))
                        .code("Test Office")
                        .address(OfficeDto.AddressDto.builder().addressLine1("Test Address").build())
                        .build()))
                .userType(UserType.EXTERNAL)
                .silasStatus(UserProfileSilasStatus.COMPLETE)
                .build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));
        when(userService.calculateSilasStatusForUserProfile(any(UserProfileDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);

        String view = userController.manageUser(userId, model, session, authentication);

        assertThat(view).isEqualTo("manage-user");
        assertThat(model.getAttribute("user")).isEqualTo(userProfile);
    }

    @Test
    void manageUser_shouldHandleUserNotPresent() {
        when(userService.getUserProfileById("id2")).thenReturn(Optional.empty());

        // Expect exception since controller calls .get() on empty Optional
        Assertions.assertThrows(NoSuchElementException.class,
                () -> userController.manageUser("id2", model, session, authentication));
    }

    @Test
    void manageUser_shouldHideOfficesTabForInternalUser() {
        // Given - Editor is an Internal user
        EntraUser editorEntraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        UserProfile editorUserProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .entraUser(editorEntraUser)
                .appRoles(Set.of())
                .offices(Set.of())
                .userType(UserType.INTERNAL)
                .build();
        // Given - Internal user
        String userId = UUID.randomUUID().toString();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .appRoles(List.of())
                .offices(List.of())
                .userType(UserType.INTERNAL)
                .build();

        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));
        when(userService.isAccessGranted("550e8400-e29b-41d4-a716-446655440000")).thenReturn(true);
        when(userService.calculateSilasStatusForUserProfile(any(UserProfileDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);

        // When
        String view = userController.manageUser(userId, model, session, authentication);

        // Then
        assertThat(view).isEqualTo("manage-user");
        assertThat(model.getAttribute("showOfficesTab")).isEqualTo(false);
    }

    @Test
    void manageUser_shouldHideOfficesTabForExternalUserWithoutPermissions() {
        // Given - Editor is an Internal user
        EntraUser editorEntraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        UserProfile editorUserProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .entraUser(editorEntraUser)
                .appRoles(Set.of())
                .offices(Set.of())
                .userType(UserType.INTERNAL)
                .build();
        // Given - External user without required permissions
        String userId = UUID.randomUUID().toString();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .appRoles(List.of())
                .offices(List.of())
                .userType(UserType.EXTERNAL)
                .build();

        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));
        when(userService.isAccessGranted("550e8400-e29b-41d4-a716-446655440000")).thenReturn(true);
        // No edit permission
        when(accessControlService.canEditUser("550e8400-e29b-41d4-a716-446655440000")).thenReturn(false);
        // No office permission
        when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_EXTERNAL_USER)).thenReturn(false);
        when(accessControlService.authenticatedUserHasPermission(Permission.EDIT_USER_OFFICE)).thenReturn(false);
        when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_USER_OFFICE)).thenReturn(false);
        when(userService.calculateSilasStatusForUserProfile(any(UserProfileDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);

        // When
        String view = userController.manageUser(userId, model, session, authentication);

        // Then
        assertThat(view).isEqualTo("manage-user");
        assertThat(model.getAttribute("canViewAllProfiles")).isEqualTo(false);
        assertThat(model.getAttribute("showOfficesTab")).isEqualTo(false);
        assertThat(model.getAttribute("canManageOffices")).isEqualTo(false);
    }

    @Test
    void manageUser_shouldShowOfficesTabForExternalUser() {
        // Given - Editor is an Internal user
        EntraUser editorEntraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        UserProfile editorUserProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .entraUser(editorEntraUser)
                .appRoles(Set.of())
                .offices(Set.of())
                .userType(UserType.INTERNAL)
                .build();

        // Given - External user
        String userId = UUID.randomUUID().toString();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .appRoles(List.of())
                .offices(List.of(OfficeDto.builder()
                        .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440001"))
                        .code("Test Office")
                        .address(OfficeDto.AddressDto.builder().addressLine1("Test Address").build())
                        .build()))
                .silasStatus(UserProfileSilasStatus.COMPLETE)
                .userType(UserType.EXTERNAL)
                .build();

        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));
        when(userService.isAccessGranted("550e8400-e29b-41d4-a716-446655440000")).thenReturn(true);
        when(accessControlService.canEditUser("550e8400-e29b-41d4-a716-446655440000")).thenReturn(true);
        when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_EXTERNAL_USER)).thenReturn(true);
        when(accessControlService.authenticatedUserHasPermission(Permission.EDIT_USER_OFFICE)).thenReturn(true);
        when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_USER_OFFICE)).thenReturn(true);
        when(userService.calculateSilasStatusForUserProfile(any(UserProfileDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);

        // When
        String view = userController.manageUser(userId, model, session, authentication);

        // Then
        assertThat(view).isEqualTo("manage-user");
        assertThat(model.getAttribute("showOfficesTab")).isEqualTo(true);
        assertThat(model.getAttribute("canManageOffices")).isEqualTo(true);
        assertThat(model.getAttribute("canViewAllProfiles")).isEqualTo(true);

    }

    @Test
    void manageUser_shouldAddEnableMultiFirmUserFlagToModel_whenFeatureEnabled() {
        // Given
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId("external-user-id");
        entraUser.setMultiFirmUser(false);

        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .appRoles(List.of())
                .userType(UserType.EXTERNAL)
                .build();
        // Given - Editor is an Internal user
        EntraUser editorEntraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        UserProfile editorUserProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .entraUser(editorEntraUser)
                .appRoles(Set.of())
                .offices(Set.of())
                .silasStatus(UserProfileSilasStatus.COMPLETE)
                .userType(UserType.INTERNAL)
                .build();

        String userId = UUID.randomUUID().toString();
        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));
        when(userService.isAccessGranted("550e8400-e29b-41d4-a716-446655440000")).thenReturn(true);
        when(accessControlService.canEditUser("550e8400-e29b-41d4-a716-446655440000")).thenReturn(true);
        when(userService.calculateSilasStatusForUserProfile(any(UserProfileDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);

        // When
        String view = userController.manageUser(userId, model, session, authentication);

        // Then
        assertThat(view).isEqualTo("manage-user");
        assertThat(model.getAttribute("externalUser")).isEqualTo(true);
    }

    @Test
    void manageUser_shouldSetCanViewAllFirmsOfMultiFirmUser_whenUserHasPermission() {
        // Given
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId("external-user-id");
        entraUser.setFullName("Managed User");
        entraUser.setMultiFirmUser(true);

        AppRoleDto appRoleDto = AppRoleDto.builder().app(AppDto.builder().enabled(true).build()).build();
        UserProfileDto mockUser = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .appRoles(List.of(appRoleDto))
                .offices(List.of())
                .userType(UserType.EXTERNAL)
                .build();

        // Given - User has permission
        EntraUser editorEntraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        UserProfile editorUserProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .entraUser(editorEntraUser)
                .appRoles(Set.of())
                .offices(Set.of())
                .userType(UserType.INTERNAL)
                .build();

        UUID entraUserId = UUID.fromString("550e8400-e29b-41d4-a716-446655440001");
        entraUser.setId(entraUserId.toString());

        String userId = UUID.randomUUID().toString();
        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(mockUser));
        when(userService.isInternal(entraUserId.toString())).thenReturn(false);
        when(userService.isAccessGranted("550e8400-e29b-41d4-a716-446655440000")).thenReturn(true);
        when(userService.getProfileCountByEntraUserId(entraUserId)).thenReturn(2L);
        when(accessControlService.canEditUser("550e8400-e29b-41d4-a716-446655440000")).thenReturn(true);
        when(accessControlService.canDeleteFirmProfile("550e8400-e29b-41d4-a716-446655440000")).thenReturn(true);
        when(accessControlService.canViewAllFirmsOfMultiFirmUser()).thenReturn(true);
        when(userService.calculateSilasStatusForUserProfile(any(UserProfileDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);

        // When
        String view = userController.manageUser(userId, model, session, authentication);

        // Then
        assertThat(view).isEqualTo("manage-user");
        assertThat(model.getAttribute("canViewAllFirmsOfMultiFirmUser")).isEqualTo(true);
        verify(accessControlService).canViewAllFirmsOfMultiFirmUser();
    }

    @Test
    void manageUser_shouldSetCanViewAllFirmsOfMultiFirmUserToFalse_whenUserLacksPermission() {
        // Given
        String userId = UUID.randomUUID().toString();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);
        entraUser.setFullName("Managed User");
        entraUser.setMultiFirmUser(true);

        AppRoleDto appRoleDto = AppRoleDto.builder().app(AppDto.builder().enabled(true).build()).build();
        UserProfileDto mockUser = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .appRoles(List.of(appRoleDto))
                .offices(List.of())
                .userType(UserType.EXTERNAL)
                .build();

        // Given - User has permission
        EntraUser editorEntraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        UserProfile editorUserProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .entraUser(editorEntraUser)
                .appRoles(Set.of())
                .offices(Set.of())
                .userType(UserType.INTERNAL)
                .silasStatus(UserProfileSilasStatus.COMPLETE)
                .build();

        UUID entraUserId = UUID.fromString("550e8400-e29b-41d4-a716-446655440002");
        entraUser.setId(entraUserId.toString());

        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(mockUser));
        when(userService.isInternal(entraUserId.toString())).thenReturn(false);
        when(userService.isAccessGranted("550e8400-e29b-41d4-a716-446655440000")).thenReturn(true);
        when(userService.getProfileCountByEntraUserId(entraUserId)).thenReturn(2L);
        when(accessControlService.canEditUser("550e8400-e29b-41d4-a716-446655440000")).thenReturn(true);
        when(accessControlService.canDeleteFirmProfile("550e8400-e29b-41d4-a716-446655440000")).thenReturn(true);
        when(accessControlService.canViewAllFirmsOfMultiFirmUser()).thenReturn(false);
        when(userService.calculateSilasStatusForUserProfile(any(UserProfileDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);

        // When
        String view = userController.manageUser(userId, model, session, authentication);

        // Then
        assertThat(view).isEqualTo("manage-user");
        assertThat(model.getAttribute("canViewAllFirmsOfMultiFirmUser")).isEqualTo(false);
        verify(accessControlService).canViewAllFirmsOfMultiFirmUser();
    }

    @Test
    void manageUser_shouldHideRevokeLink_whenViewingOwnProfile() {
        // Given - Logged-in user viewing their own profile
        UUID profileId = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
        UUID entraUserId = UUID.fromString("550e8400-e29b-41d4-a716-446655440001");

        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(entraUserId.toString());
        entraUser.setFullName("Current User");
        entraUser.setMultiFirmUser(true);

        AppRoleDto appRoleDto = AppRoleDto.builder().app(AppDto.builder().enabled(true).build()).build();
        UserProfileDto mockUser = UserProfileDto.builder()
                .id(profileId)
                .entraUser(entraUser)
                .appRoles(List.of(appRoleDto))
                .offices(List.of())
                .userType(UserType.EXTERNAL)
                .build();

        EntraUser editorEntraUser = EntraUser.builder().id(entraUserId).build();
        UserProfile editorUserProfile = UserProfile.builder()
                .id(profileId) // Same profile ID as the user being viewed
                .entraUser(editorEntraUser)
                .appRoles(Set.of())
                .offices(Set.of())
                .silasStatus(UserProfileSilasStatus.COMPLETE)
                .userType(UserType.EXTERNAL)
                .build();

        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(userService.getUserProfileById(profileId.toString())).thenReturn(Optional.of(mockUser));
        when(userService.isInternal(entraUserId.toString())).thenReturn(false);
        when(userService.isAccessGranted(profileId.toString())).thenReturn(true);
        when(userService.getProfileCountByEntraUserId(entraUserId)).thenReturn(2L);
        when(accessControlService.canEditUser(profileId.toString())).thenReturn(true);
        when(userService.calculateSilasStatusForUserProfile(any(UserProfileDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);
        // Use lenient() since this won't be called when viewing own profile
        lenient().when(accessControlService.canDeleteFirmProfile(profileId.toString())).thenReturn(true);
        when(accessControlService.canViewAllFirmsOfMultiFirmUser()).thenReturn(true);

        // When
        String view = userController.manageUser(profileId.toString(), model, session, authentication);

        // Then
        assertThat(view).isEqualTo("manage-user");
        // canDeleteFirmProfile should be false because it's the user's own profile
        assertThat(model.getAttribute("canDeleteFirmProfile")).isEqualTo(false);
        // Verify the access control service was NOT called because we short-circuit for
        // own profile
        verify(accessControlService, never()).canDeleteFirmProfile(profileId.toString());
    }

    @Test
    void manageUser_shouldShowRevokeLink_whenViewingDifferentUserProfile() {
        // Given - Logged-in user viewing another user's profile
        UUID viewedProfileId = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
        UUID editorProfileId = UUID.fromString("550e8400-e29b-41d4-a716-446655440099");
        UUID entraUserId = UUID.fromString("550e8400-e29b-41d4-a716-446655440001");

        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(entraUserId.toString());
        entraUser.setFullName("Other User");
        entraUser.setMultiFirmUser(true);

        AppRoleDto appRoleDto = AppRoleDto.builder().app(AppDto.builder().enabled(true).build()).build();
        UserProfileDto mockUser = UserProfileDto.builder()
                .id(viewedProfileId)
                .entraUser(entraUser)
                .appRoles(List.of(appRoleDto))
                .offices(List.of())
                .userType(UserType.EXTERNAL)
                .build();

        // Editor is an external user (provider admin) viewing another user's profile
        EntraUser editorEntraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        UserProfile editorUserProfile = UserProfile.builder()
                .id(editorProfileId) // Different profile ID from the user being viewed
                .entraUser(editorEntraUser)
                .appRoles(Set.of())
                .offices(Set.of())
                .userType(UserType.EXTERNAL) // Changed to EXTERNAL (provider admin)
                .build();

        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(userService.getUserProfileById(viewedProfileId.toString())).thenReturn(Optional.of(mockUser));
        when(userService.isInternal(entraUserId.toString())).thenReturn(false);
        when(userService.isAccessGranted(viewedProfileId.toString())).thenReturn(true);
        when(userService.getProfileCountByEntraUserId(entraUserId)).thenReturn(2L);
        when(accessControlService.canEditUser(viewedProfileId.toString())).thenReturn(true);
        when(accessControlService.canDeleteFirmProfile(viewedProfileId.toString())).thenReturn(true);
        when(accessControlService.canViewAllFirmsOfMultiFirmUser()).thenReturn(true);
        when(accessControlService.canConvertUserToMultiFirm(entraUserId.toString())).thenReturn(false);
        when(userService.calculateSilasStatusForUserProfile(any(UserProfileDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);

        // When
        String view = userController.manageUser(viewedProfileId.toString(), model, session, authentication);

        // Then
        assertThat(view).isEqualTo("manage-user");
        // canDeleteFirmProfile should be true because it's a different user's profile
        // and the editor is an external user (provider admin)
        assertThat(model.getAttribute("canDeleteFirmProfile")).isEqualTo(true);
        verify(accessControlService).canDeleteFirmProfile(viewedProfileId.toString());
    }

    @Test
    void createUser_shouldPopulateModelWithFirmsAndSelectedFirm() {
        when(session.getAttribute("user")).thenReturn(null);
        when(session.getAttribute("selectedUserType")).thenReturn(null);

        UserDetailsForm form = new UserDetailsForm();
        String view = userController.createUser(form, session, model);

        assertThat(view).isEqualTo("add-user-details");
        assertThat(model.getAttribute("user")).isNotNull();
        assertThat(model.getAttribute("userTypes")).isNull();
        assertThat(model.getAttribute("selectedUserType")).isNull();
    }

    @Test
    void postUser_shouldHandleValidationErrors() {
        BindingResult result = Mockito.mock(BindingResult.class);
        when(result.hasErrors()).thenReturn(true);
        Model sessionModel = new ExtendedModelMap();
        sessionModel.addAttribute("userTypes", List.of());
        sessionModel.addAttribute("selectedUserType", null);
        sessionModel.addAttribute("user", new EntraUserDto());
        Mockito.lenient().when(session.getAttribute("createUserDetailsModel")).thenReturn(sessionModel);

        final Model model = new ExtendedModelMap();
        UserDetailsForm form = new UserDetailsForm();
        form.setUserManager(false);
        String view = userController.postUser(form, result, session, model);

        assertThat(view).isEqualTo("add-user-details");
        assertThat(model.getAttribute("userTypes")).isNotNull();
        assertThat(model.getAttribute("user")).isNotNull();
    }

    @Test
    void postUser_shouldRedirectOnNoValidationErrors() {
        BindingResult result = Mockito.mock(BindingResult.class);
        when(result.hasErrors()).thenReturn(false);
        UserDetailsForm form = new UserDetailsForm();
        form.setFirstName("A");
        form.setLastName("B");
        form.setEmail("a@b.com");
        form.setUserManager(false);

        final Model model = new ExtendedModelMap();
        HttpSession session = new MockHttpSession();

        String view = userController.postUser(form, result, session, model);

        assertThat(view).isEqualTo("redirect:/admin/user/create/multi-firm");
        assertThat(session.getAttribute("isUserManager")).isEqualTo(false);
        assertThat(session.getAttribute("user")).isNotNull();
    }

    @Test
    void getUserCheckAnswers_shouldAddAttributesToModel() {
        HttpSession session = new MockHttpSession();
        session.setAttribute("user", new EntraUserDto());
        session.setAttribute("firm", FirmDto.builder().build());
        session.setAttribute("isUserManager", false);

        String view = userController.getUserCheckAnswers(model, session);

        assertThat(view).isEqualTo("add-user-check-answers");
        assertThat(model.getAttribute("user")).isNotNull();
        assertThat(model.getAttribute("firm")).isNotNull();
        assertThat(model.getAttribute("isUserManager")).isEqualTo(false);
    }

    @Test
    void addUserCheckAnswers_shouldCallCreateUserAndRedirect() {
        MockHttpSession mockSession = new MockHttpSession();
        FirmDto firmDto = FirmDto.builder().id(UUID.randomUUID()).build();
        EntraUserDto user = new EntraUserDto();
        mockSession.setAttribute("user", user);
        mockSession.setAttribute("isUserManager", true);
        mockSession.setAttribute("firm", firmDto);
        // No other session attributes set

        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setName("tester");
        when(loginService.getCurrentUser(authentication)).thenReturn(currentUserDto);

        EntraUser entraUser = EntraUser.builder().userProfiles(Set.of(UserProfile.builder().build())).build();
        when(userService.createUser(eq(user), any(FirmDto.class), anyBoolean(), eq("tester"), anyBoolean()))
                .thenReturn(entraUser);

        // When
        String view = userController.addUserCheckAnswers(mockSession, authentication, model);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/user/create/confirmation");
        verify(userService).createUser(eq(user), any(FirmDto.class), anyBoolean(), eq("tester"), anyBoolean());
    }

    @Test
    void addUserCheckAnswers_duplicate_user_shouldCallCreateUserButShowErrorOnCurrentPage() {
        MockHttpSession mockSession = new MockHttpSession();
        FirmDto firmDto = new FirmDto();
        EntraUserDto user = new EntraUserDto();
        mockSession.setAttribute("user", user);
        mockSession.setAttribute("isUserManager", true);
        mockSession.setAttribute("firm", firmDto);
        // No other session attributes set

        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setName("tester");
        when(loginService.getCurrentUser(authentication)).thenReturn(currentUserDto);

        EntraUser entraUser = EntraUser.builder().userProfiles(Set.of(UserProfile.builder().build())).build();
        when(userService.createUser(eq(user), any(FirmDto.class), anyBoolean(), eq("tester"), anyBoolean()))
                .thenThrow(new TechServicesClientException("Duplicate User"));

        // When
        String view = userController.addUserCheckAnswers(mockSession, authentication, model);

        // Then
        assertThat(view).isEqualTo("add-user-check-answers");
        assertThat(model.getAttribute("errorMessage")).isEqualTo("Duplicate User");
        // The template reads this on every render, so the legacy error path must populate it
        assertThat(model.getAttribute("isMultiFirmUser")).isEqualTo(false);
        verify(userService).createUser(eq(user), any(FirmDto.class), anyBoolean(), eq("tester"), anyBoolean());
    }

    @Test
    void addUserCheckAnswers_on_ts_error_shouldCallCreateUserAndShowErrorPage() {
        MockHttpSession mockSession = new MockHttpSession();
        FirmDto firmDto = new FirmDto();
        EntraUserDto user = new EntraUserDto();
        mockSession.setAttribute("user", user);
        mockSession.setAttribute("isUserManager", true);
        mockSession.setAttribute("firm", firmDto);
        // No other session attributes set

        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setName("tester");
        when(loginService.getCurrentUser(authentication)).thenReturn(currentUserDto);

        EntraUser entraUser = EntraUser.builder().userProfiles(Set.of(UserProfile.builder().build())).build();
        when(userService.createUser(eq(user), any(FirmDto.class), anyBoolean(), eq("tester"), anyBoolean()))
                .thenThrow(new RuntimeException("Bad Request!!"));

        // When
        RuntimeException runtimeException = assertThrows(RuntimeException.class,
                () -> userController.addUserCheckAnswers(mockSession, authentication, model),
                "Expected Runtime Exception");

        // Then
        assertThat(runtimeException.getMessage()).isEqualTo("Bad Request!!");
        verify(userService).createUser(eq(user), any(FirmDto.class), anyBoolean(), eq("tester"), anyBoolean());
    }

    @Test
    void cancelUserCreation_shouldClearAllSessionAttributes() {
        // Given
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("user", new EntraUserDto());
        testSession.setAttribute("userProfile", new UserProfileDto());
        testSession.setAttribute("firm", new FirmDto());
        testSession.setAttribute("firmSearchForm", new FirmSearchForm());
        testSession.setAttribute("createUserDetailsModel", model);
        testSession.setAttribute("isFirmAdmin", true);
        testSession.setAttribute("isUserManager", true);
        testSession.setAttribute("apps", List.of("app1"));
        testSession.setAttribute("roles", List.of("role1"));
        testSession.setAttribute("officeData", new OfficeData());

        // When
        String view = userController.cancelUserCreation(testSession);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/users");
        assertThat(testSession.getAttribute("user")).isNull();
        assertThat(testSession.getAttribute("userProfile")).isNull();
        assertThat(testSession.getAttribute("firm")).isNull();
        assertThat(testSession.getAttribute("firmSearchForm")).isNull();
        assertThat(testSession.getAttribute("createUserDetailsModel")).isNull();
        assertThat(testSession.getAttribute("isFirmAdmin")).isNull();
        assertThat(testSession.getAttribute("isUserManager")).isNull();
        assertThat(testSession.getAttribute("apps")).isNull();
        assertThat(testSession.getAttribute("roles")).isNull();
        assertThat(testSession.getAttribute("officeData")).isNull();
    }

    @Test
    void editUserRoles_shouldRedirectWhenNoAppsAssigned() {
        // Given
        String userId = "550e8400-e29b-41d4-a716-446655440000";
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setId(userId);
        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .entraUser(entraUser)
                .build();

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));
        when(userService.getUserAppsByUserId(userId)).thenReturn(Set.of()); // No apps

        MockHttpSession testSession = new MockHttpSession();

        // When
        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String view = userController.editUserRoles(userId, 0, new RolesForm(), null, authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/users/manage/" + userId);
    }

    @Test
    void editUserRoles_shouldHandleSelectedAppIndexOutOfBounds() {
        // Given
        String userId = "user123";
        EntraUserDto user = new EntraUserDto();
        user.setId(userId);

        UserProfileDto userProfile = UserProfileDto.builder()
                .entraUser(user)
                .userType(UserType.EXTERNAL)
                .build();
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("selectedApps", List.of("app1"));

        // Mock for the logic when selectedAppIndex is reset to 0
        AppDto currentApp = new AppDto();
        currentApp.setId("app1");
        currentApp.setName("Test App");
        when(userService.getAppByAppId("app1")).thenReturn(Optional.of(currentApp));
        when(userService.getAppRolesByAppIdAndUserType(eq("app1"), any(), eq(null))).thenReturn(List.of());
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());

        // When - passing selectedAppIndex of 5 which is out of bounds
        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String view = userController.editUserRoles(userId, 5, new RolesForm(), null, authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("edit-user-roles");
        assertThat(model.getAttribute("editUserRolesSelectedAppIndex")).isEqualTo(0); // Should reset to 0

        // Verify that the calls were made as expected
        verify(userService).getAppByAppId("app1");
        verify(userService).getAppRolesByAppIdAndUserType(eq("app1"), any(), eq(null));
        verify(userService, atLeastOnce()).getUserAppRolesByUserId(userId);
    }

    @Test
    void editUser_shouldNotAddRolesAttributeWhenUserNotFound() {
        // Given
        String userId = "nonexistent";
        when(userService.getUserProfileById(userId)).thenReturn(Optional.empty());

        // When
        String view = userController.editUser(userId, model);

        // Then
        assertThat(view).isEqualTo("edit-user");
        assertThat(model.getAttribute("user")).isNull();
        assertThat(model.getAttribute("roles")).isNull();
        verify(userService, Mockito.never()).getUserAppRolesByUserId(anyString());
    }

    @Test
    void createUser_shouldHandleExistingUserAndFirmInSession() {
        // Given
        EntraUserDto existingUser = new EntraUserDto();
        existingUser.setFirstName("Existing");
        existingUser.setLastName("User");

        UserType existingUserType = UserType.EXTERNAL;

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("user", existingUser);
        testSession.setAttribute("selectedUserType", existingUserType);

        // When
        String view = userController.createUser(new UserDetailsForm(), testSession, model);

        // Then
        assertThat(view).isEqualTo("add-user-details");
        assertThat(model.getAttribute("selectedUserType")).isEqualTo(existingUserType);
        UserDetailsForm form = (UserDetailsForm) model.getAttribute("userDetailsForm");
        assertThat(form.getFirstName()).isEqualTo("Existing");
        assertThat(form.getLastName()).isEqualTo("User");
    }

    @Test
    void postUser_shouldHandleEmailValidationWithExistingUser() {
        // Given
        UserDetailsForm userDetailsForm = new UserDetailsForm();
        userDetailsForm.setEmail("existing@example.com");
        userDetailsForm.setFirstName("Test");
        userDetailsForm.setLastName("User");

        EntraUserDto existingUser = new EntraUserDto();
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("user", existingUser);

        when(userService.userExistsByEmail("existing@example.com")).thenReturn(true);
        when(emailValidationService.isValidEmailDomain("existing@example.com")).thenReturn(true);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);

        // When
        userController.postUser(userDetailsForm, bindingResult, testSession, model);

        // Then
        verify(bindingResult).rejectValue("email", "error.email", "Email address already exists");
        verify(emailValidationService).isValidEmailDomain("existing@example.com");
        EntraUserDto sessionUser = (EntraUserDto) testSession.getAttribute("user");
        assertThat(sessionUser.getFirstName()).isEqualTo("Test");
        assertThat(sessionUser.getLastName()).isEqualTo("User");
        assertThat(sessionUser.getFullName()).isEqualTo("Test User");
        assertThat(sessionUser.getEmail()).isEqualTo("existing@example.com");
    }

    @Test
    void postUser_shouldRejectEmailWithInvalidDomain() {
        // Given
        UserDetailsForm userDetailsForm = new UserDetailsForm();
        userDetailsForm.setEmail("test@invalid-domain.com");
        userDetailsForm.setFirstName("Test");
        userDetailsForm.setLastName("User");

        EntraUserDto user = new EntraUserDto();
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("user", user);

        when(userService.userExistsByEmail("test@invalid-domain.com")).thenReturn(false);
        when(emailValidationService.isValidEmailDomain("test@invalid-domain.com")).thenReturn(false);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);

        Model sessionModel = new ExtendedModelMap();
        sessionModel.addAttribute("userTypes", List.of());
        sessionModel.addAttribute("user", user);
        testSession.setAttribute("createUserDetailsModel", sessionModel);

        // When
        String result = userController.postUser(userDetailsForm, bindingResult, testSession, model);

        // Then
        verify(emailValidationService).isValidEmailDomain("test@invalid-domain.com");
        verify(bindingResult).rejectValue("email", "email.invalidDomain",
                "The email address domain is not valid or cannot receive emails.");
        assertThat(result).isEqualTo("add-user-details");
    }

    @Test
    void postUser_shouldAcceptEmailWithValidDomain() {
        // Given
        UserDetailsForm userDetailsForm = new UserDetailsForm();
        userDetailsForm.setEmail("test@valid-domain.com");
        userDetailsForm.setFirstName("Test");
        userDetailsForm.setLastName("User");

        EntraUserDto user = new EntraUserDto();
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("user", user);

        when(userService.userExistsByEmail("test@valid-domain.com")).thenReturn(false);
        when(emailValidationService.isValidEmailDomain("test@valid-domain.com")).thenReturn(true);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(false);

        // When
        String result = userController.postUser(userDetailsForm, bindingResult, testSession, model);

        // Then
        verify(emailValidationService).isValidEmailDomain("test@valid-domain.com");
        verify(bindingResult, never()).rejectValue(eq("email"), eq("email.invalidDomain"), anyString());
        assertThat(result).isEqualTo("redirect:/admin/user/create/multi-firm");

        // Verify user details are set correctly
        EntraUserDto sessionUser = (EntraUserDto) testSession.getAttribute("user");
        assertThat(sessionUser.getFirstName()).isEqualTo("Test");
        assertThat(sessionUser.getLastName()).isEqualTo("User");
        assertThat(sessionUser.getFullName()).isEqualTo("Test User");
        assertThat(sessionUser.getEmail()).isEqualTo("test@valid-domain.com");
    }

    @Test
    void postUser_shouldHandleBothExistingUserAndInvalidDomain() {
        // Given
        UserDetailsForm userDetailsForm = new UserDetailsForm();
        userDetailsForm.setEmail("existing@invalid-domain.com");
        userDetailsForm.setFirstName("Test");
        userDetailsForm.setLastName("User");

        EntraUserDto user = new EntraUserDto();
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("user", user);

        when(userService.userExistsByEmail("existing@invalid-domain.com")).thenReturn(true);
        when(emailValidationService.isValidEmailDomain("existing@invalid-domain.com")).thenReturn(false);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);

        Model sessionModel = new ExtendedModelMap();
        sessionModel.addAttribute("userTypes", List.of());
        sessionModel.addAttribute("user", user);
        testSession.setAttribute("createUserDetailsModel", sessionModel);

        // When
        String result = userController.postUser(userDetailsForm, bindingResult, testSession, model);

        // Then
        verify(emailValidationService).isValidEmailDomain("existing@invalid-domain.com");
        verify(bindingResult).rejectValue("email", "error.email", "Email address already exists");
        verify(bindingResult).rejectValue("email", "email.invalidDomain",
                "The email address domain is not valid or cannot receive emails.");
        assertThat(result).isEqualTo("add-user-details");
    }

    @Test
    void postUser_shouldNotValidateDomainWhenEmailValidationFails() {
        // Given
        UserDetailsForm userDetailsForm = new UserDetailsForm();
        userDetailsForm.setEmail(""); // Empty email to trigger validation error
        userDetailsForm.setFirstName("Test");
        userDetailsForm.setLastName("User");

        EntraUserDto user = new EntraUserDto();
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("user", user);

        // Mock validation errors (e.g., empty email)
        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);

        Model sessionModel = new ExtendedModelMap();
        sessionModel.addAttribute("userTypes", List.of());
        sessionModel.addAttribute("user", user);
        testSession.setAttribute("createUserDetailsModel", sessionModel);

        // When
        String result = userController.postUser(userDetailsForm, bindingResult, testSession, model);

        // Then
        // EmailValidationService should not be called even with empty email
        verify(emailValidationService, never()).isValidEmailDomain(any());
        assertThat(result).isEqualTo("add-user-details");
    }

    @Test
    void testCreateUserFirm_ShouldReturnAddUserFirmView() {
        // Given
        FirmSearchForm firmSearchForm = FirmSearchForm.builder().build();
        MockHttpSession testSession = new MockHttpSession();
        Model testModel = new ExtendedModelMap();

        // When
        String view = userController.createUserFirm(firmSearchForm, testSession, testModel, 10);

        // Then
        assertThat(view).isEqualTo("add-user-firm");
        assertThat(testModel.getAttribute("firmSearchForm")).isEqualTo(firmSearchForm);
        assertThat(testSession.getAttribute("firm")).isNull();
        assertThat(testSession.getAttribute("selectedFirm")).isNull();
    }

    @Test
    void manageUser_shouldHandleNullUserAppRoles() {
        // Given - Editor is an Internal user
        EntraUser editorEntraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        UserProfile editorUserProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .entraUser(editorEntraUser)
                .appRoles(Set.of())
                .offices(Set.of())
                .userType(UserType.INTERNAL)
                .build();
        // Given
        String userId = UUID.randomUUID().toString();
        EntraUserDto user = new EntraUserDto();
        user.setId(userId);

        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.randomUUID()) // Add ID to prevent null pointer
                .userType(UserType.EXTERNAL) // Add type to prevent null pointer
                .entraUser(user)
                .silasStatus(UserProfileSilasStatus.COMPLETE)
                .appRoles(List.of()) // Empty list instead of null
                .offices(List.of()) // Empty list instead of null
                .build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));
        when(userService.calculateSilasStatusForUserProfile(any(UserProfileDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);

        // When
        String view = userController.manageUser(userId, model, session, authentication);

        // Then
        assertThat(view).isEqualTo("manage-user");
        // Controller adds UserProfileDto, not EntraUserDto
        assertThat(model.getAttribute("user")).isEqualTo(userProfile);
        // Will be empty list, not null
        assertThat(model.getAttribute("userAppRoles")).isNotNull();
        // Will be empty list, not null
        assertThat(model.getAttribute("userOffices")).isNotNull();
    }

    @Test
    void manageUser_shouldHandleNullAppRolesAndOffices() {
        // Given - simulates a newly created multi-firm user without initial profile
        // data
        String userId = UUID.randomUUID().toString();
        EntraUserDto user = new EntraUserDto();
        user.setId(userId);
        user.setFirstName("Test");
        user.setLastName("User");

        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.randomUUID())
                .userType(UserType.EXTERNAL)
                .entraUser(user)
                .appRoles(null) // Explicitly null to test null handling
                .offices(null) // Explicitly null to test null handling
                .build();
        // Given - Editor is an Internal user
        EntraUser editorEntraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        UserProfile editorUserProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .entraUser(editorEntraUser)
                .appRoles(Set.of())
                .offices(Set.of())
                .userType(UserType.INTERNAL)
                .build();

        when(loginService.getCurrentProfile(authentication)).thenReturn(editorUserProfile);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));
        when(userService.isAccessGranted(any())).thenReturn(false);
        when(accessControlService.canEditUser(any())).thenReturn(true);
        when(userService.calculateSilasStatusForUserProfile(any(UserProfileDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);

        // When
        String view = userController.manageUser(userId, model, session, authentication);

        // Then
        assertThat(view).isEqualTo("manage-user");
        assertThat(model.getAttribute("user")).isEqualTo(userProfile);
        assertThat(model.getAttribute("userAppRoles")).isNotNull().asList().isEmpty();
        assertThat(model.getAttribute("userOffices")).isNotNull().asList().isEmpty();
    }

    @Test
    void addUserCreated_shouldRemoveUserFromSession() {
        // Given
        EntraUserDto user = new EntraUserDto();
        user.setFirstName("Test");
        user.setLastName("User");

        UserProfileDto userProfile = UserProfileDto.builder().id(UUID.randomUUID()).build();

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("user", user);
        testSession.setAttribute("userProfile", userProfile);
        testSession.setAttribute("isUserManager", true);
        testSession.setAttribute("firmSearchForm", new FirmSearchForm());
        testSession.setAttribute("createUserDetailsModel", model);

        // When
        String view = userController.addUserCreated(model, testSession);

        // Then
        assertThat(view).isEqualTo("add-user-created");
        assertThat(model.getAttribute("user")).isEqualTo(user);
        assertThat(testSession.getAttribute("user")).isNull();
        assertThat(testSession.getAttribute("userProfile")).isNull();
        assertThat(testSession.getAttribute("isUserManager")).isNull();
        assertThat(testSession.getAttribute("firmSearchForm")).isNull();
        assertThat(testSession.getAttribute("createUserDetailsModel")).isNull();
        assertThat(model.getAttribute("userProfile")).isNotNull();
    }

    @Test
    void editUserOffices_shouldHandlePartialOfficeAccess() {
        // Given
        String userId = "user123";
        EntraUserDto user = new EntraUserDto();
        user.setId(userId);

        UUID office1Id = UUID.randomUUID();
        UUID office2Id = UUID.randomUUID();
        UUID office3Id = UUID.randomUUID();

        Office.Address address = Office.Address.builder().addressLine1("addressLine1").city("city").postcode("pst_code")
                .build();
        Office office1 = Office.builder().id(office1Id).address(address).build();
        Office office2 = Office.builder().id(office2Id).address(address).build();
        Office office3 = Office.builder().id(office3Id).address(address).build();
        OfficeDto office1Dto = OfficeDto.builder().id(office1.getId())
                .address(OfficeDto.AddressDto.builder().addressLine1(address.getAddressLine1())
                        .city(address.getCity()).postcode(address.getPostcode()).build())
                .build();
        OfficeDto office3Dto = OfficeDto.builder().id(office3.getId())
                .address(OfficeDto.AddressDto.builder().addressLine1(address.getAddressLine1())
                        .city(address.getCity()).postcode(address.getPostcode()).build())
                .build();

        List<OfficeDto> userOffices = List.of(office1Dto, office3Dto); // User has access to 2 out of 3 offices
        List<Office> allOffices = List.of(office1, office2, office3);

        // Mock user firms for the new firmService call
        FirmDto firmDto = FirmDto.builder().id(UUID.randomUUID()).build();
        List<FirmDto> userFirms = List.of(firmDto);

        UserProfileDto userProfileDto = UserProfileDto.builder()
                .entraUser(user)
                .build();
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfileDto));
        when(firmService.getUserFirmsByUserId(userId)).thenReturn(userFirms);
        when(officeService.getOfficesByFirms(anyList())).thenReturn(allOffices);
        when(userService.getUserOfficesByUserId(userId)).thenReturn(userOffices);
        UserProfile userProfile = UserProfile.builder()
                .id(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))
                .appRoles(Set.of(
                        AppRole.builder()
                                .name("Firm User Manager")
                                .build()))
                .build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(userProfile);

        MockHttpSession testSession = new MockHttpSession();

        // When
        String view = userController.editUserOffices(userId, model, authentication, testSession);

        // Then
        assertThat(view).isEqualTo("edit-user-offices");
        assertThat(model.getAttribute("hasAllOffices")).isEqualTo(false);

        @SuppressWarnings("unchecked")
        List<OfficeModel> officeData = (List<OfficeModel>) model.getAttribute("officeData");
        assertThat(officeData).hasSize(3);
        assertThat(officeData.get(0).isSelected()).isTrue(); // office1
        assertThat(officeData.get(1).isSelected()).isFalse(); // office2
        assertThat(officeData.get(2).isSelected()).isTrue(); // office3

        OfficesForm officesForm = (OfficesForm) model.getAttribute("officesForm");
        assertThat(officesForm.getOffices()).containsExactlyInAnyOrder(
                office1Id.toString(), office3Id.toString());
    }

    @Test
    void whenHandleException_thenRedirectToErrorPage() {

        // Arrange & Act
        RedirectView result = userController.handleException(new Exception());

        // Assert
        assertThat(result.getUrl()).isEqualTo("/error");
    }

    // ===== GRANT ACCESS FLOW TESTS =====

    @Test
    void grantUserAccess_shouldRedirectToGrantAccessApps() {
        // Given
        String userId = "550e8400-e29b-41d4-a716-446655440000";

        // When
        String result = userController.grantUserAccess(userId);

        // Then
        assertThat(result).isEqualTo("redirect:/admin/users/grant-access/" + userId + "/apps");
    }

    @Test
    void grantAccessEditUserApps_shouldPopulateModelAndReturnView() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440001";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));
        user.setUserType(UserType.EXTERNAL);

        AppDto app1 = new AppDto();
        app1.setId("app1");
        app1.setName("App 1");
        app1.setEnabled(true);
        AppDto app2 = new AppDto();
        app2.setId("app2");
        app2.setName("App 2");
        app2.setEnabled(true);

        Set<AppDto> userApps = Set.of(app1);
        List<AppDto> availableApps = List.of(app1, app2);

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getUserAppsByUserId(userId)).thenReturn(userApps);
        when(userService.getAppsByUserType(UserType.EXTERNAL)).thenReturn(availableApps);
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().id(UUID.randomUUID()).appRoles(new HashSet<>()).build());
        when(roleAssignmentService.canUserAssignRolesForApp(any(), any())).thenReturn(true);
        when(accessControlService.canAssignExternalAppRoles(any())).thenReturn(true);

        // When
        String view = userController.grantAccessEditUserApps(userId, new ApplicationsForm(), model,
                redirectAttributes, new MockHttpSession(), authentication);

        // Then
        assertThat(view).isEqualTo("grant-access-user-apps");
        assertThat(model.getAttribute("user")).isEqualTo(user);

        @SuppressWarnings("unchecked")
        List<AppDto> apps = (List<AppDto>) model.getAttribute("apps");
        assertThat(apps).hasSize(2);
        assertThat(apps.get(0).isSelected()).isTrue(); // app1 should be selected
        assertThat(apps.get(1).isSelected()).isFalse(); // app2 should not be selected
    }

    @Test
    void grantAccessEditUserApps_userNotPermittedToAddExternalRoles() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440001";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));
        user.setUserType(UserType.EXTERNAL);

        AppDto app1 = new AppDto();
        app1.setId("app1");
        app1.setName("App 1");
        app1.setEnabled(true);
        AppDto app2 = new AppDto();
        app2.setId("app2");
        app2.setName("App 2");
        app2.setEnabled(true);

        Set<AppDto> userApps = Set.of(app1);
        List<AppDto> availableApps = List.of(app1, app2);

        // When
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().id(UUID.randomUUID()).appRoles(new HashSet<>()).build());
        when(accessControlService.canAssignExternalAppRoles(any())).thenReturn(false);

        // When
        String view = userController.grantAccessEditUserApps(userId, new ApplicationsForm(), model,
                redirectAttributes, new MockHttpSession(), authentication);

        // Then
        assertThat(view).startsWith("redirect:/admin/users/manage/");
    }

    @Test
    void grantAccessEditUserApps_userNotPermittedToAddInternalRoles() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440001";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));
        user.setUserType(UserType.INTERNAL);

        AppDto app1 = new AppDto();
        app1.setId("app1");
        app1.setName("App 1");
        app1.setEnabled(true);
        AppDto app2 = new AppDto();
        app2.setId("app2");
        app2.setName("App 2");
        app2.setEnabled(true);

        Set<AppDto> userApps = Set.of(app1);
        List<AppDto> availableApps = List.of(app1, app2);

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().id(UUID.randomUUID()).appRoles(new HashSet<>()).build());
        when(accessControlService.canAssignInternalAppRoles(any())).thenReturn(false);

        // When
        String view = userController.grantAccessEditUserApps(userId, new ApplicationsForm(), model,
                redirectAttributes, new MockHttpSession(), authentication);

        // Then
        assertThat(view).startsWith("redirect:/admin/users/manage/");
    }

    @Test
    void grantAccessSetSelectedApps_shouldRedirectToRolesWhenAppsSelected() {
        // Given
        ApplicationsForm applicationsForm = new ApplicationsForm();
        applicationsForm.setApps(List.of("app1", "app2"));
        MockHttpSession testSession = new MockHttpSession();
        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(false);

        AppDto app1 = AppDto.builder().id("app1").ordinal(1).build();
        AppDto app2 = AppDto.builder().id("app2").ordinal(2).build();
        when(userService.getAppByAppId("app1")).thenReturn(Optional.of(app1));
        when(userService.getAppByAppId("app2")).thenReturn(Optional.of(app2));

        // When
        String userId = "550e8400-e29b-41d4-a716-446655440000";
        String result = userController.grantAccessSetSelectedApps(userId, applicationsForm, bindingResult,
                authentication, model, testSession);

        // Then
        assertThat(result).isEqualTo("redirect:/admin/users/grant-access/" + userId + "/roles");
        assertThat(testSession.getAttribute("grantAccessSelectedApps")).isEqualTo(List.of("app1", "app2"));
    }

    @Test
    void grantAccessSetSelectedApps_shouldRedirectToManageUserWhenNoAppsSelected() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440000";
        ApplicationsForm applicationsForm = new ApplicationsForm();
        applicationsForm.setApps(null); // No apps selected
        final MockHttpSession testSession = new MockHttpSession();
        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);

        UserProfileDto userProfileDto = new UserProfileDto();
        EntraUserDto entraUser = new EntraUserDto();
        userProfileDto.setEntraUser(entraUser);
        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("test user");

        testSession.setAttribute("grantAccessUserAppsModel", null);

        // When
        String result = userController.grantAccessSetSelectedApps(userId, applicationsForm, bindingResult,
                authentication, model, testSession);

        // Then
        assertThat(result).isEqualTo("redirect:/admin/users/grant-access/" + userId + "/apps");
    }

    @Test
    void grantAccessSetSelectedApps_shouldReturnToFormOnValidationErrors() {
        // Given
        ApplicationsForm applicationsForm = new ApplicationsForm();
        applicationsForm.setApps(null); // This will trigger validation error

        // Mock session model with apps data
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));

        AppDto app1 = new AppDto();
        app1.setId("app1");
        app1.setName("App 1");
        app1.setEnabled(true);
        List<AppDto> apps = List.of(app1);

        Model sessionModel = new ExtendedModelMap();
        sessionModel.addAttribute("user", user);
        sessionModel.addAttribute("apps", apps);

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("grantAccessUserAppsModel", sessionModel);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);

        // When
        String userId = "550e8400-e29b-41d4-a716-446655440000";
        String result = userController.grantAccessSetSelectedApps(userId, applicationsForm, bindingResult,
                authentication, model, testSession);

        // Then
        assertThat(result).isEqualTo("grant-access-user-apps");
        assertThat(model.getAttribute("user")).isEqualTo(user);
        assertThat(model.getAttribute("apps")).isEqualTo(apps);
    }

    @Test
    void grantAccessSetSelectedApps_shouldRedirectWhenValidationErrorsAndNoSessionModel() {
        // Given
        String userId = "550e8400-e29b-41d4-a716-446655440000";
        ApplicationsForm applicationsForm = new ApplicationsForm();
        applicationsForm.setApps(null); // This will trigger validation error

        MockHttpSession testSession = new MockHttpSession();
        // No session model present

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);

        // When
        String result = userController.grantAccessSetSelectedApps(userId, applicationsForm, bindingResult,
                authentication, model, testSession);

        // Then
        assertThat(result).isEqualTo("redirect:/admin/users/grant-access/" + userId + "/apps");
    }

    @Test
    void grantAccessSetSelectedApps_shouldHandleNonEditableApps() {
        // Given
        ApplicationsForm applicationsForm = new ApplicationsForm();
        applicationsForm.setApps(null); // This will trigger validation error

        // Mock session model with apps data
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));

        AppDto app1 = AppDto.builder().id("app1").name("App 1").enabled(true).ordinal(1).build();
        AppRoleDto role1 = AppRoleDto.builder().app(app1).id("role1").name("Role 1").ordinal(1).build();
        AppDto app2 = AppDto.builder().id("app2").name("App 2").enabled(false).ordinal(2).build();
        AppRoleDto role2 = AppRoleDto.builder().app(app2).id("role2").name("Role 2").ordinal(2).build();
        AppDto app3 = AppDto.builder().id("app3").name("App 3").enabled(true).ordinal(3).build();
        AppRoleDto role3 = AppRoleDto.builder().app(app3).id("role3").name("Role 3").ordinal(3).build();
        List<AppDto> apps = List.of(app1, app2, app3);
        final List<AppRoleDto> roles = List.of(role1, role2, role3);

        Model sessionModel = new ExtendedModelMap();
        sessionModel.addAttribute("user", user);
        sessionModel.addAttribute("apps", apps);

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("grantAccessUserAppsModel", sessionModel);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(false);

        // When
        when(userService.getUserAppRolesByUserId(anyString())).thenReturn(roles);
        Set<AppRole> editorRoles = Set.of(AppRole.builder().build());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(editorRoles).build());
        when(roleAssignmentService.canAssignRole(any(), any())).thenReturn(false).thenReturn(true).thenReturn(true);
        String userId = "550e8400-e29b-41d4-a716-446655440000";
        String result = userController.grantAccessSetSelectedApps(userId, applicationsForm, bindingResult,
                authentication, model, testSession);

        // Then
        assertThat(result).startsWith("redirect:/admin/users/grant-access/");
        List<String> nonEditableAppRoles = (List<String>) testSession.getAttribute("nonEditableRoles");
        assertThat(nonEditableAppRoles).isNotEmpty();
        assertThat(nonEditableAppRoles).containsExactly("role1", "role2");
    }

    @Test
    void grantAccessEditUserRoles_shouldPopulateModelAndReturnView() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440002";
        UserProfileDto user = new UserProfileDto();
        user.setUserType(UserType.EXTERNAL);
        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));

        AppDto currentApp = new AppDto();
        currentApp.setId("app1");
        currentApp.setName("App 1");

        AppRoleDto role1 = new AppRoleDto();
        role1.setId(UUID.randomUUID().toString());
        role1.setName("Role 1");
        AppRoleDto role2 = new AppRoleDto();
        role2.setId(UUID.randomUUID().toString());
        role2.setName("Role 2");
        final List<AppRoleDto> roles = List.of(role1, role2);

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("grantAccessSelectedApps", List.of("app1"));

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getAppByAppId("app1")).thenReturn(Optional.of(currentApp));
        when(userService.getAppRolesByAppIdAndUserType(eq("app1"), any(), eq(null))).thenReturn(roles);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(roles);
        when(accessControlService.canAssignExternalAppRoles(userId)).thenReturn(true);
        // When
        String view = userController.grantAccessEditUserRoles(userId, 0, new RolesForm(), authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("grant-access-user-roles");
        assertThat(model.getAttribute("user")).isEqualTo(user);
        assertThat(model.getAttribute("grantAccessSelectedAppIndex")).isEqualTo(0);
        assertThat(model.getAttribute("grantAccessCurrentApp")).isEqualTo(currentApp);
        assertThat(testSession.getAttribute("grantAccessUserRolesModel")).isNotNull();
    }

    @Test
    void grantAccessEditUserSingleRoleApp_shouldPopulateModelAndRedirectToOffices() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440002";
        UserProfileDto user = new UserProfileDto();
        user.setUserType(UserType.EXTERNAL);
        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));

        AppDto currentApp = new AppDto();
        currentApp.setId("app1");
        currentApp.setName("App 1");

        AppRoleDto role1 = new AppRoleDto();
        role1.setId(UUID.randomUUID().toString());
        role1.setName("Role 1");
        final List<AppRoleDto> roles = List.of(role1);

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("grantAccessSelectedApps", List.of("app1"));

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getAppRolesByAppIdAndUserType(eq("app1"), any(), eq(null))).thenReturn(roles);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(roles);
        when(accessControlService.canAssignExternalAppRoles(userId)).thenReturn(true);
        // When
        String view = userController.grantAccessEditUserRoles(userId, 0, new RolesForm(), authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/users/grant-access/" + userId + "/offices");
    }

    @Test
    void grantAccessEditUserRoles_shouldRedirectToManageUserWhenNoAppsAssigned() {
        // Given
        String userId = "550e8400-e29b-41d4-a716-446655440003";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));

        MockHttpSession testSession = new MockHttpSession();
        // No apps in session, and user has no apps

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));

        // When
        String view = userController.grantAccessEditUserRoles(userId, 0, new RolesForm(), authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/users/grant-access/" + userId + "/apps");

    }

    @Test
    void grantAccessUpdateUserRoles_shouldRedirectToNextAppWhenNotLastApp() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440000";
        RolesForm rolesForm = new RolesForm();
        rolesForm.setRoles(List.of("role1"));

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("grantAccessSelectedApps", List.of("app1", "app2"));

        Model sessionModel = new ExtendedModelMap();
        sessionModel.addAttribute("grantAccessSelectedAppIndex", 0);
        testSession.setAttribute("grantAccessUserRolesModel", sessionModel);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(false);

        // When
        String view = userController.grantAccessUpdateUserRoles(userId, rolesForm, bindingResult, 0, authentication,
                model, testSession);

        // Then
        assertThat(view).startsWith("redirect:/admin/users/grant-access/");
        assertThat(view).contains("/roles?selectedAppIndex=1");

        @SuppressWarnings("unchecked")
        Map<Integer, List<String>> allRoles = (Map<Integer, List<String>>) testSession
                .getAttribute("grantAccessAllSelectedRoles");
        assertThat(allRoles).isNotNull();
        assertThat(allRoles.get(0)).containsExactly("role1");
    }

    @Test
    void grantAccessUpdateUserRoles_shouldCompleteRolesAndRedirectToOfficesOnLastApp() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440004";
        RolesForm rolesForm = new RolesForm();
        rolesForm.setRoles(List.of("role2"));

        UserProfileDto user = new UserProfileDto();
        EntraUserDto entraUser = new EntraUserDto();
        user.setEntraUser(entraUser);
        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("test user");

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("grantAccessSelectedApps", List.of("app1", "app2"));

        // Existing roles for previous app
        Map<Integer, List<String>> existingRoles = new HashMap<>();
        existingRoles.put(0, List.of("role1"));
        testSession.setAttribute("grantAccessAllSelectedRoles", existingRoles);

        Model sessionModel = new ExtendedModelMap();
        testSession.setAttribute("grantAccessUserRolesModel", sessionModel);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(false);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));

        // When - updating roles for last app (index 1)
        String view = userController.grantAccessUpdateUserRoles(
                userId,
                rolesForm,
                bindingResult,
                1,
                authentication,
                model, testSession);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/users/grant-access/" + userId + "/offices");
        assertThat(testSession.getAttribute("grantAccessUserRolesModel")).isNotNull();
        assertThat(testSession.getAttribute("grantAccessAllSelectedRoles")).isNotNull();
    }

    @Test
    void grantAccessUpdateUserRoles_shouldHandleNonEditableAppRoles() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440004";
        RolesForm rolesForm = new RolesForm();
        rolesForm.setRoles(List.of("role2"));

        final AppDto app1 = AppDto.builder().id("app1").name("App 1").enabled(true).ordinal(1).build();
        final AppRoleDto role1 = AppRoleDto.builder().app(app1).id("role1").name("Role 1").ordinal(1).build();
        final AppDto app2 = AppDto.builder().id("app2").name("App 2").enabled(false).ordinal(2).build();
        final AppRoleDto role2 = AppRoleDto.builder().app(app2).id("role2").name("Role 2").ordinal(2).build();

        UserProfileDto user = new UserProfileDto();
        EntraUserDto entraUser = new EntraUserDto();
        user.setEntraUser(entraUser);
        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("test user");

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("grantAccessSelectedApps", List.of("app1", "app2"));

        // Existing roles for previous app
        Map<Integer, List<String>> existingRoles = new HashMap<>();
        existingRoles.put(0, List.of("role1"));
        testSession.setAttribute("grantAccessAllSelectedRoles", existingRoles);

        Model sessionModel = new ExtendedModelMap();
        testSession.setAttribute("grantAccessUserRolesModel", sessionModel);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(false);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of(role1, role2));
        when(roleAssignmentService.canUserAssignRolesForApp(any(), any())).thenReturn(false).thenReturn(false);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));

        // When - updating roles for last app (index 1)
        String view = userController.grantAccessUpdateUserRoles(
                userId,
                rolesForm,
                bindingResult,
                1,
                authentication,
                model, testSession);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/users/grant-access/" + userId + "/offices");
        assertThat(testSession.getAttribute("grantAccessUserRolesModel")).isNotNull();
        assertThat(testSession.getAttribute("grantAccessAllSelectedRoles")).isNotNull();
        List<String> nonEditableAppRoles = (List<String>) testSession.getAttribute("nonEditableRoles");
        assertThat(nonEditableAppRoles).isNotEmpty();
        assertThat(nonEditableAppRoles).containsExactly("role1", "role2");
    }

    @Test
    void grantAccessUpdateUserRoles_shouldReturnToFormOnValidationErrors() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440005";
        RolesForm rolesForm = new RolesForm();
        rolesForm.setRoles(null); // Validation error

        Model sessionModel = new ExtendedModelMap();
        AppRoleViewModel role1 = AppRoleViewModel.builder().name("role1").selected(true).build();
        sessionModel.addAttribute("roles", List.of(role1));
        sessionModel.addAttribute("user", new UserProfileDto());
        sessionModel.addAttribute("grantAccessSelectedAppIndex", 0);
        sessionModel.addAttribute("grantAccessCurrentApp", new AppDto());

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("grantAccessUserRolesModel", sessionModel);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);

        // When
        String view = userController.grantAccessUpdateUserRoles(userId, rolesForm, bindingResult, 0, authentication,
                model, testSession);

        // Then
        assertThat(view).isEqualTo("grant-access-user-roles");
        @SuppressWarnings("unchecked")
        List<AppRoleViewModel> roles = (List<AppRoleViewModel>) model.getAttribute("roles");
        assertThat(roles).hasSize(1);
        assertThat(roles.getFirst().isSelected()).isFalse(); // Should be deselected due to validation error
    }

    @Test
    void grantAccessEditUserOffices_shouldPopulateModelAndReturnView() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440006";
        UserProfileDto user = new UserProfileDto();

        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));
        user.setEntraUser(EntraUserDto.builder()
                .multiFirmUser(false)
                .build());
        UUID office1Id = UUID.randomUUID();
        UUID office2Id = UUID.randomUUID();
        Office office1 = Office.builder().id(office1Id).code("Office 1")
                .address(Office.Address.builder().addressLine1("Address 1").build()).build();
        Office office2 = Office.builder().id(office2Id).code("Office 2")
                .address(Office.Address.builder().addressLine1("Address 2").build()).build();
        OfficeDto office1Dto = OfficeDto.builder().id(office1.getId())
                .address(OfficeDto.AddressDto.builder().addressLine1(office1.getAddress().getAddressLine1())
                        .build())
                .build();

        List<OfficeDto> userOffices = List.of(office1Dto); // User has access to office1 only
        List<Office> allOffices = List.of(office1, office2);

        FirmDto firmDto = FirmDto.builder().id(UUID.randomUUID()).build();
        List<FirmDto> userFirms = List.of(firmDto);

        MockHttpSession testSession = new MockHttpSession();

        UserProfile userProfile = UserProfile.builder()
                .id(UUID.fromString(userId))
                .appRoles(Set.of(
                        AppRole.builder()
                                .name("Firm User Manager")
                                .build()))
                .build();

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getUserOfficesByUserId(userId)).thenReturn(userOffices);
        when(firmService.getUserFirmsByUserId(userId)).thenReturn(userFirms);
        when(officeService.getOfficesByFirms(anyList())).thenReturn(allOffices);
        when(loginService.getCurrentProfile(authentication)).thenReturn(userProfile);
        // When
        String view = userController.grantAccessEditUserOffices(userId, model, authentication, testSession);

        // Then
        assertThat(view).isEqualTo("grant-access-user-offices");
        assertThat(model.getAttribute("user")).isEqualTo(user);
        assertThat(model.getAttribute("hasAllOffices")).isEqualTo(false);
        assertThat(model.getAttribute("hasNoOffices")).isEqualTo(false);
        assertThat(model.getAttribute("shouldShowNoOffice")).isEqualTo(false);
        @SuppressWarnings("unchecked")
        List<OfficeModel> officeData = (List<OfficeModel>) model.getAttribute("officeData");
        assertThat(officeData).hasSize(2);
        assertThat(officeData.get(0).isSelected()).isTrue(); // office1 should be selected
        assertThat(officeData.get(1).isSelected()).isFalse(); // office2 should not be selected

        OfficesForm form = (OfficesForm) model.getAttribute("officesForm");
        assertThat(form.getOffices()).contains(office1Id.toString());
        assertThat(testSession.getAttribute("grantAccessUserOfficesModel")).isNotNull();
    }

    @Test
    void grantAccessEditUserOffices_shouldPopulateModelAndReturnViewWhenHaveOfficeSession() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440006";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));
        user.setEntraUser(EntraUserDto.builder()
                .multiFirmUser(false)
                .build());
        UUID office1Id = UUID.randomUUID();
        Office office1 = Office.builder().id(office1Id).code("Office 1")
                .address(Office.Address.builder().addressLine1("Address 1").build()).build();

        OfficeDto office1Dto = OfficeDto.builder().id(office1.getId())
                .address(OfficeDto.AddressDto.builder().addressLine1(office1.getAddress().getAddressLine1())
                        .build())
                .build();

        List<OfficeDto> userOffices = List.of(office1Dto); // User has access to office1 only

        MockHttpSession testSession = new MockHttpSession();
        List<String> selectedOffices = userOffices.stream()
                .map(map -> map.getId().toString())
                .toList();

        testSession.setAttribute("selectedOffices", selectedOffices);

        when(officeService.getOfficesByIds(selectedOffices)).thenReturn(userOffices);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));

        List<FirmDto> userFirms = List.of(FirmDto.builder().id(UUID.randomUUID()).build());
        when(firmService.getUserFirmsByUserId(userId)).thenReturn(userFirms);
        UUID office2Id = UUID.randomUUID();
        Office office2 = Office.builder().id(office2Id).code("Office 2")
                .address(Office.Address.builder().addressLine1("Address 2").build()).build();
        List<Office> allOffices = List.of(office1, office2);
        UserProfile userProfile = UserProfile.builder()
                .id(UUID.fromString(userId))
                .appRoles(Set.of(
                        AppRole.builder()
                                .name("Firm User Manager")
                                .build()))
                .build();
        when(officeService.getOfficesByFirms(anyList())).thenReturn(allOffices);
        when(loginService.getCurrentProfile(authentication)).thenReturn(userProfile);

        // When
        String view = userController.grantAccessEditUserOffices(userId, model, authentication, testSession);

        // Then
        assertThat(view).isEqualTo("grant-access-user-offices");
        assertThat(model.getAttribute("user")).isEqualTo(user);
        assertThat(model.getAttribute("hasAllOffices")).isEqualTo(false);
        assertThat(model.getAttribute("hasNoOffices")).isEqualTo(false);
        assertThat(model.getAttribute("shouldShowNoOffice")).isEqualTo(false);

        @SuppressWarnings("unchecked")
        List<OfficeModel> officeData = (List<OfficeModel>) model.getAttribute("officeData");
        assertThat(officeData).hasSize(2);
        assertThat(officeData.get(0).isSelected()).isTrue(); // office1 should be selected
        assertThat(officeData.get(1).isSelected()).isFalse(); // office2 should not be selected

        OfficesForm form = (OfficesForm) model.getAttribute("officesForm");
        assertThat(form.getOffices()).contains(office1Id.toString());
        assertThat(testSession.getAttribute("grantAccessUserOfficesModel")).isNotNull();
    }

    @Test
    void grantAccessEditUserOffices_shouldHandleAccessToAllOffices() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440007";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));
        user.setUnrestrictedOfficeAccess(true);
        user.setEntraUser(EntraUserDto.builder()
                .multiFirmUser(false)
                .build());
        UUID office1Id = UUID.randomUUID();
        UUID office2Id = UUID.randomUUID();
        Office office1 = Office.builder().id(office1Id).code("Office 1")
                .address(Office.Address.builder().addressLine1("Address 1").build()).build();
        Office office2 = Office.builder().id(office2Id).code("Office 2")
                .address(Office.Address.builder().addressLine1("Address 2").build()).build();

        List<OfficeDto> userOffices = List.of(); // User has access to all offices
        List<Office> allOffices = List.of(office1, office2);

        FirmDto firmDto = FirmDto.builder().id(UUID.randomUUID()).build();
        final List<FirmDto> userFirms = List.of(firmDto);

        MockHttpSession testSession = new MockHttpSession();
        UserProfile userProfile = UserProfile.builder()
                .id(UUID.fromString(userId))
                .appRoles(Set.of(
                        AppRole.builder()
                                .name("Firm User Manager")
                                .build()))
                .build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(userProfile);

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getUserOfficesByUserId(userId)).thenReturn(userOffices);
        when(firmService.getUserFirmsByUserId(userId)).thenReturn(userFirms);
        when(officeService.getOfficesByFirms(anyList())).thenReturn(allOffices);

        // When
        String view = userController.grantAccessEditUserOffices(userId, model, authentication, testSession);

        // Then
        assertThat(view).isEqualTo("grant-access-user-offices");
        assertThat(model.getAttribute("hasAllOffices")).isEqualTo(true);
        assertThat(model.getAttribute("hasNoOffices")).isEqualTo(false);
        assertThat(model.getAttribute("shouldShowNoOffice")).isEqualTo(false);

        OfficesForm form = (OfficesForm) model.getAttribute("officesForm");
        assertThat(form.getOffices()).contains("ALL");
    }

    @Test
    void grantAccessEditUserOffices_shouldHandleAccessToNoOffices() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440007";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));
        user.setUnrestrictedOfficeAccess(false);
        user.setEntraUser(EntraUserDto.builder()
                .multiFirmUser(false)
                .build());
        UUID office1Id = UUID.randomUUID();
        UUID office2Id = UUID.randomUUID();
        Office office1 = Office.builder().id(office1Id).code("Office 1")
                .address(Office.Address.builder().addressLine1("Address 1").build()).build();
        Office office2 = Office.builder().id(office2Id).code("Office 2")
                .address(Office.Address.builder().addressLine1("Address 2").build()).build();

        List<OfficeDto> userOffices = List.of(); // User has access to all offices
        List<Office> allOffices = List.of(office1, office2);

        FirmDto firmDto = FirmDto.builder().id(UUID.randomUUID()).build();
        final List<FirmDto> userFirms = List.of(firmDto);

        MockHttpSession testSession = new MockHttpSession();
        UserProfile userProfile = UserProfile.builder()
                .id(UUID.fromString(userId))
                .appRoles(Set.of(
                        AppRole.builder()
                                .name("Firm User Manager")
                                .build()))
                .build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(userProfile);

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getUserOfficesByUserId(userId)).thenReturn(userOffices);
        when(firmService.getUserFirmsByUserId(userId)).thenReturn(userFirms);
        when(officeService.getOfficesByFirms(anyList())).thenReturn(allOffices);

        // When
        String view = userController.grantAccessEditUserOffices(userId, model, authentication, testSession);

        // Then
        assertThat(view).isEqualTo("grant-access-user-offices");
        assertThat(model.getAttribute("hasAllOffices")).isEqualTo(false);
        assertThat(model.getAttribute("hasNoOffices")).isEqualTo(true);
        assertThat(model.getAttribute("shouldShowNoOffice")).isEqualTo(false);

        OfficesForm form = (OfficesForm) model.getAttribute("officesForm");
        assertThat(form.getOffices()).contains("NO_OFFICES");
    }

    @Test
    void grantAccessEditUserOffices_shouldHandleAccessToNoOfficesNotFirmProvideExternalAdmin() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440007";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));
        user.setUnrestrictedOfficeAccess(false);
        user.setUserProfileStatus(UserProfileStatus.PENDING);
        user.setEntraUser(EntraUserDto.builder()
                .multiFirmUser(false)
                .build());
        UUID office1Id = UUID.randomUUID();
        UUID office2Id = UUID.randomUUID();
        Office office1 = Office.builder().id(office1Id).code("Office 1")
                .address(Office.Address.builder().addressLine1("Address 1").build()).build();
        Office office2 = Office.builder().id(office2Id).code("Office 2")
                .address(Office.Address.builder().addressLine1("Address 2").build()).build();

        List<OfficeDto> userOffices = List.of(); // User has access to all offices
        List<Office> allOffices = List.of(office1, office2);

        FirmDto firmDto = FirmDto.builder().id(UUID.randomUUID()).build();
        final List<FirmDto> userFirms = List.of(firmDto);

        UserProfile userProfile = UserProfile.builder()
                .id(UUID.fromString(userId))
                .appRoles(Set.of(
                        AppRole.builder()
                                .name(EXTERNAL_USER_ADMIN.getDescription())
                                .build()))
                .build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(userProfile);

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getUserOfficesByUserId(userId)).thenReturn(userOffices);
        when(firmService.getUserFirmsByUserId(userId)).thenReturn(userFirms);
        when(officeService.getOfficesByFirms(anyList())).thenReturn(allOffices);
        when(appRoleService.getByIds(any())).thenReturn(List.of(AppRoleDto.builder()
                .name("other role")
                .build()));
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("allSelectedRoles", Set.of("other role"));

        // When
        String view = userController.grantAccessEditUserOffices(userId, model, authentication, testSession);

        // Then
        assertThat(view).isEqualTo("grant-access-user-offices");
        assertThat(model.getAttribute("hasAllOffices")).isEqualTo(false);
        assertThat(model.getAttribute("hasNoOffices")).isEqualTo(true);
        assertThat(model.getAttribute("shouldShowNoOffice")).isEqualTo(true);

        OfficesForm form = (OfficesForm) model.getAttribute("officesForm");
        assertThat(form.getOffices()).contains("NO_OFFICES");
    }

    @Test
    void grantAccessEditUserOffices_shouldHandleAccessToNoOfficesNotFirmGlobalAdmin() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440007";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));
        user.setUnrestrictedOfficeAccess(false);
        user.setUserProfileStatus(UserProfileStatus.PENDING);
        user.setEntraUser(EntraUserDto.builder()
                .multiFirmUser(false)
                .build());
        UUID office1Id = UUID.randomUUID();
        UUID office2Id = UUID.randomUUID();
        Office office1 = Office.builder().id(office1Id).code("Office 1")
                .address(Office.Address.builder().addressLine1("Address 1").build()).build();
        Office office2 = Office.builder().id(office2Id).code("Office 2")
                .address(Office.Address.builder().addressLine1("Address 2").build()).build();

        List<OfficeDto> userOffices = List.of(); // User has access to all offices
        List<Office> allOffices = List.of(office1, office2);

        FirmDto firmDto = FirmDto.builder().id(UUID.randomUUID()).build();
        final List<FirmDto> userFirms = List.of(firmDto);

        UserProfile userProfile = UserProfile.builder()
                .id(UUID.fromString(userId))
                .appRoles(Set.of(
                        AppRole.builder()
                                .name(GLOBAL_ADMIN.getDescription())
                                .build()))
                .build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(userProfile);

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getUserOfficesByUserId(userId)).thenReturn(userOffices);
        when(firmService.getUserFirmsByUserId(userId)).thenReturn(userFirms);
        when(officeService.getOfficesByFirms(anyList())).thenReturn(allOffices);
        when(appRoleService.getByIds(any())).thenReturn(List.of(AppRoleDto.builder()
                .name("other role")
                .build()));
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("allSelectedRoles", Set.of("other role"));

        // When
        String view = userController.grantAccessEditUserOffices(userId, model, authentication, testSession);

        // Then
        assertThat(view).isEqualTo("grant-access-user-offices");
        assertThat(model.getAttribute("hasAllOffices")).isEqualTo(false);
        assertThat(model.getAttribute("hasNoOffices")).isEqualTo(true);
        assertThat(model.getAttribute("shouldShowNoOffice")).isEqualTo(true);

        OfficesForm form = (OfficesForm) model.getAttribute("officesForm");
        assertThat(form.getOffices()).contains("NO_OFFICES");
    }

    @Test
    void grantAccessEditUserOffices_shouldNoShowNoOfficeOption() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440007";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));
        user.setUnrestrictedOfficeAccess(false);
        user.setUserProfileStatus(UserProfileStatus.PENDING);
        user.setEntraUser(EntraUserDto.builder()
                .multiFirmUser(false)
                .build());
        UUID office1Id = UUID.randomUUID();
        UUID office2Id = UUID.randomUUID();
        Office office1 = Office.builder().id(office1Id).code("Office 1")
                .address(Office.Address.builder().addressLine1("Address 1").build()).build();
        Office office2 = Office.builder().id(office2Id).code("Office 2")
                .address(Office.Address.builder().addressLine1("Address 2").build()).build();

        List<OfficeDto> userOffices = List.of(); // User has access to all offices
        List<Office> allOffices = List.of(office1, office2);

        FirmDto firmDto = FirmDto.builder().id(UUID.randomUUID()).build();
        final List<FirmDto> userFirms = List.of(firmDto);

        UserProfile userProfile = UserProfile.builder()
                .id(UUID.fromString(userId))
                .appRoles(Set.of(
                        AppRole.builder()
                                .name(GLOBAL_ADMIN.getDescription())
                                .build()))
                .build();
        when(loginService.getCurrentProfile(authentication)).thenReturn(userProfile);

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getUserOfficesByUserId(userId)).thenReturn(userOffices);
        when(firmService.getUserFirmsByUserId(userId)).thenReturn(userFirms);
        when(officeService.getOfficesByFirms(anyList())).thenReturn(allOffices);
        when(appRoleService.getByIds(any())).thenReturn(List.of(AppRoleDto.builder()
                .name(FIRM_USER_MANAGER.getDescription())
                .build()));
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("allSelectedRoles", Set.of(FIRM_USER_MANAGER.getDescription()));

        // When
        String view = userController.grantAccessEditUserOffices(userId, model, authentication, testSession);

        // Then
        assertThat(view).isEqualTo("grant-access-user-offices");
        assertThat(model.getAttribute("hasAllOffices")).isEqualTo(false);
        assertThat(model.getAttribute("hasNoOffices")).isEqualTo(true);
        assertThat(model.getAttribute("shouldShowNoOffice")).isEqualTo(false);

        OfficesForm form = (OfficesForm) model.getAttribute("officesForm");
        assertThat(form.getOffices()).contains("NO_OFFICES");
    }

    @Test
    void grantAccessUpdateUserOffices_shouldUpdateOfficesAndRedirectToCheckAnswers() throws IOException {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440008";
        OfficesForm officesForm = new OfficesForm();
        officesForm.setOffices(List.of("office1", "office2"));

        UserProfileDto userProfileDto = new UserProfileDto();
        EntraUserDto entraUser = new EntraUserDto();
        userProfileDto.setEntraUser(entraUser);
        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("test user");

        MockHttpSession testSession = new MockHttpSession();

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(false);

        // When
        String view = userController.grantAccessUpdateUserOffices(userId, officesForm, bindingResult, authentication,
                model, testSession);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/users/grant-access/" + userId + "/check-answers");

        // Verify session cleanup
        assertThat(testSession.getAttribute("grantAccessUserOfficesModel")).isNull();
        assertThat(testSession.getAttribute("grantAccessSelectedApps")).isNull();
        assertThat(testSession.getAttribute("grantAccessUserRoles")).isNull();
        assertThat(testSession.getAttribute("grantAccessUserRolesModel")).isNull();
        assertThat(testSession.getAttribute("grantAccessAllSelectedRoles")).isNull();
    }

    @Test
    void grantAccessUpdateUserOffices_shouldHandleAllOfficesSelection() throws IOException {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440009";
        OfficesForm officesForm = new OfficesForm();
        officesForm.setOffices(List.of("ALL")); // Special "ALL" value

        UserProfileDto userProfileDto = new UserProfileDto();
        EntraUserDto entraUser = new EntraUserDto();
        userProfileDto.setEntraUser(entraUser);
        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("test user");

        MockHttpSession testSession = new MockHttpSession();

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(false);

        // When
        String view = userController.grantAccessUpdateUserOffices(userId, officesForm, bindingResult, authentication,
                model, testSession);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/users/grant-access/" + userId + "/check-answers");

    }

    @Test
    void grantAccessUpdateUserOffices_shouldReturnToFormOnValidationErrors() throws IOException {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440010";
        OfficesForm officesForm = new OfficesForm();
        officesForm.setOffices(null); // Validation error

        Model sessionModel = new ExtendedModelMap();
        OfficeModel office1 = new OfficeModel("Office 1",
                OfficeModel.Address.builder().addressLine1("Address 1").build(), "office1", true);
        sessionModel.addAttribute("user", new UserProfileDto());
        sessionModel.addAttribute("officeData", List.of(office1));

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("grantAccessUserOfficesModel", sessionModel);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);

        // When
        String view = userController.grantAccessUpdateUserOffices(userId, officesForm, bindingResult, authentication,
                model, testSession);

        // Then
        assertThat(view).isEqualTo("grant-access-user-offices");
        assertThat(model.getAttribute("user")).isNotNull();
        assertThat(model.getAttribute("officeData")).isNotNull();
        verify(userService, Mockito.never()).updateUserOffices(anyString(), anyList());
    }

    @Test
    void grantAccessUpdateUserOffices_shouldReturnToOfficeSelectionIfSessionIsEmptyOnValidationErrors()
            throws IOException {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440010";
        OfficesForm officesForm = new OfficesForm();
        officesForm.setOffices(null); // Validation error

        MockHttpSession testSession = new MockHttpSession();

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);

        // When
        String view = userController.grantAccessUpdateUserOffices(userId, officesForm, bindingResult, authentication,
                model, testSession);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/users/grant-access/" + userId + "/offices");
        verify(userService, Mockito.never()).updateUserOffices(anyString(), anyList());
    }

    // ===== CCMS-SPECIFIC TESTS FOR editUserRoles =====

    @Test
    void editUserRoles_shouldDetectCcmsAppByName() {
        // Given
        final String userId = "user123";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"));

        AppDto ccmsApp = new AppDto();
        ccmsApp.setId("app1");
        ccmsApp.setName("CCMS Application"); // Contains "CCMS" in name

        AppRoleDto normalRole1 = new AppRoleDto();
        normalRole1.setId(UUID.randomUUID().toString());
        normalRole1.setRoleIdentifier("XXCMS_UNKNOWN_ROLE");

        AppRoleDto normalRole2 = new AppRoleDto();
        normalRole2.setId(UUID.randomUUID().toString());
        normalRole2.setRoleIdentifier("NORMAL_ROLE_2");

        final List<AppRoleDto> roles = List.of(normalRole1, normalRole2);
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("selectedApps", List.of("app1"));

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getAppByAppId("app1")).thenReturn(Optional.of(ccmsApp));
        when(userService.getAppRolesByAppIdAndUserType(eq("app1"), any(), eq(null))).thenReturn(roles);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().id(UUID.randomUUID()).appRoles(new HashSet<>()).build());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(roles);

        // When
        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String view = userController.editUserRoles(userId, 0, new RolesForm(), null, authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("edit-user-roles");
        assertThat(model.getAttribute("isCcmsApp")).isEqualTo(true);
        // When no CCMS roles exist, should have empty map with all sections initialized
        assertThat(model.getAttribute("ccmsRolesBySection")).isNotNull();
        Map<String, List<AppRoleViewModel>> ccmsRolesBySection = (Map<String, List<AppRoleViewModel>>) model
                .getAttribute("ccmsRolesBySection");
        assertThat(ccmsRolesBySection).containsKeys("Provider", "Chambers", "Advocate", "Other");
        assertThat(ccmsRolesBySection.get("Provider")).isEmpty();
        assertThat(ccmsRolesBySection.get("Chambers")).isEmpty();
        assertThat(ccmsRolesBySection.get("Advocate")).isEmpty();
        assertThat(ccmsRolesBySection.get("Other")).isEmpty();
    }

    @Test
    void editUserRoles_shouldGroupUnknownCcmsRolesIntoOtherSection() {
        // Given
        final String userId = "user123";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"));

        AppDto ccmsApp = new AppDto();
        ccmsApp.setId("app1");
        ccmsApp.setName("CCMS Application");

        AppRoleDto otherRole1 = new AppRoleDto();
        otherRole1.setId(UUID.randomUUID().toString());
        otherRole1.setRoleIdentifier("XXCCMS_UNKNOWN_ROLE");

        AppRoleDto otherRole2 = new AppRoleDto();
        otherRole2.setId(UUID.randomUUID().toString());
        otherRole2.setRoleIdentifier("XXCCMS_ANOTHER_UNKNOWN_ROLE");

        final List<AppRoleDto> roles = List.of(otherRole1, otherRole2);

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("selectedApps", List.of("app1"));

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getAppByAppId("app1")).thenReturn(Optional.of(ccmsApp));
        when(userService.getAppRolesByAppIdAndUserType(eq("app1"), any(), eq(null)))
                .thenReturn(roles);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder()
                        .id(UUID.randomUUID())
                        .appRoles(new HashSet<>())
                        .build());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(roles);

        // When
        String view = userController.editUserRoles(userId, 0, new RolesForm(), null, authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("edit-user-roles");
        assertThat(model.getAttribute("isCcmsApp")).isEqualTo(true);

        @SuppressWarnings("unchecked")
        Map<String, List<AppRoleViewModel>> ccmsRolesBySection =
                (Map<String, List<AppRoleViewModel>>) model.getAttribute("ccmsRolesBySection");

        assertThat(ccmsRolesBySection.get("Provider")).isEmpty();
        assertThat(ccmsRolesBySection.get("Chambers")).isEmpty();
        assertThat(ccmsRolesBySection.get("Advocate")).isEmpty();
        assertThat(ccmsRolesBySection.get("Other")).hasSize(2);

        @SuppressWarnings("unchecked")
        Map<String, Boolean> displayFlags =
                (Map<String, Boolean>) model.getAttribute("ccmsRoleDisplayFlags");

        assertThat(displayFlags.get("Provider")).isFalse();
        assertThat(displayFlags.get("Chambers")).isFalse();
        assertThat(displayFlags.get("Advocate")).isFalse();
        assertThat(displayFlags.get("Other")).isTrue();
    }

    @Test
    void editUserRoles_shouldDetectCcmsAppByRoleCodes() {
        // Given
        final String userId = "user123";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"));

        AppDto regularApp = new AppDto();
        regularApp.setId("app1");
        regularApp.setName("Regular Application"); // Doesn't contain "CCMS"

        AppRoleDto ccmsRole1 = new AppRoleDto();
        ccmsRole1.setId(UUID.randomUUID().toString());
        ccmsRole1.setRoleIdentifier("XXCCMS_FIRM_ADMIN_1"); // CCMS role identifier

        AppRoleDto ccmsRole2 = new AppRoleDto();
        ccmsRole2.setId(UUID.randomUUID().toString());
        ccmsRole2.setRoleIdentifier("XXCCMS_FIRM_ADMIN_2"); // CCMS role identifier

        AppRoleViewModel ccmsRoleViewModel1 = new AppRoleViewModel();
        ccmsRoleViewModel1.setRoleIdentifier(ccmsRole1.getRoleIdentifier());
        ccmsRoleViewModel1.setId(ccmsRole1.getId());

        AppRoleViewModel ccmsRoleViewModel2 = new AppRoleViewModel();
        ccmsRoleViewModel2.setRoleIdentifier(ccmsRole2.getRoleIdentifier());
        ccmsRoleViewModel2.setId(ccmsRole2.getId());

        final List<AppRoleDto> roles = List.of(ccmsRole1, ccmsRole2);
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("selectedApps", List.of("app1"));

        when(accessControlService.canAssignAppRoles(anyString())).thenReturn(true);
        when(accessControlService.canRemoveAppRoles(anyString())).thenReturn(true);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getAppByAppId("app1")).thenReturn(Optional.of(regularApp));
        when(userService.getAppRolesByAppIdAndUserType(eq("app1"), any(), eq(null))).thenReturn(roles);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(roles);

        // When
        String view = userController.editUserRoles(userId, 0, new RolesForm(), null, authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("edit-user-roles");
        assertThat(model.getAttribute("isCcmsApp")).isEqualTo(true);
        @SuppressWarnings("unchecked")
        Map<String, List<AppRoleViewModel>> ccmsRolesBySection = (Map<String, List<AppRoleViewModel>>) model
                .getAttribute("ccmsRolesBySection");
        Map<String, Boolean> ccmsRolesBySectionFlags = (Map<String, Boolean>) model
                .getAttribute("ccmsRoleDisplayFlags");
        assertThat(ccmsRolesBySection).isNotNull();
        assertThat(ccmsRolesBySection.get("Provider")).containsExactlyInAnyOrder(ccmsRoleViewModel1,
                ccmsRoleViewModel2);
        assertThat(ccmsRolesBySectionFlags).isNotNull();
        assertThat(ccmsRolesBySectionFlags.get("Provider")).isTrue();
        assertThat(ccmsRolesBySectionFlags.get("Chambers")).isFalse();
        assertThat(ccmsRolesBySectionFlags.get("Advocate")).isFalse();
        assertThat(ccmsRolesBySectionFlags.get("Other")).isFalse();
    }

    @Test
    void editUserRoles_shouldOrganizeCcmsRolesBySection() {
        // Given
        final String userId = "user123";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"));

        AppDto ccmsApp = new AppDto();
        ccmsApp.setId("app1");
        ccmsApp.setName("CCMS App");

        // Create roles for different CCMS sections
        AppRoleDto providerRole = new AppRoleDto();
        providerRole.setId(UUID.randomUUID().toString());
        providerRole.setRoleIdentifier("XXCCMS_FIRM_ADMIN");
        providerRole.setApp(ccmsApp);

        AppRoleViewModel providerRoleViewModel = new AppRoleViewModel();
        providerRoleViewModel.setRoleIdentifier(providerRole.getRoleIdentifier());
        providerRoleViewModel.setId(providerRole.getId());
        providerRoleViewModel.setAppName(ccmsApp.getName());

        AppRoleDto chambersRole = new AppRoleDto();
        chambersRole.setId(UUID.randomUUID().toString());
        chambersRole.setRoleIdentifier("XXCCMS_CHAMBERS_ADMIN");
        chambersRole.setApp(ccmsApp);

        AppRoleViewModel chambersRoleViewModel = new AppRoleViewModel();
        chambersRoleViewModel.setRoleIdentifier(chambersRole.getRoleIdentifier());
        chambersRoleViewModel.setId(chambersRole.getId());
        chambersRoleViewModel.setAppName(ccmsApp.getName());

        AppRoleDto advocateRole = new AppRoleDto();
        advocateRole.setId(UUID.randomUUID().toString());
        advocateRole.setRoleIdentifier("XXCCMS_ADVOCATE");
        advocateRole.setApp(ccmsApp);

        AppRoleViewModel advocateRoleViewModel = new AppRoleViewModel();
        advocateRoleViewModel.setRoleIdentifier(advocateRole.getRoleIdentifier());
        advocateRoleViewModel.setId(advocateRole.getId());
        advocateRoleViewModel.setAppName(ccmsApp.getName());

        AppRoleDto otherRole = new AppRoleDto();
        otherRole.setId(UUID.randomUUID().toString());
        otherRole.setRoleIdentifier("XXCCMS_UNKNOWN_TYPE");
        otherRole.setApp(ccmsApp);

        AppRoleViewModel otherRoleViewModel = new AppRoleViewModel();
        otherRoleViewModel.setRoleIdentifier(otherRole.getRoleIdentifier());
        otherRoleViewModel.setId(otherRole.getId());
        otherRoleViewModel.setAppName(ccmsApp.getName());

        final List<AppRoleDto> roles = List.of(providerRole, chambersRole, advocateRole, otherRole);
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("selectedApps", List.of("app1"));

        when(accessControlService.canAssignAppRoles(anyString())).thenReturn(true);
        when(accessControlService.canRemoveAppRoles(anyString())).thenReturn(true);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getAppByAppId("app1")).thenReturn(Optional.of(ccmsApp));
        when(userService.getAppRolesByAppIdAndUserType(eq("app1"), any(), eq(null))).thenReturn(roles);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(roles);

        // When
        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String view = userController.editUserRoles(userId, 0, new RolesForm(), null, authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("edit-user-roles");
        assertThat(model.getAttribute("isCcmsApp")).isEqualTo(true);

        @SuppressWarnings("unchecked")
        Map<String, List<AppRoleViewModel>> ccmsRolesBySection = (Map<String, List<AppRoleViewModel>>) model
                .getAttribute("ccmsRolesBySection");
        assertThat(ccmsRolesBySection).isNotNull();
        assertThat(ccmsRolesBySection.get("Provider")).containsExactly(providerRoleViewModel);
        assertThat(ccmsRolesBySection.get("Chambers")).containsExactly(chambersRoleViewModel);
        assertThat(ccmsRolesBySection.get("Advocate")).containsExactly(advocateRoleViewModel);
        assertThat(ccmsRolesBySection.get("Other")).containsExactly(otherRoleViewModel);
    }

    @Test
    void editUserRoles_shouldDetectCcmsForRegularApp() {
        // Given
        final String userId = "user123";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"));

        AppDto regularApp = new AppDto();
        regularApp.setId("app1");
        regularApp.setName("Regular Application");

        AppRoleDto regularRole1 = new AppRoleDto();
        regularRole1.setId(UUID.randomUUID().toString());
        regularRole1.setRoleIdentifier("REGULAR_ROLE1");

        AppRoleDto regularRole2 = new AppRoleDto();
        regularRole2.setId(UUID.randomUUID().toString());
        regularRole2.setRoleIdentifier("REGULAR_ROLE2");

        final List<AppRoleDto> roles = List.of(regularRole1, regularRole2);
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("selectedApps", List.of("app1"));

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getAppByAppId("app1")).thenReturn(Optional.of(regularApp));
        when(userService.getAppRolesByAppIdAndUserType(eq("app1"), any(), eq(null))).thenReturn(roles);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(roles);

        // When
        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String view = userController.editUserRoles(userId, 0, new RolesForm(), null, authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("edit-user-roles");
        assertThat(model.getAttribute("isCcmsApp")).isEqualTo(false);
    }

    @Test
    void editUserRoles_shouldDetectCcmsForRegularAppWithCcmsInName() {
        // Given
        final String userId = "user123";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"));

        AppDto regularApp = new AppDto();
        regularApp.setId("app1");
        regularApp.setName("CCMS case transfer requests");

        AppRoleDto regularRole1 = new AppRoleDto();
        regularRole1.setId(UUID.randomUUID().toString());
        regularRole1.setRoleIdentifier("REQUESTS TO TRANSFER CCMS CASES_VIEWER_EXTERN_1");

        AppRoleDto regularRole2 = new AppRoleDto();
        regularRole2.setId(UUID.randomUUID().toString());
        regularRole2.setRoleIdentifier("REQUESTS TO TRANSFER CCMS CASES_VIEWER_EXTERN_2");

        final List<AppRoleDto> roles = List.of(regularRole1, regularRole2);
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("selectedApps", List.of("app1"));

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getAppByAppId("app1")).thenReturn(Optional.of(regularApp));
        when(userService.getAppRolesByAppIdAndUserType(eq("app1"), any(), eq(null))).thenReturn(roles);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(roles);

        // When
        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String view = userController.editUserRoles(userId, 0, new RolesForm(), null, authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("edit-user-roles");
        assertThat(model.getAttribute("isCcmsApp")).isEqualTo(false);
    }

    @Test
    void editUserRoles_shouldHandleMixedCcmsAndRegularRoles() {
        // Given
        final String userId = "user123";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"));

        AppDto mixedApp = new AppDto();
        mixedApp.setId("app1");
        mixedApp.setName("Mixed App");

        AppRoleDto ccmsRole = new AppRoleDto();
        ccmsRole.setId(UUID.randomUUID().toString());
        ccmsRole.setRoleIdentifier("XXCCMS_FIRM_ADMIN");

        AppRoleViewModel ccmsRoleViewModel = new AppRoleViewModel();
        ccmsRoleViewModel.setId(ccmsRole.getId());
        ccmsRoleViewModel.setRoleIdentifier(ccmsRole.getRoleIdentifier());

        AppRoleDto regularRole = new AppRoleDto();
        regularRole.setId(UUID.randomUUID().toString());
        regularRole.setRoleIdentifier("REGULAR_ROLE");

        AppRoleViewModel roleViewModel = new AppRoleViewModel();
        roleViewModel.setId(regularRole.getId());
        roleViewModel.setRoleIdentifier(regularRole.getRoleIdentifier());

        final List<AppRoleDto> roles = List.of(ccmsRole, regularRole);
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("selectedApps", List.of("app1"));

        when(accessControlService.canAssignAppRoles(anyString())).thenReturn(true);
        when(accessControlService.canRemoveAppRoles(anyString())).thenReturn(true);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getAppByAppId("app1")).thenReturn(Optional.of(mixedApp));
        when(userService.getAppRolesByAppIdAndUserType(eq("app1"), any(), eq(null))).thenReturn(roles);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(roles);

        // When
        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String view = userController.editUserRoles(userId, 0, new RolesForm(), null, authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("edit-user-roles");
        assertThat(model.getAttribute("isCcmsApp")).isEqualTo(true);

        @SuppressWarnings("unchecked")
        Map<String, List<AppRoleViewModel>> ccmsRolesBySection = (Map<String, List<AppRoleViewModel>>) model
                .getAttribute("ccmsRolesBySection");
        assertThat(ccmsRolesBySection).isNotNull();
        assertThat(ccmsRolesBySection.get("Provider")).containsExactly(ccmsRoleViewModel);
        // Regular role should not appear in CCMS sections
        assertThat(
                ccmsRolesBySection.values()
                        .stream()
                        .flatMap(List::stream)
                        .collect(Collectors.toList()))
                .contains(ccmsRoleViewModel)
                .doesNotContain(roleViewModel);
        Map<String, Boolean> ccmsRolesBySectionFlags = (Map<String, Boolean>) model
                .getAttribute("ccmsRoleDisplayFlags");
        assertThat(ccmsRolesBySection).isNotNull();
        assertThat(ccmsRolesBySectionFlags.get("Provider")).isTrue();
        assertThat(ccmsRolesBySectionFlags.get("Chambers")).isFalse();
        assertThat(ccmsRolesBySectionFlags.get("Advocate")).isFalse();
        assertThat(ccmsRolesBySectionFlags.get("Other")).isFalse();
    }

    // ===== CCMS-SPECIFIC TESTS FOR grantAccessEditUserRoles =====

    @Test
    void grantAccessEditUserRoles_shouldDetectCcmsAppByName() {
        // Given
        final String userId = "user123";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"));

        AppDto ccmsApp = new AppDto();
        ccmsApp.setId("app1");
        ccmsApp.setName("CCMS Application");

        AppRoleDto normalRole1 = new AppRoleDto();
        normalRole1.setId(UUID.randomUUID().toString());
        normalRole1.setRoleIdentifier("NORMAL_ROLE1");

        AppRoleDto normalRole2 = new AppRoleDto();
        normalRole2.setId(UUID.randomUUID().toString());
        normalRole2.setRoleIdentifier("NORMAL_ROLE2");

        final List<AppRoleDto> roles = List.of(normalRole1, normalRole2);
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("grantAccessSelectedApps", List.of("app1"));

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getAppByAppId("app1")).thenReturn(Optional.of(ccmsApp));
        when(userService.getAppRolesByAppIdAndUserType(eq("app1"), any(), eq(null))).thenReturn(roles);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(roles);

        // When
        String view = userController.grantAccessEditUserRoles(userId, 0, new RolesForm(), authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("grant-access-user-roles");
        assertThat(model.getAttribute("isCcmsApp")).isEqualTo(true);
        // When no CCMS roles exist, should have empty map with all sections initialized
        assertThat(model.getAttribute("ccmsRolesBySection")).isNotNull();
        Map<String, List<AppRoleViewModel>> ccmsRolesBySection = (Map<String, List<AppRoleViewModel>>) model
                .getAttribute("ccmsRolesBySection");
        assertThat(ccmsRolesBySection).containsKeys("Provider", "Chambers", "Advocate", "Other");
        assertThat(ccmsRolesBySection.get("Provider")).isEmpty();
        assertThat(ccmsRolesBySection.get("Chambers")).isEmpty();
        assertThat(ccmsRolesBySection.get("Advocate")).isEmpty();
        assertThat(ccmsRolesBySection.get("Other")).isEmpty();
    }

    @Test
    void grantAccessEditUserRoles_shouldDetectCcmsAppByRoleCodes() {
        // Given
        final String userId = "user123";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"));

        AppDto regularApp = new AppDto();
        regularApp.setId("app1");
        regularApp.setName("Regular Application");

        AppRoleDto ccmsRole1 = new AppRoleDto();
        ccmsRole1.setId(UUID.randomUUID().toString());
        ccmsRole1.setRoleIdentifier("XXCCMS_OFFICE_ADMIN_1");

        AppRoleDto ccmsRole2 = new AppRoleDto();
        ccmsRole2.setId(UUID.randomUUID().toString());
        ccmsRole2.setRoleIdentifier("XXCCMS_OFFICE_ADMIN_2");

        AppRoleViewModel ccmsRoleViewModel1 = new AppRoleViewModel();
        ccmsRoleViewModel1.setRoleIdentifier(ccmsRole1.getRoleIdentifier());
        ccmsRoleViewModel1.setId(ccmsRole1.getId());

        AppRoleViewModel ccmsRoleViewModel2 = new AppRoleViewModel();
        ccmsRoleViewModel2.setRoleIdentifier(ccmsRole2.getRoleIdentifier());
        ccmsRoleViewModel2.setId(ccmsRole2.getId());

        final List<AppRoleDto> roles = List.of(ccmsRole1, ccmsRole2);
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("grantAccessSelectedApps", List.of("app1"));

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getAppByAppId("app1")).thenReturn(Optional.of(regularApp));
        when(userService.getAppRolesByAppIdAndUserType(eq("app1"), any(), eq(null))).thenReturn(roles);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(roles);

        // When
        String view = userController.grantAccessEditUserRoles(userId, 0, new RolesForm(), authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("grant-access-user-roles");
        assertThat(model.getAttribute("isCcmsApp")).isEqualTo(true);
        @SuppressWarnings("unchecked")
        Map<String, List<AppRoleViewModel>> ccmsRolesBySection = (Map<String, List<AppRoleViewModel>>) model
                .getAttribute("ccmsRolesBySection");
        Map<String, Boolean> ccmsRolesBySectionFlags = (Map<String, Boolean>) model
                .getAttribute("ccmsRoleDisplayFlags");
        assertThat(ccmsRolesBySection).isNotNull();
        assertThat(ccmsRolesBySection.get("Provider")).containsExactlyInAnyOrder(ccmsRoleViewModel1,
                ccmsRoleViewModel2);
        assertThat(ccmsRolesBySectionFlags).isNotNull();
        assertThat(ccmsRolesBySectionFlags.get("Provider")).isTrue();
        assertThat(ccmsRolesBySectionFlags.get("Chambers")).isFalse();
        assertThat(ccmsRolesBySectionFlags.get("Advocate")).isFalse();
        assertThat(ccmsRolesBySectionFlags.get("Other")).isFalse();
    }

    @Test
    void grantAccessEditUserRoles_shouldOrganizeCcmsRolesBySection() {
        // Given
        final String userId = "user123";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"));

        AppDto ccmsApp = new AppDto();
        ccmsApp.setId("app1");
        ccmsApp.setName("CCMS Grant Access App");

        // Create comprehensive CCMS roles for testing organization
        AppRoleDto firmRole = new AppRoleDto();
        firmRole.setId(UUID.randomUUID().toString());
        firmRole.setRoleIdentifier("XXCCMS_FIRM_USER");
        firmRole.setApp(ccmsApp);

        AppRoleViewModel firmRoleViewModel = new AppRoleViewModel();
        firmRoleViewModel.setRoleIdentifier(firmRole.getRoleIdentifier());
        firmRoleViewModel.setId(firmRole.getId());
        firmRoleViewModel.setAppName(ccmsApp.getName());

        AppRoleDto officeRole = new AppRoleDto();
        officeRole.setId(UUID.randomUUID().toString());
        officeRole.setRoleIdentifier("XXCCMS_OFFICE_MANAGER");
        officeRole.setApp(ccmsApp);

        AppRoleViewModel officeRoleViewModel = new AppRoleViewModel();
        officeRoleViewModel.setRoleIdentifier(officeRole.getRoleIdentifier());
        officeRoleViewModel.setId(officeRole.getId());
        officeRoleViewModel.setAppName(ccmsApp.getName());

        AppRoleDto crossOfficeRole = new AppRoleDto();
        crossOfficeRole.setId(UUID.randomUUID().toString());
        crossOfficeRole.setRoleIdentifier("XXCCMS_CROSS_OFFICE");
        crossOfficeRole.setApp(ccmsApp);

        AppRoleViewModel crossOfficeRoleViewModel = new AppRoleViewModel();
        crossOfficeRoleViewModel.setRoleIdentifier(crossOfficeRole.getRoleIdentifier());
        crossOfficeRoleViewModel.setId(crossOfficeRole.getId());
        crossOfficeRoleViewModel.setAppName(ccmsApp.getName());

        AppRoleDto chambersRole = new AppRoleDto();
        chambersRole.setId(UUID.randomUUID().toString());
        chambersRole.setRoleIdentifier("XXCCMS_CHAMBERS_USER");
        chambersRole.setApp(ccmsApp);

        AppRoleViewModel chambersRoleViewModel = new AppRoleViewModel();
        chambersRoleViewModel.setRoleIdentifier(chambersRole.getRoleIdentifier());
        chambersRoleViewModel.setId(chambersRole.getId());
        chambersRoleViewModel.setAppName(ccmsApp.getName());

        AppRoleDto counselRole = new AppRoleDto();
        counselRole.setId(UUID.randomUUID().toString());
        counselRole.setRoleIdentifier("XXCCMS_COUNSEL");
        counselRole.setApp(ccmsApp);

        AppRoleViewModel counselRoleViewModel = new AppRoleViewModel();
        counselRoleViewModel.setRoleIdentifier(counselRole.getRoleIdentifier());
        counselRoleViewModel.setId(counselRole.getId());
        counselRoleViewModel.setAppName(ccmsApp.getName());

        AppRoleDto advocateRole = new AppRoleDto();
        advocateRole.setId(UUID.randomUUID().toString());
        advocateRole.setRoleIdentifier("XXCCMS_ADVOCATE");
        advocateRole.setApp(ccmsApp);

        AppRoleViewModel advocateRoleViewModel = new AppRoleViewModel();
        advocateRoleViewModel.setRoleIdentifier(advocateRole.getRoleIdentifier());
        advocateRoleViewModel.setId(advocateRole.getId());
        advocateRoleViewModel.setAppName(ccmsApp.getName());

        final List<AppRoleDto> roles = List.of(firmRole, officeRole, crossOfficeRole, chambersRole, counselRole,
                advocateRole);
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("grantAccessSelectedApps", List.of("app1"));

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getAppByAppId("app1")).thenReturn(Optional.of(ccmsApp));
        when(userService.getAppRolesByAppIdAndUserType(eq("app1"), any(), eq(null))).thenReturn(roles);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(roles);

        // When
        String view = userController.grantAccessEditUserRoles(userId, 0, new RolesForm(), authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("grant-access-user-roles");
        assertThat(model.getAttribute("isCcmsApp")).isEqualTo(true);

        @SuppressWarnings("unchecked")
        Map<String, List<AppRoleViewModel>> ccmsRolesBySection = (Map<String, List<AppRoleViewModel>>) model
                .getAttribute("ccmsRolesBySection");
        assertThat(ccmsRolesBySection).isNotNull();

        // Verify Provider section contains firm, office, and cross office roles
        assertThat(ccmsRolesBySection.get("Provider")).containsExactlyInAnyOrder(firmRoleViewModel, officeRoleViewModel,
                crossOfficeRoleViewModel);

        // Verify Chambers section contains chambers and counsel roles
        assertThat(ccmsRolesBySection.get("Chambers")).containsExactlyInAnyOrder(chambersRoleViewModel,
                counselRoleViewModel);

        // Verify Advocate section contains advocate role
        assertThat(ccmsRolesBySection.get("Advocate")).containsExactly(advocateRoleViewModel);
    }

    @Test
    void grantAccessEditUserRoles_shouldDetectCcmsForRegularApp() {
        // Given
        final String userId = "user123";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"));

        AppDto regularApp = new AppDto();
        regularApp.setId("app1");
        regularApp.setName("Regular Grant Access App");

        AppRoleDto regularRole1 = new AppRoleDto();
        regularRole1.setId(UUID.randomUUID().toString());
        regularRole1.setRoleIdentifier("REGULAR_ROLE1");

        AppRoleDto regularRole2 = new AppRoleDto();
        regularRole2.setId(UUID.randomUUID().toString());
        regularRole2.setRoleIdentifier("REGULAR_ROLE2");

        final List<AppRoleDto> roles = List.of(regularRole1, regularRole2);
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("grantAccessSelectedApps", List.of("app1"));

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getAppByAppId("app1")).thenReturn(Optional.of(regularApp));
        when(userService.getAppRolesByAppIdAndUserType(eq("app1"), any(), eq(null))).thenReturn(roles);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(roles);

        // When
        String view = userController.grantAccessEditUserRoles(userId, 0, new RolesForm(), authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("grant-access-user-roles");
        assertThat(model.getAttribute("isCcmsApp")).isEqualTo(false);
    }

    @Test
    void grantAccessEditUserRoles_shouldFilterRolesInMainRolesAttribute() {
        // Given
        final String userId = UUID.randomUUID().toString();
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString(userId));
        user.setUserType(UserType.EXTERNAL);

        AppDto ccmsApp = new AppDto();
        ccmsApp.setId(UUID.randomUUID().toString());
        ccmsApp.setName("Apply for civil legal aid using CCMS");

        // Create roles - mix of CCMS and non-CCMS roles
        List<AppRoleDto> roles = List.of(
                createAppRoleDto(UUID.randomUUID().toString(), "CCMS Role 1", "XXCCMS_FIRM_ADMIN"), // CCMS role
                createAppRoleDto(UUID.randomUUID().toString(), "Non-CCMS Role", null), // Non-CCMS role
                createAppRoleDto(UUID.randomUUID().toString(), "CCMS Role 2", "XXCCMS_ADVOCATE") // CCMS role
        );

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("grantAccessSelectedApps", List.of(ccmsApp.getId()));

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getAppRolesByAppIdAndUserType(ccmsApp.getId(), UserType.EXTERNAL, null)).thenReturn(roles);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        when(userService.getAppByAppId(ccmsApp.getId())).thenReturn(Optional.of(ccmsApp));
        when(loginService.getCurrentProfile(authentication)).thenReturn(createUserProfile());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(roles);
        when(accessControlService.canAssignExternalAppRoles(userId)).thenReturn(true);

        // When
        String view = userController.grantAccessEditUserRoles(userId, 0, new RolesForm(), authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("grant-access-user-roles");
        assertThat(model.getAttribute("isCcmsApp")).isEqualTo(true);

        @SuppressWarnings("unchecked")
        List<AppRoleViewModel> rolesInModel = (List<AppRoleViewModel>) model.getAttribute("roles");
        assertThat(rolesInModel).hasSize(2);
        assertThat(rolesInModel.stream().map(AppRoleViewModel::getName))
                .containsExactlyInAnyOrder("CCMS Role 1", "CCMS Role 2");

        Model sessionModel = (Model) testSession.getAttribute("grantAccessUserRolesModel");
        @SuppressWarnings("unchecked")
        List<AppRoleViewModel> sessionRoles = (List<AppRoleViewModel>) sessionModel.getAttribute("roles");
        assertThat(sessionRoles).hasSize(2);
        assertThat(sessionRoles.stream().map(AppRoleViewModel::getName))
                .containsExactlyInAnyOrder("CCMS Role 1", "CCMS Role 2");
    }

    @Test
    void grantAccessEditUserRoles_shouldUseSessionModelAppIndex() {
        // Given
        final String userId = "user123";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"));

        AppDto ccmsApp = new AppDto();
        ccmsApp.setId("app2");
        ccmsApp.setName("CCMS App 2");

        AppRoleDto ccmsRole1 = new AppRoleDto();
        ccmsRole1.setId(UUID.randomUUID().toString());
        ccmsRole1.setRoleIdentifier("XXCCMS_CASE_MANAGER_1");

        AppRoleDto ccmsRole2 = new AppRoleDto();
        ccmsRole2.setId(UUID.randomUUID().toString());
        ccmsRole2.setRoleIdentifier("XXCCMS_CASE_MANAGER_2");

        AppRoleViewModel ccmsRoleViewModel1 = new AppRoleViewModel();
        ccmsRoleViewModel1.setRoleIdentifier(ccmsRole1.getRoleIdentifier());
        ccmsRoleViewModel1.setId(ccmsRole1.getId());

        AppRoleViewModel ccmsRoleViewModel2 = new AppRoleViewModel();
        ccmsRoleViewModel2.setRoleIdentifier(ccmsRole2.getRoleIdentifier());
        ccmsRoleViewModel2.setId(ccmsRole2.getId());

        final List<AppRoleDto> roles = List.of(ccmsRole1, ccmsRole2);
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("grantAccessSelectedApps", List.of("app1", "app2"));

        // Session model with app index 1 (second app)
        Model sessionModel = new ExtendedModelMap();
        sessionModel.addAttribute("grantAccessSelectedAppIndex", 1);
        testSession.setAttribute("grantAccessUserRolesModel", sessionModel);

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(userService.getAppByAppId("app2")).thenReturn(Optional.of(ccmsApp));
        when(userService.getAppRolesByAppIdAndUserType(eq("app2"), any(), eq(null))).thenReturn(roles);
        when(userService.getUserAppRolesByUserId(userId)).thenReturn(List.of());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.filterRoles(any(), any())).thenReturn(roles);

        // When
        String view = userController.grantAccessEditUserRoles(userId, 1, new RolesForm(), authentication, model,
                testSession, redirectAttributes);

        // Then
        assertThat(view).isEqualTo("grant-access-user-roles");
        assertThat(model.getAttribute("grantAccessSelectedAppIndex")).isEqualTo(1);
        assertThat(model.getAttribute("grantAccessCurrentApp")).isEqualTo(ccmsApp);
        assertThat(model.getAttribute("isCcmsApp")).isEqualTo(true);

        @SuppressWarnings("unchecked")
        Map<String, List<AppRoleViewModel>> ccmsRolesBySection = (Map<String, List<AppRoleViewModel>>) model
                .getAttribute("ccmsRolesBySection");
        Map<String, Boolean> ccmsRolesBySectionFlags = (Map<String, Boolean>) model
                .getAttribute("ccmsRoleDisplayFlags");
        assertThat(ccmsRolesBySection).isNotNull();
        assertThat(ccmsRolesBySection.get("Provider")).containsExactlyInAnyOrder(ccmsRoleViewModel1,
                ccmsRoleViewModel2);
        assertThat(ccmsRolesBySectionFlags).isNotNull();
        assertThat(ccmsRolesBySectionFlags.get("Provider")).isTrue();
        assertThat(ccmsRolesBySectionFlags.get("Chambers")).isFalse();
        assertThat(ccmsRolesBySectionFlags.get("Advocate")).isFalse();
        assertThat(ccmsRolesBySectionFlags.get("Other")).isFalse();
    }

    @Test
    void grantAccessCheckAnswers_shouldPopulateModelAndReturnViewForExternalUser() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440011";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));
        user.setUserType(UserType.EXTERNAL);

        AppRoleDto appRole = new AppRoleDto();
        appRole.setId("role1");
        appRole.setName("Role 1");

        AppDto app = new AppDto();
        app.setId("app1");
        app.setName("Test App");
        app.setAppType(AppType.LAA);
        appRole.setApp(app);

        List<AppRoleDto> userAppRoles = List.of(appRole);

        Office office = Office.builder().id(UUID.randomUUID()).code("Office 1").build();
        OfficeDto officeDto = OfficeDto.builder().id(office.getId()).code(office.getCode()).build();
        List<OfficeDto> userOffices = List.of(officeDto);

        Set<String> selectedRoles = userAppRoles.stream()
                .map(AppRoleDto::getId)
                .collect(Collectors.toSet());
        List<String> selectedOffices = userOffices.stream()
                .map(map -> map.getId().toString())
                .collect(Collectors.toList());

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("allSelectedRoles", selectedRoles);
        testSession.setAttribute("selectedOffices", selectedOffices);

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(appRoleService.getByIds(selectedRoles)).thenReturn(userAppRoles);
        when(officeService.getOfficesByIds(selectedOffices)).thenReturn(userOffices);
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.canUserAssignRolesForApp(any(), any())).thenReturn(true);

        // When
        String view = userController.grantAccessCheckAnswers(userId, null, model, testSession, authentication);

        // Then
        assertThat(view).isEqualTo("grant-access-check-answers");
        assertThat(model.getAttribute("user")).isEqualTo(user);
        assertThat(model.getAttribute("userAppRoles")).isEqualTo(userAppRoles);
        assertThat(model.getAttribute("officesByCity")).isNotNull();
        assertThat(((Map<String, List<OfficeDto>>) model.getAttribute("officesByCity")).values())
                .containsExactly(userOffices);
        assertThat(model.getAttribute("externalUser")).isEqualTo(true);
    }

    @Test
    void grantAccessCheckAnswers_shouldShowAppsAndRolesInOrder() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440011";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));
        user.setUserType(UserType.EXTERNAL);

        AppDto app1 = AppDto.builder().name("app-one").ordinal(2).appType(AppType.LAA).build();
        AppDto app2 = AppDto.builder().name("app-two").ordinal(1).appType(AppType.LAA).build();
        AppDto app3 = AppDto.builder().name("app-three").ordinal(3).appType(AppType.LAA).build();

        AppRoleDto a1r1 = AppRoleDto.builder().name("a1r1").app(app1).ordinal(3).build();
        AppRoleDto a1r2 = AppRoleDto.builder().name("a1r2").app(app1).ordinal(4).build();
        AppRoleDto a1r3 = AppRoleDto.builder().name("a1r3").app(app1).ordinal(1).build();
        AppRoleDto a1r4 = AppRoleDto.builder().name("a1r4").app(app1).ordinal(2).build();
        AppRoleDto a2r1 = AppRoleDto.builder().name("a2r1").app(app2).ordinal(2).build();
        AppRoleDto a2r2 = AppRoleDto.builder().name("a2r2").app(app2).ordinal(3).build();
        AppRoleDto a2r3 = AppRoleDto.builder().name("a2r3").app(app2).ordinal(1).build();
        AppRoleDto a3r1 = AppRoleDto.builder().name("a3r1").app(app3).ordinal(1).build();
        AppRoleDto a3r2 = AppRoleDto.builder().name("a3r2").app(app3).ordinal(2).build();

        List<AppRoleDto> userAppRoles = List.of(a1r1, a1r2, a1r3, a1r4, a2r1, a2r2, a2r3, a3r1, a3r2);

        Office office = Office.builder().id(UUID.randomUUID()).code("Office 1").build();
        OfficeDto officeDto = OfficeDto.builder().id(office.getId()).code(office.getCode()).build();
        List<OfficeDto> userOffices = List.of(officeDto);

        Set<String> selectedRoles = userAppRoles.stream()
                .map(AppRoleDto::getId)
                .collect(Collectors.toSet());
        List<String> selectedOffices = userOffices.stream()
                .map(map -> map.getId().toString())
                .collect(Collectors.toList());

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("allSelectedRoles", selectedRoles);
        testSession.setAttribute("selectedOffices", selectedOffices);

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(appRoleService.getByIds(selectedRoles)).thenReturn(userAppRoles);

        when(officeService.getOfficesByIds(selectedOffices)).thenReturn(userOffices);
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.canUserAssignRolesForApp(any(), any())).thenReturn(true);

        // When
        String view = userController.grantAccessCheckAnswers(userId, null, model, testSession, authentication);

        // Then
        assertThat(view).isEqualTo("grant-access-check-answers");
        assertThat(model.getAttribute("user")).isEqualTo(user);
        Map<String, List<AppRoleDto>> userRoles = (Map<String, List<AppRoleDto>>) model.getAttribute("groupedAppRoles");
        System.out.println(userRoles);
        assertThat(
                userRoles.entrySet().stream()
                        .flatMap(entry -> entry.getValue().stream()
                                .map(role -> entry.getKey() + " : " + role.getName()))
                        .collect(Collectors.toList()))
                .containsExactly("app-two : a2r3",
                        "app-two : a2r1",
                        "app-two : a2r2",
                        "app-one : a1r3",
                        "app-one : a1r4",
                        "app-one : a1r1",
                        "app-one : a1r2",
                        "app-three : a3r1",
                        "app-three : a3r2");
    }

    @Test
    void grantAccessCheckAnswers_shouldSelectAllOffice() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440011";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));
        user.setUserType(UserType.EXTERNAL);

        AppDto app1 = AppDto.builder().name("app-one").ordinal(2).appType(AppType.LAA).build();
        AppDto app2 = AppDto.builder().name("app-two").ordinal(1).appType(AppType.LAA).build();
        AppDto app3 = AppDto.builder().name("app-three").ordinal(3).appType(AppType.LAA).build();

        AppRoleDto a1r1 = AppRoleDto.builder().name("a1r1").app(app1).ordinal(3).build();
        AppRoleDto a1r2 = AppRoleDto.builder().name("a1r2").app(app1).ordinal(4).build();
        AppRoleDto a1r3 = AppRoleDto.builder().name("a1r3").app(app1).ordinal(1).build();
        AppRoleDto a1r4 = AppRoleDto.builder().name("a1r4").app(app1).ordinal(2).build();
        AppRoleDto a2r1 = AppRoleDto.builder().name("a2r1").app(app2).ordinal(2).build();
        AppRoleDto a2r2 = AppRoleDto.builder().name("a2r2").app(app2).ordinal(3).build();
        AppRoleDto a2r3 = AppRoleDto.builder().name("a2r3").app(app2).ordinal(1).build();
        AppRoleDto a3r1 = AppRoleDto.builder().name("a3r1").app(app3).ordinal(1).build();
        AppRoleDto a3r2 = AppRoleDto.builder().name("a3r2").app(app3).ordinal(2).build();

        Office office = Office.builder().id(UUID.randomUUID()).code("Office 1").build();
        OfficeDto officeDto = OfficeDto.builder().id(office.getId()).code(office.getCode()).build();
        List<OfficeDto> userOffices = List.of(officeDto);

        Set<String> selectedRoles = Set.of("ALL");
        List<String> selectedOffices = userOffices.stream()
                .map(map -> map.getId().toString())
                .collect(Collectors.toList());

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("allSelectedRoles", selectedRoles);
        testSession.setAttribute("selectedOffices", selectedOffices);
        List<AppRoleDto> userAppRoles = List.of(a1r1, a1r2, a1r3, a1r4, a2r1, a2r2, a2r3, a3r1, a3r2);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
        when(appRoleService.getByIds(selectedRoles)).thenReturn(userAppRoles);

        when(officeService.getOfficesByIds(selectedOffices)).thenReturn(userOffices);
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(roleAssignmentService.canUserAssignRolesForApp(any(), any())).thenReturn(true);

        // When
        String view = userController.grantAccessCheckAnswers(userId, null, model, testSession, authentication);

        // Then
        assertThat(view).isEqualTo("grant-access-check-answers");
        assertThat(model.getAttribute("user")).isEqualTo(user);
        Map<String, List<AppRoleDto>> userRoles = (Map<String, List<AppRoleDto>>) model.getAttribute("groupedAppRoles");
        System.out.println(userRoles);
        assertThat(
                userRoles.entrySet().stream()
                        .flatMap(entry -> entry.getValue().stream()
                                .map(role -> entry.getKey() + " : " + role.getName()))
                        .collect(Collectors.toList()))
                .containsExactly("app-two : a2r3",
                        "app-two : a2r1",
                        "app-two : a2r2",
                        "app-one : a1r3",
                        "app-one : a1r4",
                        "app-one : a1r1",
                        "app-one : a1r2",
                        "app-three : a3r1",
                        "app-three : a3r2");
    }

    @Test
    void grantAccessProcessCheckAnswers_shouldCompleteGrantAccessAndRedirectToConfirmationWithoutError() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440012";
        UserProfileDto userProfileDto = new UserProfileDto();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setFullName("Test User");
        userProfileDto.setEntraUser(entraUser);

        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("admin user");

        MockHttpSession testSession = new MockHttpSession();

        Set<String> selectedRoles = Set.of("Role 1");
        List<String> selectedOffices = List.of("Office 1");

        testSession.setAttribute("allSelectedRoles", selectedRoles);
        testSession.setAttribute("selectedOffices", selectedOffices);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfileDto));
        when(loginService.getCurrentUser(authentication)).thenReturn(currentUserDto);
        when(loginService.getCurrentProfile(authentication)).thenReturn(UserProfile.builder().build());
        when(roleAssignmentService.canAssignRole(any(), anyCollection())).thenReturn(true);

        // When
        String view = userController.grantAccessProcessCheckAnswers(userId, authentication, redirectAttributes,
                testSession);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/users/grant-access/" + userId + "/confirmation");

        // Verify session cleanup
        assertThat(testSession.getAttribute("grantAccessUserOfficesModel")).isNull();
        assertThat(testSession.getAttribute("grantAccessSelectedApps")).isNull();
        assertThat(testSession.getAttribute("grantAccessUserRoles")).isNull();
        assertThat(testSession.getAttribute("grantAccessUserRolesModel")).isNull();
        assertThat(testSession.getAttribute("grantAccessAllSelectedRoles")).isNull();

        verify(userService, times(1)).updateUserRoles(any(), anyCollection(), anyList(), any());
        verify(eventService, times(3)).logEvent(any());
        verify(userService, times(1)).grantAccess(userId, currentUserDto.getName());

    }

    @Test
    void grantAccessProcessCheckAnswers_shouldThrowWhenNoRolesInSession() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440012";
        UserProfileDto userProfileDto = new UserProfileDto();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setFullName("Test User");
        userProfileDto.setEntraUser(entraUser);

        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("admin user");

        MockHttpSession testSession = new MockHttpSession();

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfileDto));

        // When
        String view = userController.grantAccessProcessCheckAnswers(userId, authentication, redirectAttributes,
                testSession);

        // then
        assertThat(view).isEqualTo("redirect:/admin/journey-completed");
        // Verify session cleanup
        assertThat(testSession.getAttribute("grantAccessUserOfficesModel")).isNull();
        assertThat(testSession.getAttribute("grantAccessSelectedApps")).isNull();
        assertThat(testSession.getAttribute("grantAccessUserRoles")).isNull();
        assertThat(testSession.getAttribute("grantAccessUserRolesModel")).isNull();
        assertThat(testSession.getAttribute("grantAccessAllSelectedRoles")).isNull();
        assertThat(testSession.getAttribute("selectedOffices")).isNull();

        verify(userService, times(0)).updateUserRoles(any(), anyList(), anyList(), any());
        verify(eventService, times(0)).logEvent(any());
        verify(userService, times(0)).grantAccess(userId, currentUserDto.getName());
    }

    @Test
    void grantAccessProcessCheckAnswers_shouldThrowWhenNoOfficeInSession() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440012";
        UserProfileDto userProfileDto = new UserProfileDto();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setFullName("Test User");
        userProfileDto.setEntraUser(entraUser);

        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("admin user");

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("allSelectedRoles", Set.of("Role 1"));

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfileDto));
        when(loginService.getCurrentUser(authentication)).thenReturn(currentUserDto);
        when(loginService.getCurrentProfile(authentication)).thenReturn(UserProfile.builder().build());
        when(roleAssignmentService.canAssignRole(any(), anyList())).thenReturn(false);
        // When
        String view = userController.grantAccessProcessCheckAnswers(userId, authentication, redirectAttributes,
                testSession);

        // then
        assertThat(view).isEqualTo("redirect:/admin/users/grant-access/" + userId + "/confirmation");
        // Verify session cleanup
        assertThat(testSession.getAttribute("grantAccessUserOfficesModel")).isNull();
        assertThat(testSession.getAttribute("grantAccessSelectedApps")).isNull();
        assertThat(testSession.getAttribute("grantAccessUserRoles")).isNull();
        assertThat(testSession.getAttribute("grantAccessUserRolesModel")).isNull();
        assertThat(testSession.getAttribute("grantAccessAllSelectedRoles")).isNull();
        assertThat(testSession.getAttribute("selectedOffices")).isNull();

        verify(userService, times(0)).updateUserRoles(any(), anyList(), anyList(), any());
        verify(eventService, times(0)).logEvent(any());
        verify(userService, times(0)).grantAccess(userId, currentUserDto.getName());
    }

    @Test
    void grantAccessProcessCheckAnswers_userCannotAssignExternalRoles() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440012";
        UserProfileDto userProfileDto = UserProfileDto.builder().userType(UserType.EXTERNAL).build();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setFullName("Test User");
        userProfileDto.setEntraUser(entraUser);

        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("admin user");

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("allSelectedRoles", Set.of("Role 1"));

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfileDto));
        when(loginService.getCurrentProfile(authentication)).thenReturn(UserProfile.builder().build());
        when(accessControlService.canAssignExternalAppRoles(userId)).thenReturn(false);
        // When
        String view = userController.grantAccessProcessCheckAnswers(userId, authentication, redirectAttributes,
                testSession);

        // then
        assertThat(view).isEqualTo("redirect:/admin/users/manage/" + userId);
    }

    @Test
    void grantAccessProcessCheckAnswers_userCannotAssignInternalRoles() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440012";
        UserProfileDto userProfileDto = UserProfileDto.builder().userType(UserType.INTERNAL).build();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setFullName("Test User");
        userProfileDto.setEntraUser(entraUser);

        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("admin user");

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("allSelectedRoles", Set.of("Role 1"));

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfileDto));
        when(loginService.getCurrentProfile(authentication)).thenReturn(UserProfile.builder().build());
        when(accessControlService.canAssignInternalAppRoles(userId)).thenReturn(false);
        // When
        String view = userController.grantAccessProcessCheckAnswers(userId, authentication, redirectAttributes,
                testSession);

        // then
        assertThat(view).isEqualTo("redirect:/admin/users/manage/" + userId);
    }

    @Test
    void grantAccessProcessCheckAnswers_shouldRedirectToConfirmation_whenDuplicateRoleViolationOccurs() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440012";
        UserProfileDto userProfileDto = new UserProfileDto();
        EntraUserDto entraUser = new EntraUserDto();
        entraUser.setFullName("Test User");
        userProfileDto.setEntraUser(entraUser);

        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("admin user");

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("allSelectedRoles", Set.of("Role 1"));
        testSession.setAttribute("selectedOffices", List.of("Office 1"));

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfileDto));
        when(loginService.getCurrentUser(authentication)).thenReturn(currentUserDto);
        when(loginService.getCurrentProfile(authentication)).thenReturn(UserProfile.builder().build());
        when(roleAssignmentService.canAssignRole(any(), anyCollection())).thenReturn(true);
        when(userService.updateUserRoles(any(), anyCollection(), anyList(), any()))
                .thenThrow(new DataIntegrityViolationException(
                        "could not execute statement; constraint [user_profile_app_role_pkey]"));

        // When
        String view = userController.grantAccessProcessCheckAnswers(userId, authentication, redirectAttributes,
                testSession);

        // Then - duplicate key violation from concurrent submit is handled gracefully;
        // user still reaches confirmation
        assertThat(view).isEqualTo("redirect:/admin/users/grant-access/" + userId + "/confirmation");
        assertThat(testSession.getAttribute("allSelectedRoles")).isNull();
        assertThat(testSession.getAttribute("selectedOffices")).isNull();
    }

    @Test
    void confirmCancelGrantingAccess_shouldPopulateModelAndReturnView() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440013";
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));

        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));

        // When
        String view = userController.confirmCancelGrantingAccess(userId, model);

        // Then
        assertThat(view).isEqualTo("cancel-grant-access-user-confirmation");
        assertThat(model.getAttribute("user")).isEqualTo(user);
    }

    @Test
    void cancelGrantAccess_shouldClearSessionAndRedirectToManageUser() {
        // Given
        String userId = "550e8400-e29b-41d4-a716-446655440014";
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("grantAccessSelectedApps", List.of("app1"));
        testSession.setAttribute("grantAccessUserRoles", List.of("role1"));
        testSession.setAttribute("grantAccessUserRolesModel", new ExtendedModelMap());
        testSession.setAttribute("grantAccessAllSelectedRoles", new HashMap<>());
        testSession.setAttribute("grantAccessUserOfficesModel", new ExtendedModelMap());
        testSession.setAttribute("successMessage", "test message");

        // When
        String view = userController.cancelGrantAccess(userId, testSession);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/users/manage/" + userId);
        assertThat(testSession.getAttribute("grantAccessSelectedApps")).isNull();
        assertThat(testSession.getAttribute("grantAccessUserRoles")).isNull();
        assertThat(testSession.getAttribute("grantAccessUserRolesModel")).isNull();
        assertThat(testSession.getAttribute("grantAccessAllSelectedRoles")).isNull();
        assertThat(testSession.getAttribute("grantAccessUserOfficesModel")).isNull();
        assertThat(testSession.getAttribute("successMessage")).isNull();
    }

    @Test
    void testCreateUserFirm_WithExistingFormInSession_ShouldUseExistingForm() {
        // Given
        FirmSearchForm existingForm = FirmSearchForm.builder().build();
        existingForm.setFirmSearch("Existing Firm");
        existingForm.setSelectedFirmId(UUID.randomUUID());

        FirmSearchForm newForm = FirmSearchForm.builder().build();
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("firmSearchForm", existingForm);
        Model testModel = new ExtendedModelMap();

        // When
        String view = userController.createUserFirm(newForm, testSession, testModel, 10);

        // Then
        assertThat(view).isEqualTo("add-user-firm");
        assertThat(testModel.getAttribute("firmSearchForm")).isEqualTo(existingForm);
        assertThat(testSession.getAttribute("firmSearchForm")).isNotNull();
    }

    @Test
    void testCreateUserFirm_WithExistingFirmInSession_ShouldUseExistingFirm() {
        // Given
        FirmDto existingFirm = FirmDto.builder()
                .id(UUID.randomUUID())
                .name("Existing Firm")
                .build();

        FirmSearchForm newForm = FirmSearchForm.builder().build();
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("firm", existingFirm);
        Model testModel = new ExtendedModelMap();

        // When
        String view = userController.createUserFirm(newForm, testSession, testModel, 10);

        // Then
        assertThat(view).isEqualTo("add-user-firm");
        FirmSearchForm returnedForm = (FirmSearchForm) testModel.getAttribute("firmSearchForm");
        assertThat(returnedForm).isNotNull();
        assertThat(returnedForm.getSelectedFirmId()).isEqualTo(existingFirm.getId());
        assertThat(returnedForm.getFirmSearch()).isEqualTo(existingFirm.getName());
        assertThat(testSession.getAttribute("firmSearchForm")).isNull(); // Should be removed after use
    }

    @Test
    void testCreateUserFirm_WithInvalidFirmInSession_ShouldRejectIncompleteJourney() {
        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("firm", "invalid");

        assertThatThrownBy(() -> userController.createUserFirm(
                new FirmSearchForm(), testSession, model, 10))
                .isInstanceOf(CreateUserDetailsIncompleteException.class);
    }

    @Test
    void testPostUserFirm_WithValidSelectedFirmId_ShouldRedirectToCheckAnswers() {
        // Given
        FirmSearchForm firmSearchForm = FirmSearchForm.builder().build();
        firmSearchForm.setSelectedFirmId(UUID.randomUUID());
        firmSearchForm.setFirmSearch("Test Firm");

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(false);

        MockHttpSession testSession = new MockHttpSession();
        Model testModel = new ExtendedModelMap();

        FirmDto mockFirm = FirmDto.builder()
                .id(firmSearchForm.getSelectedFirmId())
                .name("Test Firm")
                .code("TF001")
                .build();

        when(firmService.getFirm(firmSearchForm.getSelectedFirmId())).thenReturn(mockFirm);

        // When
        String view = userController.postUserFirm(firmSearchForm, bindingResult, testSession, testModel);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/user/create/check-answers");
        assertThat(testSession.getAttribute("firm")).isEqualTo(mockFirm);
        assertThat(((FirmSearchForm) testSession.getAttribute("firmSearchForm")).getFirmSearch())
                .isEqualTo("Test Firm");
        verify(firmService).getFirm(firmSearchForm.getSelectedFirmId());
    }

    @Test
    void testPostUserFirm_WithValidationErrors_ShouldReturnToFirmPage() {
        // Given
        FirmSearchForm firmSearchForm = FirmSearchForm.builder().build();
        firmSearchForm.setFirmSearch("Test Firm");

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);

        MockHttpSession testSession = new MockHttpSession();
        Model testModel = new ExtendedModelMap();

        // When
        String view = userController.postUserFirm(firmSearchForm, bindingResult, testSession, testModel);

        // Then
        assertThat(view).isEqualTo("add-user-firm");
        assertThat(testSession.getAttribute("firmSearchForm")).isEqualTo(firmSearchForm);
    }

    @Test
    void testPostUserFirm_WithNoSelectedFirmId_FallbackToNameSearch_Success() {
        // Given
        FirmSearchForm firmSearchForm = FirmSearchForm.builder().build();
        firmSearchForm.setFirmSearch("Test Firm");
        firmSearchForm.setSelectedFirmId(null);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(false);

        MockHttpSession testSession = new MockHttpSession();
        Model testModel = new ExtendedModelMap();
        UUID firmId = UUID.randomUUID();
        List<FirmDto> mockFirms = List.of(
                FirmDto.builder()
                        .id(firmId)
                        .name("Test Firm")
                        .code("TF001")
                        .build());

        when(firmService.getAllFirmsFromCache()).thenReturn(mockFirms);

        // When
        String view = userController.postUserFirm(firmSearchForm, bindingResult, testSession, testModel);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/user/create/check-answers");
        assertThat(testSession.getAttribute("firm")).isEqualTo(mockFirms.getFirst());
        assertThat(((FirmSearchForm) testSession.getAttribute("firmSearchForm")).getFirmSearch())
                .isEqualTo("Test Firm");
        assertThat(((FirmSearchForm) testSession.getAttribute("firmSearchForm")).getSelectedFirmId()).isEqualTo(firmId);
        verify(firmService).getAllFirmsFromCache();
    }

    @Test
    void testPostUserFirm_WithNoSelectedFirmId_FallbackToNameSearch_NotFound() {
        // Given
        FirmSearchForm firmSearchForm = FirmSearchForm.builder().build();
        firmSearchForm.setFirmSearch("Nonexistent Firm");
        firmSearchForm.setSelectedFirmId(null);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(false);

        MockHttpSession testSession = new MockHttpSession();
        Model testModel = new ExtendedModelMap();

        List<FirmDto> mockFirms = List.of(
                FirmDto.builder()
                        .id(UUID.randomUUID())
                        .name("Different Firm")
                        .code("DF001")
                        .build());

        when(firmService.getAllFirmsFromCache()).thenReturn(mockFirms);

        // When
        String view = userController.postUserFirm(firmSearchForm, bindingResult, testSession, testModel);

        // Then
        assertThat(view).isEqualTo("add-user-firm");
        verify(bindingResult).rejectValue("firmSearch", "error.firm",
                "No firm found with that name. Please select from the dropdown.");
        verify(firmService).getAllFirmsFromCache();
    }

    @Test
    void testPostUserFirm_ShouldOverwritePreviousSearch_success() {
        // Given
        FirmSearchForm old = FirmSearchForm.builder().build();
        old.setFirmSearch("old");
        old.setSelectedFirmId(UUID.fromString("014a4a45-10b9-4940-9212-7cbd0937f6d1"));
        FirmDto savedFirm = new FirmDto();
        savedFirm.setName("Old Firm");
        savedFirm.setId(UUID.fromString("014a4a45-10b9-4940-9212-7cbd0937f6d1"));

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(false);

        MockHttpSession testSession = new MockHttpSession();
        testSession.setAttribute("firmSearchForm", old);
        testSession.setAttribute("firm", savedFirm);
        UUID firmId = UUID.fromString("b38ce9cd-f385-4799-b19b-5330ec251cac");
        List<FirmDto> mockFirms = List.of(
                FirmDto.builder()
                        .id(firmId)
                        .name("Test Firm")
                        .code("TF001")
                        .build());

        when(firmService.getAllFirmsFromCache()).thenReturn(mockFirms);
        FirmSearchForm newSearch = FirmSearchForm.builder().build();
        newSearch.setFirmSearch("Test");
        Model testModel = new ExtendedModelMap();

        // When
        String view = userController.postUserFirm(newSearch, bindingResult, testSession, testModel);

        // Then
        assertThat(view).isEqualTo("redirect:/admin/user/create/check-answers");
        assertThat(testSession.getAttribute("firm")).isEqualTo(mockFirms.getFirst());
        assertThat(((FirmSearchForm) testSession.getAttribute("firmSearchForm")).getFirmSearch())
                .isEqualTo("Test Firm");
        assertThat(((FirmSearchForm) testSession.getAttribute("firmSearchForm")).getSelectedFirmId()).isEqualTo(firmId);
        verify(firmService).getAllFirmsFromCache();
    }

    @Test
    public void testDisableUserGetReturnsReasonAndUser() {
        // Given
        UUID userId = UUID.randomUUID();
        EntraUserDto returnedUser = EntraUserDto.builder()
                .id(userId.toString())
                .fullName("Test User")
                .build();
        DisableUserReasonDto reason = DisableUserReasonDto.builder()
                .id(UUID.randomUUID())
                .name("Test Reason")
                .description("A test reason.")
                .build();
        DisableUserReasonForm form = new DisableUserReasonForm();
        form.setReasonId(reason.getId().toString());

        String referer = "manage";
        String profileId = UUID.randomUUID().toString();

        when(userService.getEntraUserById(userId.toString())).thenReturn(Optional.of(returnedUser));
        when(userAccountStatusService.getDisableUserReasons(any())).thenReturn(List.of(reason));
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());

        String view = userController.disableUserReasonsGet(userId.toString(), form, model, session, authentication,
                referer, profileId);

        Assertions.assertEquals("disable-user-reason", view);
        Assertions.assertEquals(returnedUser, model.getAttribute("user"));

        Object returnedReasonsObject = model.getAttribute("reasons");
        Assertions.assertNotNull(returnedReasonsObject);
        Assertions.assertInstanceOf(List.class, returnedReasonsObject);
        List<?> returnedReasonList = (List<?>) returnedReasonsObject;
        Object returnedReasonObject = returnedReasonList.getFirst();
        Assertions.assertInstanceOf(DisableUserReasonViewModel.class, returnedReasonObject);

        DisableUserReasonViewModel returnedReason = (DisableUserReasonViewModel) returnedReasonObject;
        Assertions.assertEquals(reason.getId(), returnedReason.getId());
        Assertions.assertEquals("Disable User - " + returnedUser.getFullName(),
                model.getAttribute(ModelAttributes.PAGE_TITLE));
        Assertions.assertEquals(referer, model.getAttribute("referer"));
    }

    @Test
    public void testDisableUserGetReturnsReasonAndUserWithAuditReferer() {
        // Given
        UUID userId = UUID.randomUUID();
        EntraUserDto returnedUser = EntraUserDto.builder()
                .id(userId.toString())
                .fullName("Test User")
                .build();
        DisableUserReasonDto reason = DisableUserReasonDto.builder()
                .id(UUID.randomUUID())
                .name("Test Reason")
                .description("A test reason.")
                .build();
        DisableUserReasonForm form = new DisableUserReasonForm();
        form.setReasonId(reason.getId().toString());

        String referer = "audit";
        String profileId = UUID.randomUUID().toString();

        when(userService.getEntraUserById(userId.toString())).thenReturn(Optional.of(returnedUser));
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
        when(userAccountStatusService.getDisableUserReasons(UserTypeReasonDisable.DEFAULT)).thenReturn(List.of(reason));

        String view = userController.disableUserReasonsGet(userId.toString(), form, model, session, authentication,
                referer, profileId);

        Assertions.assertEquals("disable-user-reason", view);
        Assertions.assertEquals(returnedUser, model.getAttribute("user"));

        Object returnedReasonsObject = model.getAttribute("reasons");
        Assertions.assertNotNull(returnedReasonsObject);
        Assertions.assertInstanceOf(List.class, returnedReasonsObject);
        List<?> returnedReasonList = (List<?>) returnedReasonsObject;
        Object returnedReasonObject = returnedReasonList.getFirst();
        Assertions.assertInstanceOf(DisableUserReasonViewModel.class, returnedReasonObject);

        DisableUserReasonViewModel returnedReason = (DisableUserReasonViewModel) returnedReasonObject;
        Assertions.assertEquals(reason.getId(), returnedReason.getId());
        Assertions.assertEquals("Disable User - " + returnedUser.getFullName(),
                model.getAttribute(ModelAttributes.PAGE_TITLE));
        Assertions.assertEquals(referer, model.getAttribute("referer"));
    }

    @Test
    public void testDisableUserGetReturnsReasonForProvideAdmin() {
        // Given
        UUID userId = UUID.randomUUID();
        EntraUserDto returnedUser = EntraUserDto.builder()
                .id(userId.toString())
                .fullName("Test User")
                .build();
        DisableUserReasonDto reason = DisableUserReasonDto.builder()
                .id(UUID.randomUUID())
                .name("Test Reason")
                .description("A test reason.")
                .build();
        DisableUserReasonForm form = new DisableUserReasonForm();
        form.setReasonId(reason.getId().toString());

        when(userService.getEntraUserById(userId.toString())).thenReturn(Optional.of(returnedUser));
        when(userAccountStatusService.getDisableUserReasons(UserTypeReasonDisable.IS_USER_DISABLE))
                .thenReturn(List.of(reason));

        Set<AppRole> editorRoles = Set.of(AppRole.builder()
                .name(FIRM_USER_MANAGER.getDescription())
                .build());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(editorRoles).build());

        String referer = "audit";
        String profileId = UUID.randomUUID().toString();

        String view = userController.disableUserReasonsGet(userId.toString(), form, model, session, authentication,
                referer, profileId);

        Assertions.assertEquals("disable-user-reason", view);
        Assertions.assertEquals(returnedUser, model.getAttribute("user"));

        Object returnedReasonsObject = model.getAttribute("reasons");
        Assertions.assertNotNull(returnedReasonsObject);
        Assertions.assertInstanceOf(List.class, returnedReasonsObject);
        List<?> returnedReasonList = (List<?>) returnedReasonsObject;
        Object returnedReasonObject = returnedReasonList.getFirst();
        Assertions.assertInstanceOf(DisableUserReasonViewModel.class, returnedReasonObject);

        DisableUserReasonViewModel returnedReason = (DisableUserReasonViewModel) returnedReasonObject;
        Assertions.assertEquals(reason.getId(), returnedReason.getId());
        Assertions.assertEquals("Disable User - " + returnedUser.getFullName(),
                model.getAttribute(ModelAttributes.PAGE_TITLE));
    }

    @Test
    public void testDisableUserGetReturnsReasonAndUserWithNullReferer() {
        // Given
        UUID userId = UUID.randomUUID();
        EntraUserDto returnedUser = EntraUserDto.builder()
                .id(userId.toString())
                .fullName("Test User")
                .build();
        DisableUserReasonDto reason = DisableUserReasonDto.builder()
                .id(UUID.randomUUID())
                .name("Test Reason")
                .description("A test reason.")
                .build();
        DisableUserReasonForm form = new DisableUserReasonForm();
        form.setReasonId(reason.getId().toString());

        String referer = null;
        String profileId = UUID.randomUUID().toString();

        when(userService.getEntraUserById(userId.toString())).thenReturn(Optional.of(returnedUser));
        when(userAccountStatusService.getDisableUserReasons(any())).thenReturn(List.of(reason));
        Set<AppRole> editorRoles = Set.of(AppRole.builder()
                .name(FIRM_USER_MANAGER.getDescription())
                .build());
        when(loginService.getCurrentProfile(authentication))
                .thenReturn(UserProfile.builder().appRoles(editorRoles).build());

        String view = userController.disableUserReasonsGet(userId.toString(), form, model, session, authentication,
                referer, profileId);

        Assertions.assertEquals("disable-user-reason", view);
        Assertions.assertEquals(returnedUser, model.getAttribute("user"));

        Object returnedReasonsObject = model.getAttribute("reasons");
        Assertions.assertNotNull(returnedReasonsObject);
        Assertions.assertInstanceOf(List.class, returnedReasonsObject);
        List<?> returnedReasonList = (List<?>) returnedReasonsObject;
        Object returnedReasonObject = returnedReasonList.getFirst();
        Assertions.assertInstanceOf(DisableUserReasonViewModel.class, returnedReasonObject);

        DisableUserReasonViewModel returnedReason = (DisableUserReasonViewModel) returnedReasonObject;
        Assertions.assertEquals(reason.getId(), returnedReason.getId());
        Assertions.assertEquals("Disable User - " + returnedUser.getFullName(),
                model.getAttribute(ModelAttributes.PAGE_TITLE));
        Assertions.assertEquals(referer, model.getAttribute("referer"));
    }

    @Test
    public void testDisableUserPostReturnsSelectReasonAndUserWhenNoErrors() {
        // Given
        UUID userId = UUID.randomUUID();
        EntraUserDto returnedUser = EntraUserDto.builder()
                .id(userId.toString())
                .fullName("Test User")
                .build();

        DisableUserReasonDto reason = DisableUserReasonDto.builder()
                .id(UUID.randomUUID())
                .name("Test Reason")
                .description("A test reason.")
                .build();

        DisableUserReasonForm form = new DisableUserReasonForm();
        form.setReasonId(reason.getId().toString());

        UUID authenticatedUserId = UUID.randomUUID();
        EntraUser authenticatedUser = EntraUser.builder()
                .id(authenticatedUserId)
                .build();

        BindingResult result = mock(BindingResult.class);
        when(result.hasErrors()).thenReturn(false);

        when(userService.getEntraUserById(userId.toString())).thenReturn(Optional.of(returnedUser));
        when(loginService.getCurrentEntraUser(any())).thenReturn(authenticatedUser);

        String referer = "manage";
        String view = userController.disableUserReasonsPost(userId.toString(), form, result, authentication, model,
                session, referer);

        Assertions.assertEquals("disable-user-completed", view);
        Assertions.assertEquals(returnedUser, model.getAttribute("user"));
        Assertions.assertEquals(form, model.getAttribute("disableUserReasonsForm"));
        Assertions.assertEquals(model.getAttribute("referer"), referer);
        Assertions.assertEquals("Disable User Success - " + returnedUser.getFullName(),
                model.getAttribute(ModelAttributes.PAGE_TITLE));
    }

    @Test
    public void testDisableUserPostReturnsToReasonsPageWhenThereAreErrors() {
        // Given
        DisableUserReasonDto reason = DisableUserReasonDto.builder()
                .id(UUID.randomUUID())
                .name("Test Reason")
                .description("A test reason.")
                .build();

        List<ObjectError> errors = new ArrayList<>();
        errors.add(new ObjectError("Reason", "There was an error"));
        errors.add(new ObjectError("Reason", "There was another error"));

        DisableUserReasonForm form = new DisableUserReasonForm();
        form.setReasonId(reason.getId().toString());

        BindingResult result = mock(BindingResult.class);
        when(result.hasErrors()).thenReturn(true);
        when(result.getAllErrors()).thenReturn(errors);

        when(session.getAttribute(eq("disableUserReasonModel"))).thenReturn(model);

        String referer = "manage";
        String view = userController.disableUserReasonsPost(UUID.randomUUID().toString(), form, result, authentication,
                model, session, referer);

        Assertions.assertEquals("disable-user-reason", view);
        Assertions.assertEquals("There was an error\nThere was another error", model.getAttribute("errorMessage"));
    }

    private AppRoleDto createAppRoleDto(String id, String name, String ccmsCode) {
        AppRoleDto role = new AppRoleDto();
        role.setId(id);
        role.setName(name);
        role.setRoleIdentifier(ccmsCode);
        role.setUserTypeRestriction(new UserType[] { UserType.EXTERNAL });
        return role;
    }

    private UserProfile createUserProfile() {
        return UserProfile.builder()
                .id(UUID.randomUUID())
                .userType(UserType.EXTERNAL)
                .appRoles(Set.of())
                .build();
    }

    @Nested
    class DisplayAllUsersTest {
        private final UUID testFirmId = UUID.randomUUID();
        private final UUID userFirmId = UUID.randomUUID();
        private EntraUser internalUser;
        private EntraUser externalUser;
        private FirmSearchForm firmSearchForm;
        private PaginatedUsers paginatedUsers;

        @BeforeEach
        void setUp() {
            paginatedUsers = new PaginatedUsers();
            paginatedUsers.setUsers(new ArrayList<>());
            paginatedUsers.setTotalUsers(0);
            paginatedUsers.setTotalPages(0);

            // Setup internal user (can see all firms)
            internalUser = EntraUser.builder()
                    .id(UUID.randomUUID())
                    .userProfiles(Set.of(
                            UserProfile.builder()
                                    .activeProfile(true)
                                    .userType(UserType.INTERNAL)
                                    .build()))
                    .build();

            // Setup external user (can only see their firm)
            externalUser = EntraUser.builder()
                    .id(UUID.randomUUID())
                    .userProfiles(Set.of(
                            UserProfile.builder()
                                    .activeProfile(true)
                                    .userType(UserType.EXTERNAL)
                                    .firm(Firm.builder()
                                            .id(userFirmId)
                                            .name("User's Firm")
                                            .build())
                                    .build()))
                    .build();

            firmSearchForm = FirmSearchForm.builder().selectedFirmId(testFirmId).build();

            when(loginService.getCurrentEntraUser(authentication)).thenReturn(internalUser);
            when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_INTERNAL_USER)).thenReturn(true);
            when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_EXTERNAL_USER)).thenReturn(true);
        }

        @Test
        void whenInternalUser_withFirmId_filtersUsersByFirm() {
            // Given
            when(userService.isInternal(internalUser.getId())).thenReturn(true);
            when(userService.getPageOfUsersBySearch(
                    any(UserSearchCriteria.class), anyInt(), anyInt(), any(), any())).thenReturn(paginatedUsers);

            // When
            String viewName = userController.displayAllUsers(
                    10, 1, null, null, null, null, false,
                    false, false, firmSearchForm, model, session, authentication);

            // Then
            assertThat(viewName).isEqualTo("users");
            verify(userService).getPageOfUsersBySearch(
                    any(UserSearchCriteria.class), eq(1), eq(10), any(), any());
            assertThat(model.getAttribute("firmSearchForm")).isSameAs(firmSearchForm);
        }

        @Test
        void whenExternalUser_withOwnFirmId_filtersUsersByFirm() {
            // Given
            when(loginService.getCurrentEntraUser(authentication)).thenReturn(externalUser);
            when(userService.isInternal(externalUser.getId())).thenReturn(false);

            // Set the firm ID to the user's own firm
            firmSearchForm.setSelectedFirmId(userFirmId);

            when(userService.getPageOfUsersBySearch(
                    any(UserSearchCriteria.class), anyInt(), anyInt(), any(), any())).thenReturn(paginatedUsers);

            // When
            String viewName = userController.displayAllUsers(
                    10, 1, null, null, null, "", false,
                    false, false, firmSearchForm, model, session, authentication);

            // Then
            assertThat(viewName).isEqualTo("users");
        }

        @Test
        void whenExternalUser_withUnauthorizedFirmId_throwsRuntimeException() {
            // Given
            when(loginService.getCurrentEntraUser(authentication)).thenReturn(externalUser);
            when(userService.isInternal(externalUser.getId())).thenReturn(false);
            when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_INTERNAL_USER)).thenReturn(false);
            when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_EXTERNAL_USER)).thenReturn(true);

            // Set up the user's firms (different from the one being accessed)
            FirmDto userFirm = new FirmDto(userFirmId, "User's Firm", "UF1", null, false, false, false);
            when(firmService.getUserFirm(externalUser)).thenReturn(Optional.of(userFirm));

            // When / Then
            FirmSearchForm searchForm = FirmSearchForm.builder().selectedFirmId(UUID.randomUUID()).build();
            assertThrows(RuntimeException.class, () -> userController.displayAllUsers(
                    10, 1, null, null, null, "", false,
                    false, false, searchForm, model, session, authentication));
        }

        @Test
        void whenInvalidFirmIdFormat_usesDefaultFirm() {
            // Given
            firmSearchForm.setSelectedFirmId(null);

            when(userService.isInternal(internalUser.getId())).thenReturn(true);
            when(userService.getPageOfUsersBySearch(
                    any(UserSearchCriteria.class), anyInt(), anyInt(), any(), any())).thenReturn(paginatedUsers);

            // When
            String viewName = userController.displayAllUsers(
                    10, 1, null, null, null, "", false,
                    false, false, firmSearchForm, model, session, authentication);

            // Then
            assertThat(viewName).isEqualTo("users");
            verify(userService).getPageOfUsersBySearch(
                    any(UserSearchCriteria.class), eq(1), eq(10), any(), any());
        }

        @Test
        void whenNoFirmSelected_usesDefaultFirm() {
            // Given
            firmSearchForm.setSelectedFirmId(null);

            when(userService.isInternal(internalUser.getId())).thenReturn(true);
            when(userService.getPageOfUsersBySearch(
                    any(UserSearchCriteria.class), anyInt(), anyInt(), any(), any())).thenReturn(paginatedUsers);

            // When
            String viewName = userController.displayAllUsers(
                    10, 1, null, null, null, "", false,
                    false, false, firmSearchForm, model, session, authentication);

            // Then
            assertThat(viewName).isEqualTo("users");
            verify(userService).getPageOfUsersBySearch(
                    any(UserSearchCriteria.class), eq(1), eq(10), any(), any());
        }
    }

    @Test
    void removeAppRole_shouldSuccessfullyRemoveRole() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440000";
        final String appId = "app123";
        final String roleName = "TestRole";

        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("Admin User");

        UserProfileDto userProfile = UserProfileDto.builder()
                .id(UUID.fromString(userId))
                .entraUser(EntraUserDto.builder()
                        .id("entra123")
                        .email("test@example.com")
                        .build())
                .build();

        when(loginService.getCurrentUser(authentication)).thenReturn(currentUserDto);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.of(userProfile));

        // When
        String result = userController.removeAppRole(userId, appId, roleName, authentication);

        // Then
        assertThat(result).isEqualTo("redirect:/admin/users/grant-access/" + userId + "/check-answers");
        verify(userService).removeUserAppRole(userId, appId, roleName);
        verify(eventService).logEvent(any(UpdateUserAuditEvent.class));
    }

    @Test
    void removeAppRole_shouldHandleException() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440000";
        final String appId = "app123";
        final String roleName = "TestRole";

        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("Admin User");

        when(loginService.getCurrentUser(authentication)).thenReturn(currentUserDto);
        Mockito.doThrow(new RuntimeException("Test exception"))
                .when(userService).removeUserAppRole(userId, appId, roleName);

        // When
        String result = userController.removeAppRole(userId, appId, roleName, authentication);

        // Then
        assertThat(result).isEqualTo("redirect:/admin/users/grant-access/" + userId + "/check-answers");
        verify(userService).removeUserAppRole(userId, appId, roleName);
        // Should still redirect even when exception occurs
    }

    @Test
    void removeAppRole_shouldHandleUserNotFound() {
        // Given
        final String userId = "550e8400-e29b-41d4-a716-446655440000";
        final String appId = "app123";
        final String roleName = "TestRole";

        CurrentUserDto currentUserDto = new CurrentUserDto();
        currentUserDto.setUserId(UUID.randomUUID());
        currentUserDto.setName("Admin User");

        when(loginService.getCurrentUser(authentication)).thenReturn(currentUserDto);
        when(userService.getUserProfileById(userId)).thenReturn(Optional.empty());

        // When
        String result = userController.removeAppRole(userId, appId, roleName, authentication);

        // Then - Should still redirect even when user not found (exception is caught
        // and logged)
        assertThat(result).isEqualTo("redirect:/admin/users/grant-access/" + userId + "/check-answers");
        verify(userService).removeUserAppRole(userId, appId, roleName);
        // The orElseThrow() call throws NoSuchElementException, but it's caught and
        // logged
    }

    // Multi-firm user tests
    @Test
    void createUserMultiFirm_get_withFeatureFlagEnabled_returnsMultiFirmPage() {
        // Given
        MockHttpSession session = new MockHttpSession();
        EntraUserDto user = new EntraUserDto();
        user.setEmail("test@example.com");
        session.setAttribute("user", user);

        uk.gov.justice.laa.portal.landingpage.forms.MultiFirmForm multiFirmForm = new uk.gov.justice.laa.portal.landingpage.forms.MultiFirmForm();

        // When
        String result = userController.createUserMultiFirm(multiFirmForm, session, model);

        // Then
        assertThat(result).isEqualTo("add-user-multi-firm");
        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Allow multi-firm access");
    }

    @Test
    void createUserMultiFirm_get_withNoUserInSession_redirectsToDetails() {
        // Given
        MockHttpSession session = new MockHttpSession();

        uk.gov.justice.laa.portal.landingpage.forms.MultiFirmForm multiFirmForm = new uk.gov.justice.laa.portal.landingpage.forms.MultiFirmForm();

        // When
        String result = userController.createUserMultiFirm(multiFirmForm, session, model);

        // Then
        assertThat(result).isEqualTo("redirect:/admin/user/create/details");
    }

    @Test
    void createUserMultiFirm_get_prePopulatesFormFromSession() {
        // Given
        MockHttpSession session = new MockHttpSession();
        EntraUserDto user = new EntraUserDto();
        user.setEmail("test@example.com");
        session.setAttribute("user", user);
        session.setAttribute("isMultiFirmUser", true);

        uk.gov.justice.laa.portal.landingpage.forms.MultiFirmForm multiFirmForm = new uk.gov.justice.laa.portal.landingpage.forms.MultiFirmForm();

        // When
        String result = userController.createUserMultiFirm(multiFirmForm, session, model);

        // Then
        assertThat(result).isEqualTo("add-user-multi-firm");
        assertThat(multiFirmForm.getMultiFirmUser()).isTrue();
    }

    @Test
    void postUserMultiFirm_withValidYes_redirectsToFirmSelection() {
        // Given
        MockHttpSession session = new MockHttpSession();
        EntraUserDto user = new EntraUserDto();
        user.setEmail("test@example.com");
        session.setAttribute("user", user);

        MultiFirmForm multiFirmForm = new MultiFirmForm();
        multiFirmForm.setMultiFirmUser(true);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(false);

        // When
        String result = userController.postUserMultiFirm(multiFirmForm, bindingResult, session, model);

        // Then
        assertThat(result).isEqualTo("redirect:/admin/user/create/check-answers");
        assertThat(session.getAttribute("isMultiFirmUser")).isEqualTo(true);
        assertThat(session.getAttribute("firm")).isNull();
        assertThat(session.getAttribute("firmSearchForm")).isNull();
    }

    @Test
    void postUserMultiFirm_withValidNo_redirectsToFirmSelection() {
        // Given
        MockHttpSession session = new MockHttpSession();
        EntraUserDto user = new EntraUserDto();
        user.setEmail("test@example.com");
        session.setAttribute("user", user);

        uk.gov.justice.laa.portal.landingpage.forms.MultiFirmForm multiFirmForm = new uk.gov.justice.laa.portal.landingpage.forms.MultiFirmForm();
        multiFirmForm.setMultiFirmUser(false);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(false);

        // When
        String result = userController.postUserMultiFirm(multiFirmForm, bindingResult, session, model);

        // Then
        assertThat(result).isEqualTo("redirect:/admin/user/create/firm");
        assertThat(session.getAttribute("isMultiFirmUser")).isEqualTo(false);
    }

    @Test
    void postUserMultiFirm_withNullValue_returnsError() {
        // Given
        MockHttpSession session = new MockHttpSession();
        EntraUserDto user = new EntraUserDto();
        user.setEmail("test@example.com");
        session.setAttribute("user", user);

        uk.gov.justice.laa.portal.landingpage.forms.MultiFirmForm multiFirmForm = new uk.gov.justice.laa.portal.landingpage.forms.MultiFirmForm();
        multiFirmForm.setMultiFirmUser(null);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(true);

        // When
        String result = userController.postUserMultiFirm(multiFirmForm, bindingResult, session, model);

        // Then
        verify(bindingResult).rejectValue("multiFirmUser", "error.multiFirmUser",
                "You must select whether this user requires access to multiple firms");
        assertThat(result).isEqualTo("add-user-multi-firm");
    }

    @Test
    void getUserCheckAnswers_withMultiFirmUser_hidesFirm() {
        // Given
        MockHttpSession session = new MockHttpSession();
        EntraUserDto user = new EntraUserDto();
        user.setEmail("test@example.com");
        session.setAttribute("user", user);
        session.setAttribute("isMultiFirmUser", true);
        session.setAttribute("isUserManager", false);

        // When
        String result = userController.getUserCheckAnswers(model, session);

        // Then
        assertThat(result).isEqualTo("add-user-check-answers");
        assertThat(model.getAttribute("isMultiFirmUser")).isEqualTo(true);
        assertThat(model.getAttribute("firm")).isNull();
    }

    @Test
    void postUserDetails_withMultiFirmFeatureEnabled_redirectsToMultiFirmPage() {
        // Given
        UserDetailsForm userDetailsForm = new UserDetailsForm();
        userDetailsForm.setFirstName("Test");
        userDetailsForm.setLastName("User");
        userDetailsForm.setEmail("test@example.com");
        userDetailsForm.setUserManager(false);

        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        when(bindingResult.hasErrors()).thenReturn(false);

        MockHttpSession session = new MockHttpSession();

        // When
        String result = userController.postUser(userDetailsForm, bindingResult, session, model);

        // Then
        assertThat(result).isEqualTo("redirect:/admin/user/create/multi-firm");
    }

    @Test
    void has_accessControl() {
        Class<?> clazz = UserController.class;
        List<String> canEditMethods = List.of("editUser",
                "editUserApps", "setSelectedAppsEdit",
                "editUserRoles", "updateUserRoles",
                "updateUserDetailsSubmit", "editUserRolesCheckAnswerSubmit",
                "updateUserDetailsCheck", "editUserRolesCheckAnswer",
                "grantUserAccess", "grantAccessEditUserApps",
                "grantAccessSetSelectedApps", "grantAccessEditUserRoles",
                "grantAccessUpdateUserRoles", "grantAccessCheckAnswers",
                "removeAppRole", "grantAccessProcessCheckAnswers",
                "grantAccessConfirmation", "editUserConfirmation");
        List<String> canAcessMethods = List.of("manageUser");
        Method[] methods = clazz.getMethods();
        for (Method method : methods) {
            if (canEditMethods.contains(method.getName())) {
                PreAuthorize anno = method.getAnnotation(PreAuthorize.class);
                System.out.println(anno.value());
                assertThat(anno.value().equals("@accessControlService.canEditUserAppRoleAssignments(#id)")
                        || anno.value().equals("@accessControlService.canEditUser(#id)")
                        || anno.value().equals("@accessControlService.canGrantUserAccess(#id)")
                        || anno.value().equals(
                                "@accessControlService.canGrantUserAccess(#userId) && @accessControlService.canRemoveAppRoles(#userId)")
                        || anno.value().equals(
                                "@accessControlService.canAssignAppRoles(#id) || @accessControlService.canRemoveAppRoles(#id) || @accessControlService.canEditUser(#id)"))
                        .isTrue();
                continue;
            }
            if (canAcessMethods.contains(method.getName())) {
                PreAuthorize anno = method.getAnnotation(PreAuthorize.class);
                assertThat(anno.value()).isEqualTo("manageUser".equals(method.getName())
                        ? "@accessControlService.canReadManageUserProfile(#id)"
                        : "@accessControlService.canAccessUser(#id)");
                continue;
            }
            // Methods with more complicated permissions
            if (List.of("grantAccessEditUserOffices", "grantAccessUpdateUserOffices").contains(method.getName())) {
                PreAuthorize anno = method.getAnnotation(PreAuthorize.class);
                assertThat(anno.value()).isEqualTo(
                        "@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_OFFICE)"
                                + " && @accessControlService.canGrantUserAccess(#id)");
            }

            if (List.of("updateUserOffices", "editUserOffices",
                    "updateUserOfficesSubmit", "updateUserOfficesCheck").contains(method.getName())) {
                PreAuthorize anno = method.getAnnotation(PreAuthorize.class);
                assertThat(anno.value()).isEqualTo(
                        "@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).EDIT_USER_OFFICE)"
                                + " && @accessControlService.canEditUser(#id)");
            }
        }
    }

    @Test
    void handleAuthorizationException_withAuthorizationDeniedException_redirectsToNotAuthorized() {
        // Given
        MockHttpSession mockSession = new MockHttpSession();
        AuthorizationDeniedException authException = new AuthorizationDeniedException("Access denied");

        // When
        RedirectView result = userController.handleAuthorizationException(authException, mockSession,
                new MockHttpServletRequest());

        // Then
        assertThat(result.getUrl()).isEqualTo("/not-authorised");
    }

    @Test
    void handleAuthorizationException_withAccessDeniedException_redirectsToNotAuthorized() {
        // Given
        MockHttpSession mockSession = new MockHttpSession();
        AccessDeniedException accessException = new AccessDeniedException("Access denied");

        // When
        RedirectView result = userController.handleAuthorizationException(accessException, mockSession,
                new MockHttpServletRequest());

        // Then
        assertThat(result.getUrl()).isEqualTo("/not-authorised");
    }

    @Test
    void handleAuthorizationException_logsWarningMessage() {
        // Given
        MockHttpSession mockSession = new MockHttpSession();
        AuthorizationDeniedException authException = new AuthorizationDeniedException("Test access denied");

        // Setup log monitoring
        Logger logger = (Logger) LoggerFactory.getLogger(UserController.class);
        ListAppender<ILoggingEvent> listAppender = new ListAppender<>();
        listAppender.start();
        logger.addAppender(listAppender);

        try {
            // When
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setMethod("GET");
            request.setRequestURI("/admin/users");
            userController.handleAuthorizationException(authException, mockSession, request);

            // Then
            List<ILoggingEvent> logsList = listAppender.list;
            assertThat(logsList).hasSize(1);
            assertThat(logsList.getFirst().getLevel()).isEqualTo(Level.WARN);
            assertThat(logsList.getFirst().getMessage()).isEqualTo(
                    "Authorization denied while accessing user: reason='{}', method='{}', uri='{}', referer='{}', savedRequest='{}'");
            assertThat(logsList.getFirst().getArgumentArray()).containsExactly("Test access denied", "GET",
                    "/admin/users", null, null);
        } finally {
            logger.detachAppender(listAppender);
        }
    }

    // Convert to Multi-Firm User Tests
    @Nested
    class ConvertToMultiFirmTests {

        @Test
        void convertToMultiFirm_withFeatureEnabled_returnsForm() {
            // Given
            String userId = UUID.randomUUID().toString();
            MockHttpSession session = new MockHttpSession();

            UserProfileDto user = UserProfileDto.builder()
                    .id(UUID.fromString(userId))
                    .userType(UserType.EXTERNAL)
                    .entraUser(EntraUserDto.builder()
                            .id(userId)
                            .firstName("John")
                            .lastName("Doe")
                            .fullName("John Doe")
                            .multiFirmUser(false)
                            .build())
                    .build();

            when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));

            uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm form = new uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm();
            RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

            // When
            String result = userController.convertToMultiFirm(userId, form, model, session, redirectAttributes);

            // Then
            assertThat(result).isEqualTo("convert-to-multi-firm/index");
            assertThat(model.getAttribute("user")).isEqualTo(user);
            assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE))
                    .isEqualTo("Convert to multi-firm user - John Doe");
        }

        @Test
        void convertToMultiFirm_withSessionForm_prePopulatesForm() {
            // Given
            String userId = UUID.randomUUID().toString();
            MockHttpSession session = new MockHttpSession();

            uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm sessionForm = new uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm();
            sessionForm.setConvertToMultiFirm(true);
            session.setAttribute("convertToMultiFirmForm", sessionForm);

            UserProfileDto user = UserProfileDto.builder()
                    .id(UUID.fromString(userId))
                    .userType(UserType.EXTERNAL)
                    .entraUser(EntraUserDto.builder()
                            .id(userId)
                            .firstName("Jane")
                            .lastName("Smith")
                            .multiFirmUser(false)
                            .build())
                    .build();

            when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));

            uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm form = new uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm();
            RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

            // When
            String result = userController.convertToMultiFirm(userId, form, model, session, redirectAttributes);

            // Then
            assertThat(result).isEqualTo("convert-to-multi-firm/index");
            uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm formInModel = (uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm) model
                    .getAttribute("convertToMultiFirmForm");
            assertThat(formInModel.isConvertToMultiFirm()).isTrue();
        }

        @Test
        void convertToMultiFirm_withAlreadyMultiFirmUser_redirectsWithError() {
            // Given
            String userId = UUID.randomUUID().toString();
            MockHttpSession session = new MockHttpSession();

            uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm sessionForm = new uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm();
            sessionForm.setConvertToMultiFirm(true);
            session.setAttribute("convertToMultiFirmForm", sessionForm);

            UserProfileDto user = UserProfileDto.builder()
                    .id(UUID.fromString(userId))
                    .userType(UserType.EXTERNAL)
                    .entraUser(EntraUserDto.builder()
                            .id(userId)
                            .firstName("Jane")
                            .lastName("Smith")
                            .multiFirmUser(true)
                            .build())
                    .build();

            when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));

            uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm form = new uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm();
            RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

            // When
            String result = userController.convertToMultiFirm(userId, form, model, session, redirectAttributes);

            // Then
            assertThat(redirectAttributes.getFlashAttributes().get("errorMessage"))
                    .isEqualTo("This user is already a multi-firm user");
            assertThat(result).isEqualTo("redirect:/admin/users/manage/" + userId);
        }

        @Test
        void convertToMultiFirmPost_withValidYes_convertsUserAndRedirectsToManageUser() {
            // Given
            final String userId = UUID.randomUUID().toString();
            final String entraOid = UUID.randomUUID().toString();
            final MockHttpSession session = new MockHttpSession();
            final Authentication authentication = Mockito.mock(Authentication.class);

            UserProfileDto user = UserProfileDto.builder()
                    .id(UUID.fromString(userId))
                    .userType(UserType.EXTERNAL)
                    .entraUser(EntraUserDto.builder()
                            .id(userId)
                            .entraOid(entraOid)
                            .firstName("John")
                            .lastName("Doe")
                            .multiFirmUser(false)
                            .build())
                    .build();

            uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm form = new uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm();
            form.setConvertToMultiFirm(true);

            BindingResult bindingResult = Mockito.mock(BindingResult.class);
            when(bindingResult.hasErrors()).thenReturn(false);
            when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));

            CurrentUserDto currentUser = new CurrentUserDto();
            currentUser.setUserId(UUID.randomUUID());
            currentUser.setName("Admin User");
            when(loginService.getCurrentUser(authentication)).thenReturn(currentUser);

            RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

            // When
            String result = userController.convertToMultiFirmPost(userId, form, bindingResult, session, authentication,
                    redirectAttributes, model);

            // Then
            assertThat(result).isEqualTo("redirect:/admin/users/manage/" + userId);
            verify(userService).convertToMultiFirmUser(userId);
            verify(eventService).logEvent(any(ConvertToMultiFirmAuditEvent.class));
        }

        @Test
        void convertToMultiFirmPost_withValidNo_redirectsToManageUser() {
            // Given
            final String userId = UUID.randomUUID().toString();
            final MockHttpSession session = new MockHttpSession();
            final Authentication authentication = Mockito.mock(Authentication.class);

            UserProfileDto user = UserProfileDto.builder()
                    .id(UUID.fromString(userId))
                    .userType(UserType.EXTERNAL)
                    .entraUser(EntraUserDto.builder()
                            .id(userId)
                            .firstName("John")
                            .lastName("Doe")
                            .multiFirmUser(false)
                            .build())
                    .build();

            uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm form = new uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm();
            form.setConvertToMultiFirm(false);

            BindingResult bindingResult = Mockito.mock(BindingResult.class);
            when(bindingResult.hasErrors()).thenReturn(false);
            when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));

            RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

            // When
            String result = userController.convertToMultiFirmPost(userId, form, bindingResult, session, authentication,
                    redirectAttributes, model);

            // Then
            assertThat(result).isEqualTo("redirect:/admin/users/manage/" + userId);
            verify(userService, never()).convertToMultiFirmUser(anyString());
            verify(eventService, never()).logEvent(any());
        }

        @Test
        void convertToMultiFirmPost_withValidationErrors_returnsForm() {
            // Given
            final String userId = UUID.randomUUID().toString();
            final MockHttpSession session = new MockHttpSession();
            final Authentication authentication = Mockito.mock(Authentication.class);

            UserProfileDto user = UserProfileDto.builder()
                    .id(UUID.fromString(userId))
                    .userType(UserType.EXTERNAL)
                    .entraUser(EntraUserDto.builder()
                            .id(userId)
                            .firstName("John")
                            .lastName("Doe")
                            .fullName("John Doe")
                            .multiFirmUser(false)
                            .build())
                    .build();

            uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm form = new uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm();
            // Note: not setting convertToMultiFirm to test validation error handling

            BindingResult bindingResult = Mockito.mock(BindingResult.class);
            when(bindingResult.hasErrors()).thenReturn(true);
            when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));

            RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

            // When
            String result = userController.convertToMultiFirmPost(userId, form, bindingResult, session, authentication,
                    redirectAttributes, model);

            // Then
            assertThat(result).isEqualTo("convert-to-multi-firm/index");
            assertThat(model.getAttribute("user")).isEqualTo(user);
            assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE))
                    .isEqualTo("Convert to multi-firm user - John Doe");
            verify(userService, never()).convertToMultiFirmUser(anyString());
        }

        @Test
        void convertToMultiFirmPost_withConversionFailure_returnsFormWithError() {
            // Given
            final String userId = UUID.randomUUID().toString();
            final MockHttpSession session = new MockHttpSession();
            final Authentication authentication = Mockito.mock(Authentication.class);

            UserProfileDto user = UserProfileDto.builder()
                    .id(UUID.fromString(userId))
                    .userType(UserType.EXTERNAL)
                    .entraUser(EntraUserDto.builder()
                            .id(userId)
                            .firstName("John")
                            .lastName("Doe")
                            .fullName("John Doe")
                            .multiFirmUser(false)
                            .build())
                    .build();

            uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm form = new uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm();
            form.setConvertToMultiFirm(true);

            BindingResult bindingResult = Mockito.mock(BindingResult.class);
            when(bindingResult.hasErrors()).thenReturn(false);
            when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));

            // Simulate conversion failure
            Mockito.doThrow(new RuntimeException("Database error")).when(userService).convertToMultiFirmUser(userId);

            RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

            // When
            String result = userController.convertToMultiFirmPost(userId, form, bindingResult, session, authentication,
                    redirectAttributes, model);

            // Then
            assertThat(result).isEqualTo("convert-to-multi-firm/index");
            Object errorMessage = model.getAttribute("errorMessage");
            assertThat(errorMessage).isNotNull();
            assertThat(errorMessage.toString()).contains("Failed to convert user to multi-firm");
            assertThat(model.getAttribute("user")).isEqualTo(user);
        }

        @Test
        void convertToMultiFirmPost_withInternalUser_throwsException() {
            // Given
            final String userId = UUID.randomUUID().toString();
            final MockHttpSession session = new MockHttpSession();
            final Authentication authentication = Mockito.mock(Authentication.class);

            UserProfileDto user = UserProfileDto.builder()
                    .id(UUID.fromString(userId))
                    .userType(UserType.INTERNAL) // Internal user should not be convertible
                    .entraUser(EntraUserDto.builder()
                            .id(userId)
                            .firstName("John")
                            .lastName("Doe")
                            .multiFirmUser(false)
                            .build())
                    .build();

            uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm form = new uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm();
            form.setConvertToMultiFirm(true);

            BindingResult bindingResult = Mockito.mock(BindingResult.class);
            when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));

            RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

            // When & Then
            RuntimeException exception = assertThrows(RuntimeException.class,
                    () -> userController.convertToMultiFirmPost(userId, form, bindingResult, session, authentication,
                            redirectAttributes, model));
            assertThat(exception.getMessage()).contains("Only external users can be converted to multi-firm users");

            // Verify conversion was never attempted
            verify(userService, never()).convertToMultiFirmUser(anyString());
            verify(eventService, never()).logEvent(any());
        }

        @Test
        void convertToMultiFirmPost_withAlreadyMultiFirmUser_redirectsWithError() {
            // Given
            final String userId = UUID.randomUUID().toString();
            final MockHttpSession session = new MockHttpSession();
            final Authentication authentication = Mockito.mock(Authentication.class);

            UserProfileDto user = UserProfileDto.builder()
                    .id(UUID.fromString(userId))
                    .userType(UserType.EXTERNAL)
                    .entraUser(EntraUserDto.builder()
                            .id(userId)
                            .firstName("Jane")
                            .lastName("Smith")
                            .multiFirmUser(true) // Already a multi-firm user
                            .build())
                    .build();

            uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm form = new uk.gov.justice.laa.portal.landingpage.forms.ConvertToMultiFirmForm();
            form.setConvertToMultiFirm(true);

            BindingResult bindingResult = Mockito.mock(BindingResult.class);
            when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));

            RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

            // When
            String result = userController.convertToMultiFirmPost(userId, form, bindingResult, session, authentication,
                    redirectAttributes, model);

            // Then
            assertThat(result).isEqualTo("redirect:/admin/users/manage/" + userId);
            assertThat(redirectAttributes.getFlashAttributes().get("errorMessage"))
                    .isEqualTo("This user is already a multi-firm user");

            // Verify conversion was never attempted
            verify(userService, never()).convertToMultiFirmUser(anyString());
            verify(eventService, never()).logEvent(any());
        }
    }

    @Nested
    class FirmTypeFilteringTests {

        @Test
        public void testEditUserRolesPassesCorrectFirmTypeForChambersUser() {
            UUID userId = UUID.randomUUID();
            MockHttpSession testSession = new MockHttpSession();
            testSession.setAttribute("selectedApps", List.of("app-id-1"));
            FirmDto chambersFirm = FirmDto.builder().id(UUID.randomUUID()).name("Chambers Firm")
                    .type(FirmType.CHAMBERS).build();
            UserProfileDto user = UserProfileDto.builder()
                    .id(userId)
                    .userType(UserType.EXTERNAL)
                    .firm(chambersFirm)
                    .build();

            AppRoleDto chambersRole1 = AppRoleDto.builder()
                    .id(UUID.randomUUID().toString())
                    .name("Chambers Role 1")
                    .build();

            AppRoleDto chambersRole2 = AppRoleDto.builder()
                    .id(UUID.randomUUID().toString())
                    .name("Chambers Role 2").build();

            AppDto appDto = AppDto.builder().id("app-id-1").name("Test App").build();
            when(userService.getUserProfileById(userId.toString())).thenReturn(Optional.of(user));
            when(userService.getAppRolesByAppIdAndUserType("app-id-1", UserType.EXTERNAL, FirmType.CHAMBERS))
                    .thenReturn(List.of(chambersRole1, chambersRole2));
            when(loginService.getCurrentProfile(authentication))
                    .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
            when(roleAssignmentService.filterRoles(any(), any())).thenReturn(List.of(chambersRole1, chambersRole2));
            when(userService.getUserAppRolesByUserId(userId.toString())).thenReturn(List.of());
            when(userService.getAppByAppId("app-id-1")).thenReturn(Optional.of(appDto));
            RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
            String view = userController.editUserRoles(userId.toString(), 0, new RolesForm(), null, authentication,
                    model, testSession, redirectAttributes);

            assertThat(view).isEqualTo("edit-user-roles");
            verify(userService).getAppRolesByAppIdAndUserType("app-id-1", UserType.EXTERNAL, FirmType.CHAMBERS);
        }

        @Test
        public void testEditUserRolesPassesCorrectFirmTypeForAdvocateUser() {
            UUID userId = UUID.randomUUID();
            MockHttpSession testSession = new MockHttpSession();
            testSession.setAttribute("selectedApps", List.of("app-id-1"));
            FirmDto advocateFirm = FirmDto.builder().id(UUID.randomUUID()).name("Advocate Firm").type(FirmType.ADVOCATE)
                    .build();
            UserProfileDto user = UserProfileDto.builder()
                    .id(userId)
                    .userType(UserType.EXTERNAL)
                    .firm(advocateFirm)
                    .build();

            AppRoleDto advocateRole1 = AppRoleDto.builder()
                    .id(UUID.randomUUID().toString())
                    .name("Advocate Role 1")
                    .build();

            AppRoleDto advocateRole2 = AppRoleDto.builder()
                    .id(UUID.randomUUID().toString())
                    .name("Advocate Role 2")
                    .build();

            AppDto appDto = AppDto.builder().id("app-id-1").name("Test App").build();
            when(userService.getUserProfileById(userId.toString())).thenReturn(Optional.of(user));
            when(userService.getAppRolesByAppIdAndUserType("app-id-1", UserType.EXTERNAL, FirmType.ADVOCATE))
                    .thenReturn(List.of(advocateRole1, advocateRole2));
            when(loginService.getCurrentProfile(authentication))
                    .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
            when(roleAssignmentService.filterRoles(any(), any())).thenReturn(List.of(advocateRole1, advocateRole2));
            when(userService.getUserAppRolesByUserId(userId.toString())).thenReturn(List.of());
            when(userService.getAppByAppId("app-id-1")).thenReturn(Optional.of(appDto));

            RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
            String view = userController.editUserRoles(userId.toString(), 0, new RolesForm(), null, authentication,
                    model, testSession, redirectAttributes);

            assertThat(view).isEqualTo("edit-user-roles");
            verify(userService).getAppRolesByAppIdAndUserType("app-id-1", UserType.EXTERNAL, FirmType.ADVOCATE);
        }

        @Test
        public void testEditUserRolesPassesNullFirmTypeWhenUserHasNoFirm() {
            UUID userId = UUID.randomUUID();
            MockHttpSession testSession = new MockHttpSession();
            testSession.setAttribute("selectedApps", List.of("app-id-1"));

            UserProfileDto user = UserProfileDto.builder()
                    .id(userId)
                    .userType(UserType.EXTERNAL)
                    .firm(null)
                    .build();

            AppRoleDto unrestrictedRole1 = AppRoleDto.builder()
                    .id(UUID.randomUUID().toString())
                    .name("Unrestricted Role 1")
                    .build();

            AppRoleDto unrestrictedRole2 = AppRoleDto.builder()
                    .id(UUID.randomUUID().toString())
                    .name("Unrestricted Role 2")
                    .build();

            AppDto appDto = AppDto.builder().id("app-id-1").name("Test App").build();

            when(userService.getUserProfileById(userId.toString())).thenReturn(Optional.of(user));
            when(userService.getAppRolesByAppIdAndUserType("app-id-1", UserType.EXTERNAL, null))
                    .thenReturn(List.of(unrestrictedRole1, unrestrictedRole2));
            when(loginService.getCurrentProfile(authentication))
                    .thenReturn(UserProfile.builder().appRoles(new HashSet<>()).build());
            when(roleAssignmentService.filterRoles(any(), any()))
                    .thenReturn(List.of(unrestrictedRole1, unrestrictedRole2));
            when(userService.getUserAppRolesByUserId(userId.toString())).thenReturn(List.of());
            when(userService.getAppByAppId("app-id-1")).thenReturn(Optional.of(appDto));

            RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
            String view = userController.editUserRoles(userId.toString(), 0, new RolesForm(), null, authentication,
                    model, testSession, redirectAttributes);

            assertThat(view).isEqualTo("edit-user-roles");
            verify(userService).getAppRolesByAppIdAndUserType("app-id-1", UserType.EXTERNAL, null);
        }

        @Test
        public void testEditUserRoles_shouldFilterRolesInMainRolesAttribute() {
            // Given
            MockHttpSession testSession = new MockHttpSession();

            AppDto ccmsApp = new AppDto();
            ccmsApp.setId(UUID.randomUUID().toString());
            ccmsApp.setName("Apply for civil legal aid using CCMS");

            testSession.setAttribute("selectedApps", List.of(ccmsApp.getId()));

            List<AppRoleDto> roles = List.of(
                    createAppRoleDto(UUID.randomUUID().toString(), "CCMS Role 1", "XXCCMS_FIRM_ADMIN"),
                    createAppRoleDto(UUID.randomUUID().toString(), "Non-CCMS Role", null),
                    createAppRoleDto(UUID.randomUUID().toString(), "CCMS Role 2", "XXCCMS_ADVOCATE"));
            UUID userId = UUID.randomUUID();
            UserProfileDto user = UserProfileDto.builder()
                    .id(userId)
                    .userType(UserType.EXTERNAL)
                    .build();

            when(userService.getUserProfileById(userId.toString())).thenReturn(Optional.of(user));
            when(userService.getAppRolesByAppIdAndUserType(ccmsApp.getId(), UserType.EXTERNAL, null)).thenReturn(roles);
            when(userService.getUserAppRolesByUserId(userId.toString())).thenReturn(List.of());
            when(userService.getAppByAppId(ccmsApp.getId())).thenReturn(Optional.of(ccmsApp));
            when(loginService.getCurrentProfile(authentication)).thenReturn(createUserProfile());
            when(roleAssignmentService.filterRoles(any(), any())).thenReturn(roles);

            // When
            RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
            String view = userController.editUserRoles(userId.toString(), 0, new RolesForm(), null, authentication,
                    model, testSession, redirectAttributes);

            // Then
            assertThat(view).isEqualTo("edit-user-roles");
            assertThat(model.getAttribute("isCcmsApp")).isEqualTo(true);

            @SuppressWarnings("unchecked")
            List<AppRoleViewModel> rolesInModel = (List<AppRoleViewModel>) model.getAttribute("roles");
            assertThat(rolesInModel).hasSize(2); // Only 2 CCMS roles
            assertThat(rolesInModel.stream().map(AppRoleViewModel::getName))
                    .containsExactlyInAnyOrder("CCMS Role 1", "CCMS Role 2");

            Model sessionModel = (Model) testSession.getAttribute("editProfileUserRolesModel");
            @SuppressWarnings("unchecked")
            List<AppRoleViewModel> sessionRoles = (List<AppRoleViewModel>) sessionModel.getAttribute("roles");
            assertThat(sessionRoles).hasSize(2); // Session should also have filtered roles
            assertThat(sessionRoles.stream().map(AppRoleViewModel::getName))
                    .containsExactlyInAnyOrder("CCMS Role 1", "CCMS Role 2");
        }

        @Test
        public void testGrantAccessEditUserRolesPassesCorrectFirmTypeForLegalServicesProviderUser() {
            UUID userId = UUID.randomUUID();
            MockHttpSession testSession = new MockHttpSession();
            testSession.setAttribute("grantAccessSelectedApps", List.of("app-id-1"));

            FirmDto lspFirm = FirmDto.builder().id(UUID.randomUUID()).name("LSP Firm")
                    .type(FirmType.LEGAL_SERVICES_PROVIDER).build();
            UserProfileDto user = UserProfileDto.builder()
                    .id(userId)
                    .userType(UserType.EXTERNAL)
                    .firm(lspFirm)
                    .build();

            AppRoleDto lspRole1 = AppRoleDto.builder()
                    .id(UUID.randomUUID().toString())
                    .name("LSP Role 1")
                    .build();

            AppRoleDto lspRole2 = AppRoleDto.builder()
                    .id(UUID.randomUUID().toString())
                    .name("LSP Role 2")
                    .build();

            AppDto appDto = AppDto.builder().id("app-id-1").name("Test App").build();

            Model model = new ExtendedModelMap();
            when(userService.getUserProfileById(userId.toString())).thenReturn(Optional.of(user));
            when(userService.getAppRolesByAppIdAndUserType("app-id-1", UserType.EXTERNAL,
                    FirmType.LEGAL_SERVICES_PROVIDER))
                    .thenReturn(List.of(lspRole1, lspRole2));
            when(loginService.getCurrentProfile(authentication))
                    .thenReturn(UserProfile.builder().id(UUID.randomUUID()).appRoles(new HashSet<>()).build());
            when(roleAssignmentService.filterRoles(any(), any())).thenReturn(List.of(lspRole1, lspRole2));
            when(userService.getUserAppRolesByUserId(userId.toString())).thenReturn(List.of());
            when(userService.getAppByAppId("app-id-1")).thenReturn(Optional.of(appDto));
            when(accessControlService.canAssignExternalAppRoles(userId.toString())).thenReturn(true);

            String view = userController.grantAccessEditUserRoles(userId.toString(), 0, new RolesForm(), authentication,
                    model, testSession, redirectAttributes);

            assertThat(view).isEqualTo("grant-access-user-roles");
            verify(userService).getAppRolesByAppIdAndUserType("app-id-1", UserType.EXTERNAL,
                    FirmType.LEGAL_SERVICES_PROVIDER);
        }

        @Test
        public void testGrantAccessEditUserRolesPassesCorrectFirmTypeForInternalUser() {
            UUID userId = UUID.randomUUID();
            MockHttpSession testSession = new MockHttpSession();
            testSession.setAttribute("grantAccessSelectedApps", List.of("app-id-1"));

            UserProfileDto user = UserProfileDto.builder()
                    .id(userId)
                    .userType(UserType.INTERNAL)
                    .firm(null)
                    .build();

            AppRoleDto internalRole1 = AppRoleDto.builder()
                    .id(UUID.randomUUID().toString())
                    .name("Internal Role1")
                    .build();

            AppRoleDto internalRole2 = AppRoleDto.builder()
                    .id(UUID.randomUUID().toString())
                    .name("Internal Role2")
                    .build();

            AppDto appDto = AppDto.builder().id("app-id-1").name("Test App").build();

            Model model = new ExtendedModelMap();
            when(userService.getUserProfileById(userId.toString())).thenReturn(Optional.of(user));
            when(userService.getAppRolesByAppIdAndUserType("app-id-1", UserType.INTERNAL, null))
                    .thenReturn(List.of(internalRole1, internalRole2));
            when(loginService.getCurrentProfile(authentication))
                    .thenReturn(UserProfile.builder().id(UUID.randomUUID()).appRoles(new HashSet<>()).build());
            when(roleAssignmentService.filterRoles(any(), any())).thenReturn(List.of(internalRole1, internalRole2));
            when(userService.getUserAppRolesByUserId(userId.toString())).thenReturn(List.of());
            when(userService.getAppByAppId("app-id-1")).thenReturn(Optional.of(appDto));
            when(accessControlService.canAssignInternalAppRoles(userId.toString())).thenReturn(true);

            String view = userController.grantAccessEditUserRoles(userId.toString(), 0, new RolesForm(), authentication,
                    model, testSession, redirectAttributes);

            assertThat(view).isEqualTo("grant-access-user-roles");
            verify(userService).getAppRolesByAppIdAndUserType("app-id-1", UserType.INTERNAL, null);
        }

        @Test
        void grantAccessEditUserRoles_userNotAllowedToAssignExternalRoles() {
            // Given
            String userId = "550e8400-e29b-41d4-a716-446655440003";
            UserProfileDto user = UserProfileDto.builder().userType(UserType.EXTERNAL).build();
            user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));

            MockHttpSession testSession = new MockHttpSession();
            // No apps in session, and user has no apps

            when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
            when(loginService.getCurrentProfile(authentication))
                    .thenReturn(UserProfile.builder().id(UUID.randomUUID()).appRoles(new HashSet<>()).build());
            when(accessControlService.canAssignExternalAppRoles(any())).thenReturn(false);

            // When
            String view = userController.grantAccessEditUserRoles(userId, 0, new RolesForm(), authentication, model,
                    testSession, redirectAttributes);

            // Then
            assertThat(view).isEqualTo("redirect:/admin/users/manage/" + userId);

        }

        @Test
        void grantAccessEditUserRoles_userNotAllowedToAssignInternalRoles() {
            // Given
            String userId = "550e8400-e29b-41d4-a716-446655440003";
            UserProfileDto user = UserProfileDto.builder().userType(UserType.INTERNAL).build();
            user.setId(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));

            MockHttpSession testSession = new MockHttpSession();
            // No apps in session, and user has no apps

            when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));
            when(loginService.getCurrentProfile(authentication))
                    .thenReturn(UserProfile.builder().id(UUID.randomUUID()).appRoles(new HashSet<>()).build());
            when(accessControlService.canAssignInternalAppRoles(any())).thenReturn(false);

            // When
            String view = userController.grantAccessEditUserRoles(userId, 0, new RolesForm(), authentication, model,
                    testSession, redirectAttributes);

            // Then
            assertThat(view).isEqualTo("redirect:/admin/users/manage/" + userId);

        }
    }

    @Nested
    class FirmReassignmentPageTests {

        @Test
        public void showFirmReassignmentPage_withError() {
            String userId = UUID.randomUUID().toString();
            UUID selectedFirmId = UUID.randomUUID();

            FirmDto firm = FirmDto.builder().name("firmOne").id(selectedFirmId).build();

            UserProfileDto user = UserProfileDto.builder()
                    .id(UUID.fromString(userId))
                    .userType(UserType.EXTERNAL)
                    .firm(firm)
                    .entraUser(EntraUserDto.builder()
                            .id(userId)
                            .firstName("Jane")
                            .lastName("Smith")
                            .multiFirmUser(false)
                            .build())
                    .build();

            when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));

            // When
            String result = userController.showFirmReassignmentPage(userId, selectedFirmId.toString(), "firmOne",
                    "reassign", model,
                    redirectAttributes);

            assertThat(model.getAttribute("errorMessage")).isEqualTo("An error occurred while loading the page");
            assertThat(result).isEqualTo("errors/error-generic");
        }

        @Test
        public void showFirmReassignmentPage() {
            String userId = UUID.randomUUID().toString();
            UUID selectedFirmId = UUID.randomUUID();

            FirmDto firm = FirmDto.builder().name("firmOne").id(selectedFirmId).build();
            AppRoleDto appRoleDto = AppRoleDto.builder().app(AppDto.builder().enabled(true).build()).build();

            UserProfileDto user = UserProfileDto.builder()
                    .id(UUID.fromString(userId))
                    .userType(UserType.EXTERNAL)
                    .firm(firm)
                    .appRoles(List.of(appRoleDto))
                    .entraUser(EntraUserDto.builder()
                            .id(userId)
                            .firstName("Jane")
                            .lastName("Smith")
                            .multiFirmUser(false)
                            .build())
                    .build();

            when(userService.getUserProfileById(userId)).thenReturn(Optional.of(user));

            RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

            // When
            String result = userController.showFirmReassignmentPage(userId, selectedFirmId.toString(), "firmOne",
                    "reassign", model,
                    redirectAttributes);

            assertThat(redirectAttributes.getFlashAttributes().get("errorMessage"))
                    .isEqualTo("All app assignments must be removed before assigning a different firm to the account");
            assertThat(model.getAttribute("errorMessage"))
                    .isEqualTo("All app assignments must be removed before assigning a different firm to the account");
            assertThat(result).isEqualTo("redirect:/admin/users/manage/" + userId);
        }

        @Test
        void resendActivationEmail_whenSuccess() {
            UUID userId = UUID.randomUUID();

            TechServicesApiResponse<SendUserVerificationEmailResponse> successResponse = TechServicesApiResponse
                    .success(
                            SendUserVerificationEmailResponse.builder()
                                    .message("Verification email sent successfully")
                                    .build());

            when(userService.sendVerificationEmail(userId.toString())).thenReturn(successResponse);
            when(accessControlService.canSendVerificationEmail(userId.toString())).thenReturn(true);

            RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

            // when
            String view = userController.resendActivationEmail(userId, redirectAttributes);

            // then
            assertThat(view).isEqualTo("redirect:/admin/users/manage/" + userId);
            assertThat(redirectAttributes.getFlashAttributes())
                    .extractingByKey("successMessage")
                    .isEqualTo("Verification email sent successfully");
        }

        @Test
        void resendActivationEmail_whenError() {
            UUID userId = UUID.randomUUID();

            TechServicesApiResponse<SendUserVerificationEmailResponse> errorResponse = mock(
                    TechServicesApiResponse.class, RETURNS_DEEP_STUBS);

            when(errorResponse.isSuccess()).thenReturn(false);
            when(errorResponse.getError().getMessage())
                    .thenReturn("Failed to generate and send activation code via email.");

            when(userService.sendVerificationEmail(userId.toString())).thenReturn(errorResponse);
            when(accessControlService.canSendVerificationEmail(userId.toString())).thenReturn(true);

            RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

            // when
            String view = userController.resendActivationEmail(userId, redirectAttributes);

            // then
            assertThat(view).isEqualTo("redirect:/admin/users/manage/" + userId);
            assertThat(redirectAttributes.getFlashAttributes()).containsKey("errorMessage");
            assertThat(redirectAttributes.getFlashAttributes().get("errorMessage"))
                    .isEqualTo("Failed to generate and send activation code via email.");
        }

    }

    @Nested
    class AddUserCreated {

        @Test
        void addUserCreated_whenUserInSession_returnsConfirmationView() {
            // Given
            MockHttpSession testSession = new MockHttpSession();
            EntraUserDto user = new EntraUserDto();
            user.setFirstName("Jane");
            user.setLastName("Smith");
            testSession.setAttribute("user", user);
            testSession.setAttribute("isMultiFirmUser", false);

            UserProfileDto userProfile = new UserProfileDto();
            testSession.setAttribute("userProfile", userProfile);

            // When
            String view = userController.addUserCreated(model, testSession);

            // Then
            assertThat(view).isEqualTo("add-user-created");
            assertThat(testSession.getAttribute("user")).isNull();
            assertThat(testSession.getAttribute("userProfile")).isNull();
            assertThat(testSession.getAttribute("isMultiFirmUser")).isNull();
        }

        @Test
        void addUserCreated_whenNoUserInSession_redirectsToUsers() {
            // Given
            MockHttpSession testSession = new MockHttpSession();
            testSession.setAttribute("userProfile", new UserProfileDto());
            testSession.setAttribute("firmSearchForm", new FirmSearchForm());
            testSession.setAttribute("createUserDetailsModel", model);
            testSession.setAttribute("isUserManager", true);
            testSession.setAttribute("isMultiFirmUser", true);
            testSession.setAttribute("createUserFlowStage", "user/create/check-answers");

            // When
            String view = userController.addUserCreated(model, testSession);

            // Then
            assertThat(view).isEqualTo("redirect:/admin/users");
            assertThat(testSession.getAttribute("userProfile")).isNull();
            assertThat(testSession.getAttribute("firmSearchForm")).isNull();
            assertThat(testSession.getAttribute("createUserDetailsModel")).isNull();
            assertThat(testSession.getAttribute("isUserManager")).isNull();
            assertThat(testSession.getAttribute("isMultiFirmUser")).isNull();
            assertThat(testSession.getAttribute("createUserFlowStage")).isNull();
        }
    }

    // =========================================================================
    // reactivateUserInitGet
    // =========================================================================
    @Nested
    @DisplayName("GET /users/manage/{id}/activate-init")
    class ReactivateUserInitGetTests {

        @Test
        @DisplayName("Should populate model attributes, clear session form, and return enable-user-initiation view")
        void shouldReturnEnableUserInitiationView() {
            EntraUserDto entraUserDto = EntraUserDto.builder().id(USER_ID).firstName("Jane").lastName("Smith").fullName("Jane Smith").build();
            EntraUser currentEntraUser = EntraUser.builder().id(CURRENT_USER_UUID).firstName("Jane").lastName("Smith").build();
            when(userService.getEntraUserById(USER_ID)).thenReturn(Optional.of(entraUserDto));
            when(loginService.getCurrentEntraUser(authentication)).thenReturn(currentEntraUser);
            when(userService.isInternal(CURRENT_USER_UUID)).thenReturn(true);

            String viewName = userController.reactivateUserInitGet(
                    USER_ID, model, session, REFERER, PROFILE_ID, authentication
            );

            assertThat(viewName).isEqualTo("enable-user-initiation");
            verify(session).removeAttribute(SESSION_ATTR_FORM);
            assertThat(model.getAttribute("user")).isEqualTo(entraUserDto);
            assertThat(model.getAttribute("profileId")).isEqualTo(PROFILE_ID);
            assertThat(model.getAttribute("referer")).isEqualTo(REFERER);
            assertThat(model.getAttribute("isInternalActor")).isEqualTo(true);
            assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Reactivate User - Jane Smith");
            assertThat(model.containsAttribute("cancelPath")).isTrue();
        }

        @Test
        @DisplayName("Should throw NoSuchElementException when user not found")
        void shouldThrowExceptionWhenUserNotFound() {
            when(userService.getEntraUserById(USER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> userController.reactivateUserInitGet(
                    USER_ID, model, session, REFERER, PROFILE_ID, authentication
            )).isInstanceOf(NoSuchElementException.class);

            verify(session).removeAttribute(SESSION_ATTR_FORM);
        }
    }

    // =========================================================================
    // reactivateUserInitPost
    // =========================================================================
    @Nested
    @DisplayName("POST /users/manage/{id}/activate-init")
    class ReactivateUserInitPostTests {

        @Test
        @DisplayName("Should populate model with existing session form when present")
        void shouldPopulateModelWithSessionFormWhenPresent() {
            DelegateReactivateUserCommentForm sessionForm = new DelegateReactivateUserCommentForm();
            sessionForm.setComment("Existing reactivate note");

            EntraUserDto entraUserDto = EntraUserDto.builder()
                    .firstName("Jane")
                    .lastName("Smith")
                    .fullName("Jane Smith")
                    .build();
            when(userService.getEntraUserById(USER_ID)).thenReturn(Optional.of(entraUserDto));
            when(session.getAttribute(SESSION_ATTR_FORM)).thenReturn(sessionForm);

            String viewName = userController.reactivateUserInitPost(
                    USER_ID, authentication, model, session, REFERER, PROFILE_ID
            );

            assertThat(viewName).isEqualTo("enable-user-reason");
            assertThat(model.getAttribute("user")).isEqualTo(entraUserDto);
            assertThat(model.getAttribute("profileId")).isEqualTo(PROFILE_ID);
            assertThat(model.getAttribute("referer")).isEqualTo(REFERER);
            assertThat(model.getAttribute("delegateReactivateUserCommentForm")).isEqualTo(sessionForm);
            assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Reactivate User Success - Jane Smith");
        }

        @Test
        @DisplayName("Should instantiate new form when session form is absent")
        void shouldInstantiateNewFormWhenSessionFormIsAbsent() {
            EntraUserDto entraUserDto = EntraUserDto.builder().firstName("Jane").lastName("Smith").build();
            when(userService.getEntraUserById(USER_ID)).thenReturn(Optional.of(entraUserDto));
            when(session.getAttribute(SESSION_ATTR_FORM)).thenReturn(null);

            String viewName = userController.reactivateUserInitPost(
                    USER_ID, authentication, model, session, REFERER, PROFILE_ID
            );

            assertThat(viewName).isEqualTo("enable-user-reason");
            assertThat(model.getAttribute("delegateReactivateUserCommentForm"))
                    .isInstanceOf(DelegateReactivateUserCommentForm.class);
        }
    }

    // =========================================================================
    // reactivateUserCommentsGet
    // =========================================================================
    @Nested
    @DisplayName("GET /users/manage/{id}/activate-comments")
    class ReactivateUserCommentsGetTests {

        @Test
        @DisplayName("Should return enable-user-reason view with form from session")
        void shouldReturnEnableUserReasonView() {
            EntraUserDto entraUserDto = EntraUserDto.builder().firstName("Jane").lastName("Smith").fullName("Jane Smith").build();
            DelegateReactivateUserCommentForm sessionForm = new DelegateReactivateUserCommentForm();
            sessionForm.setComment("Prior reason");

            when(userService.getEntraUserById(USER_ID)).thenReturn(Optional.of(entraUserDto));
            when(session.getAttribute(SESSION_ATTR_FORM)).thenReturn(sessionForm);

            String viewName = userController.reactivateUserCommentsGet(
                    USER_ID, model, session, REFERER, PROFILE_ID
            );

            assertThat(viewName).isEqualTo("enable-user-reason");
            assertThat(model.getAttribute("user")).isEqualTo(entraUserDto);
            assertThat(model.getAttribute("delegateReactivateUserCommentForm")).isEqualTo(sessionForm);
            assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Reactivate User Success - Jane Smith");
        }
    }

    // =========================================================================
    // reactivateUserCommentsPost
    // =========================================================================
    @Nested
    @DisplayName("POST /users/manage/{id}/activate-comments")
    class ReactivateUserCommentsPostTests {

        @Test
        @DisplayName("Should store form in session and navigate to check-answers on valid submission")
        void shouldProceedToCheckAnswersOnSuccess() {
            DelegateReactivateUserCommentForm form = new DelegateReactivateUserCommentForm();
            form.setComment("Valid reactivation justification comment.");
            BindingResult bindingResult = new BeanPropertyBindingResult(form, "delegateReactivateUserCommentForm");

            EntraUserDto entraUserDto = EntraUserDto.builder().firstName("Jane").lastName("Smith").fullName("Jane Smith").build();
            when(userService.getEntraUserById(USER_ID)).thenReturn(Optional.of(entraUserDto));

            String viewName = userController.reactivateUserCommentsPost(
                    USER_ID, form, bindingResult, model, session, REFERER, PROFILE_ID
            );

            assertThat(viewName).isEqualTo("enable-user-check-answers");
            verify(session).setAttribute(SESSION_ATTR_FORM, form);
            assertThat(model.getAttribute("user")).isEqualTo(entraUserDto);
            assertThat(model.getAttribute("delegateReactivateUserCommentForm")).isEqualTo(form);
            assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Reactivate User Success - Jane Smith");
        }

        @Test
        @DisplayName("Should return to reason form and set error attributes when validation fails")
        void shouldReturnToReasonFormWhenValidationErrorsPresent() {
            DelegateReactivateUserCommentForm form = new DelegateReactivateUserCommentForm();
            form.setComment("Short");
            BindingResult bindingResult = new BeanPropertyBindingResult(form, "delegateReactivateUserCommentForm");
            bindingResult.rejectValue("comment", "Size", "Too short");

            EntraUserDto entraUserDto = EntraUserDto.builder().firstName("Jane").lastName("Smith").build();
            when(userService.getEntraUserById(USER_ID)).thenReturn(Optional.of(entraUserDto));

            String viewName = userController.reactivateUserCommentsPost(
                    USER_ID, form, bindingResult, model, session, REFERER, PROFILE_ID
            );

            assertThat(viewName).isEqualTo("enable-user-reason");
            verify(session, never()).setAttribute(eq(SESSION_ATTR_FORM), any());
            assertThat(model.getAttribute("errorMessage")).isEqualTo("Please provide reason for reactivating the user");
            assertThat(bindingResult.hasFieldErrors("comment")).isTrue();
            assertThat(bindingResult.getFieldError("comment").getDefaultMessage())
                    .isEqualTo("Too short");
        }
    }

    // =========================================================================
    // enableUserCheckAnswersGet
    // =========================================================================
    @Nested
    @DisplayName("GET /users/manage/{id}/activate-check-answers")
    class EnableUserCheckAnswersGetTests {

        @Test
        @DisplayName("Should populate model and return enable-user-check-answers view when session form exists")
        void shouldReturnCheckAnswersViewWhenSessionExists() {
            DelegateReactivateUserCommentForm form = new DelegateReactivateUserCommentForm();
            form.setComment("Reactivation details confirmed.");

            EntraUserDto entraUserDto = EntraUserDto.builder().firstName("Jane").lastName("Smith").fullName("Jane Smith").build();
            when(userService.getEntraUserById(USER_ID)).thenReturn(Optional.of(entraUserDto));
            when(session.getAttribute(SESSION_ATTR_FORM)).thenReturn(form);

            String viewName = userController.enableUserCheckAnswersGet(
                    USER_ID, model, session, REFERER, PROFILE_ID
            );

            assertThat(viewName).isEqualTo("enable-user-check-answers");
            assertThat(model.getAttribute("user")).isEqualTo(entraUserDto);
            assertThat(model.getAttribute("delegateReactivateUserCommentForm")).isEqualTo(form);
            assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Reactivate User Success - Jane Smith");
        }

        @Test
        @DisplayName("Should throw ResponseStatusException (404) when form is missing from session")
        void shouldThrow404WhenSessionFormIsMissing() {
            EntraUserDto entraUserDto = EntraUserDto.builder().firstName("Jane").lastName("Smith").build();
            when(userService.getEntraUserById(USER_ID)).thenReturn(Optional.of(entraUserDto));
            when(session.getAttribute(SESSION_ATTR_FORM)).thenReturn(null);

            assertThatThrownBy(() -> userController.enableUserCheckAnswersGet(
                    USER_ID, model, session, REFERER, PROFILE_ID
            )).isInstanceOf(ResponseStatusException.class)
                    .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(404));
        }
    }

    // =========================================================================
    // enableUserCheckAnswersPost
    // =========================================================================
    @Nested
    @DisplayName("POST /users/manage/{id}/activate-check-answers")
    class EnableUserCheckAnswersPostTests {

        @Test
        @DisplayName("Should execute enableUser service call, clear session, and return completed view")
        void shouldCompleteUserReactivation() {
            DelegateReactivateUserCommentForm form = new DelegateReactivateUserCommentForm();
            form.setComment("Final confirmed reason.");
            EntraUserDto entraUserDto = EntraUserDto.builder().id(USER_ID).firstName("Jane").lastName("Smith").fullName("Jane Smith").build();
            EntraUser currentEntraUser = EntraUser.builder().id(CURRENT_USER_UUID).firstName("Jane").lastName("Smith").build();

            when(userService.getEntraUserById(USER_ID)).thenReturn(Optional.of(entraUserDto));
            when(loginService.getCurrentEntraUser(authentication)).thenReturn(currentEntraUser);
            when(session.getAttribute(SESSION_ATTR_FORM)).thenReturn(form);

            String viewName = userController.enableUserCheckAnswersPost(
                    USER_ID, authentication, model, session, REFERER, PROFILE_ID
            );

            assertThat(viewName).isEqualTo("enable-user-completed");
            verify(userAccountStatusService).enableUser(
                    UUID.fromString(USER_ID),
                    CURRENT_USER_UUID,
                    "Final confirmed reason."
            );
            verify(session).removeAttribute(SESSION_ATTR_FORM);
            assertThat(model.getAttribute("user")).isEqualTo(entraUserDto);
            assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Reactivate User Success - Jane Smith");
        }

        @Test
        @DisplayName("Should throw ResponseStatusException (404) on submission when form is missing from session")
        void shouldThrow404WhenFormMissingOnSubmit() {
            EntraUserDto entraUserDto = EntraUserDto.builder().id(USER_ID).firstName("Jane").lastName("Smith").build();
            EntraUser currentEntraUser = EntraUser.builder().firstName("Jane").lastName("Smith").build();
            when(userService.getEntraUserById(USER_ID)).thenReturn(Optional.of(entraUserDto));
            when(loginService.getCurrentEntraUser(authentication)).thenReturn(currentEntraUser);
            when(session.getAttribute(SESSION_ATTR_FORM)).thenReturn(null);

            assertThatThrownBy(() -> userController.enableUserCheckAnswersPost(
                    USER_ID, authentication, model, session, REFERER, PROFILE_ID
            )).isInstanceOf(ResponseStatusException.class)
                    .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(404));

            verify(userAccountStatusService, never()).enableUser(any(), any(), any());
            verify(session, never()).removeAttribute(anyString());
        }
    }

    @Nested
    class CreateUserViaDataApi {

        private final UUID firmId = UUID.randomUUID();
        private MockHttpSession apiSession;

        @BeforeEach
        void enableFlag() {
            lenient().when(dataApiFeatureFlagService.isCreateUserDataApiEnabled()).thenReturn(true);
            apiSession = new MockHttpSession();
        }

        private UserDetailsForm detailsForm() {
            UserDetailsForm form = new UserDetailsForm();
            form.setFirstName("First");
            form.setLastName("Last");
            form.setEmail("a@b.com");
            form.setUserManager(false);
            return form;
        }

        private BeanPropertyBindingResult bindingResult(Object form) {
            return new BeanPropertyBindingResult(form, "userDetailsForm");
        }

        private UserAccountSummaryView existingUser(boolean multiFirm) {
            return new UserAccountSummaryView(UUID.randomUUID().toString(), "a@b.com", "F", "L", null, multiFirm,
                    false, null, null, null, 1);
        }

        private void givenCompletedJourney(boolean multiFirm) {
            apiSession.setAttribute("user", EntraUserDto.builder().email("a@b.com").firstName("First")
                    .lastName("Last").build());
            apiSession.setAttribute("isUserManager", false);
            apiSession.setAttribute("isMultiFirmUser", multiFirm);
            apiSession.setAttribute("firm", FirmDto.builder().id(firmId).name("Firm").code("111").build());
            CurrentUserDto currentUser = new CurrentUserDto();
            currentUser.setName("tester");
            lenient().when(loginService.getCurrentUser(authentication)).thenReturn(currentUser);
        }

        @Test
        void postUser_existingEmailIsRejectedUsingApiOnly() {
            final UserDetailsForm form = detailsForm();
            apiSession.setAttribute("createUserDetailsModel", new ExtendedModelMap());
            when(emailValidationService.isValidEmailDomain("a@b.com")).thenReturn(true);
            when(createUserApiService.findUserByEmail("a@b.com")).thenReturn(Optional.of(existingUser(false)));

            BeanPropertyBindingResult result = bindingResult(form);
            String view = userController.postUser(form, result, apiSession, model);

            assertThat(view).isEqualTo("add-user-details");
            assertThat(result.getFieldError("email").getDefaultMessage()).isEqualTo("Email address already exists");
            verify(userService, never()).userExistsByEmail(anyString());
        }

        @Test
        void postUser_existingMultiFirmEmailKeepsMultiFirmMessage() {
            final UserDetailsForm form = detailsForm();
            apiSession.setAttribute("createUserDetailsModel", new ExtendedModelMap());
            when(emailValidationService.isValidEmailDomain("a@b.com")).thenReturn(true);
            when(createUserApiService.findUserByEmail("a@b.com")).thenReturn(Optional.of(existingUser(true)));

            BeanPropertyBindingResult result = bindingResult(form);
            userController.postUser(form, result, apiSession, model);

            assertThat(result.getFieldError("email").getDefaultMessage())
                    .isEqualTo("This email address is already registered as a multi-firm user");
        }

        @Test
        void postUser_apiBadRequestShowsNonTechnicalError() {
            final UserDetailsForm form = detailsForm();
            apiSession.setAttribute("createUserDetailsModel", new ExtendedModelMap());
            when(emailValidationService.isValidEmailDomain("a@b.com")).thenReturn(true);
            when(createUserApiService.findUserByEmail("a@b.com"))
                    .thenThrow(new UserDataApiClientException("Data API returned status 400", 400));

            BeanPropertyBindingResult result = bindingResult(form);
            String view = userController.postUser(form, result, apiSession, model);

            assertThat(view).isEqualTo("add-user-details");
            assertThat(result.getGlobalError().getDefaultMessage()).doesNotContain("400", "Data API");
        }

        @Test
        void postUser_apiServerErrorIsPropagatedToErrorHandler() {
            UserDetailsForm form = detailsForm();
            when(createUserApiService.findUserByEmail("a@b.com"))
                    .thenThrow(new UserDataApiClientException("Data API returned status 503", 503));

            assertThrows(UserDataApiClientException.class,
                    () -> userController.postUser(form, bindingResult(form), apiSession, model));
        }

        @Test
        void postUserMultiFirm_multiFirmUserStillSelectsFirm() {
            apiSession.setAttribute("user", new EntraUserDto());
            MultiFirmForm multiFirmForm = new MultiFirmForm();
            multiFirmForm.setMultiFirmUser(true);
            BindingResult bindingResult = Mockito.mock(BindingResult.class);

            String result = userController.postUserMultiFirm(multiFirmForm, bindingResult, apiSession, model);

            assertThat(result).isEqualTo("redirect:/admin/user/create/firm");
            assertThat(apiSession.getAttribute("isMultiFirmUser")).isEqualTo(true);
        }

        @Test
        void createUserFirm_doesNotOfferSkippingFirmSelectionToMultiFirmUsers() {
            apiSession.setAttribute("isMultiFirmUser", true);

            userController.createUserFirm(firmSearchForm, apiSession, model, 10);

            assertThat(model.getAttribute("showSkipFirmSelection")).isEqualTo(false);
        }

        @Test
        void postUserFirm_nameFallbackSearchesThroughApi() {
            FirmDto firm = FirmDto.builder().id(firmId).name("Test Firm").code("111").build();
            FirmSearchForm form = FirmSearchForm.builder().firmSearch("Test").build();
            when(createUserApiService.searchFirms("Test", 100)).thenReturn(List.of(firm));

            String view = userController.postUserFirm(form, Mockito.mock(BindingResult.class), apiSession, model);

            assertThat(view).isEqualTo("redirect:/admin/user/create/check-answers");
            assertThat(apiSession.getAttribute("firm")).isEqualTo(firm);
            verify(firmService, never()).getAllFirmsFromCache();
        }

        @Test
        void getUserCheckAnswers_withoutFirmReturnsToFirmSelection() {
            apiSession.setAttribute("user", new EntraUserDto());
            apiSession.setAttribute("isUserManager", false);

            String view = userController.getUserCheckAnswers(model, apiSession);

            assertThat(view).isEqualTo("redirect:/admin/user/create/firm");
        }

        @Test
        void addUserCheckAnswers_createsUserThroughApiOnly() {
            givenCompletedJourney(true);
            UUID entraOid = UUID.randomUUID();
            when(createUserApiService.createUser(any(EntraUserDto.class), any(FirmDto.class), eq(true)))
                    .thenReturn(new CreateUserAccountResponse(true, "ok", entraOid.toString(), UUID.randomUUID()));

            String view = userController.addUserCheckAnswers(apiSession, authentication, model);

            assertThat(view).isEqualTo("redirect:/admin/user/create/confirmation");
            assertThat(apiSession.getAttribute("firm")).isNull();
            assertThat(apiSession.getAttribute("user")).isNotNull();
            verify(userService, never()).createUser(any(), any(), anyBoolean(), anyString(), anyBoolean());
            ArgumentCaptor<CreateUserAuditEvent> audit = ArgumentCaptor.forClass(CreateUserAuditEvent.class);
            verify(eventService).logEvent(audit.capture());
            assertThat(audit.getValue().getDescription()).contains(entraOid.toString(), firmId.toString());
        }

        @Test
        void addUserCheckAnswers_conflictReturnsToDetailsWithoutCreatingOrAuditing() {
            givenCompletedJourney(false);
            when(createUserApiService.createUser(any(), any(), anyBoolean()))
                    .thenThrow(new UserDataApiClientException("Data API returned status 409", 409));

            String view = userController.addUserCheckAnswers(apiSession, authentication, model);

            assertThat(view).isEqualTo("redirect:/admin/user/create/details");
            assertThat(apiSession.getAttribute("user")).isNotNull();
            verify(eventService, never()).logEvent(any());
        }

        @Test
        void createUser_afterConflictShowsEmailErrorOnceAndKeepsEnteredDetails() {
            givenCompletedJourney(false);
            when(createUserApiService.createUser(any(), any(), anyBoolean()))
                    .thenThrow(new UserDataApiClientException("Data API returned status 409", 409));
            userController.addUserCheckAnswers(apiSession, authentication, model);

            Model detailsModel = new ExtendedModelMap();
            String view = userController.createUser(new UserDetailsForm(), apiSession, detailsModel);

            assertThat(view).isEqualTo("add-user-details");
            BindingResult errors = (BindingResult) detailsModel.getAttribute(
                    BindingResult.MODEL_KEY_PREFIX + "userDetailsForm");
            assertThat(errors.getFieldError("email").getDefaultMessage()).isEqualTo("Email address already exists");
            assertThat(((UserDetailsForm) detailsModel.getAttribute("userDetailsForm")).getEmail())
                    .isEqualTo("a@b.com");

            Model reloaded = new ExtendedModelMap();
            userController.createUser(new UserDetailsForm(), apiSession, reloaded);
            assertThat(reloaded.getAttribute(BindingResult.MODEL_KEY_PREFIX + "userDetailsForm")).isNull();
        }

        @Test
        void postUserFirm_withoutFirmSelectedIsRejected() {
            FirmSearchForm form = FirmSearchForm.builder().skipFirmSelection(true).build();
            BindingResult firmResult = bindingResult(form);

            String view = userController.postUserFirm(form, firmResult, apiSession, model);

            assertThat(view).isEqualTo("add-user-firm");
            assertThat(firmResult.hasFieldErrors("firmSearch")).isTrue();
        }

        @Test
        void addUserCheckAnswers_badRequestShowsInlineError() {
            givenCompletedJourney(false);
            when(createUserApiService.createUser(any(), any(), anyBoolean()))
                    .thenThrow(new UserDataApiClientException("Data API returned status 400", 400));

            String view = userController.addUserCheckAnswers(apiSession, authentication, model);

            assertThat(view).isEqualTo("add-user-check-answers");
            assertThat((String) model.getAttribute("errorMessage")).doesNotContain("400", "Data API");
            verify(eventService, never()).logEvent(any());
        }

        @Test
        void addUserCheckAnswers_otherApiFailuresAreLeftToTheErrorHandler() {
            givenCompletedJourney(false);
            when(createUserApiService.createUser(any(), any(), anyBoolean()))
                    .thenThrow(new UserDataApiClientException("Data API returned status 503", 503));

            assertThrows(UserDataApiClientException.class,
                    () -> userController.addUserCheckAnswers(apiSession, authentication, model));
            verify(eventService, never()).logEvent(any());
        }

        @Test
        void addUserCheckAnswers_withoutFirmReturnsToFirmSelectionWithoutCallingApi() {
            givenCompletedJourney(true);
            apiSession.removeAttribute("firm");

            String view = userController.addUserCheckAnswers(apiSession, authentication, model);

            assertThat(view).isEqualTo("redirect:/admin/user/create/firm");
            verify(createUserApiService, never()).createUser(any(), any(), anyBoolean());
        }

        @Test
        void addUserCreated_doesNotNeedProfile() {
            apiSession.setAttribute("user", EntraUserDto.builder().firstName("First").lastName("Last").build());
            apiSession.setAttribute("isMultiFirmUser", false);
            apiSession.setAttribute("isUserManager", false);

            String view = userController.addUserCreated(model, apiSession);

            assertThat(view).isEqualTo("add-user-created");
            assertThat(apiSession.getAttribute("user")).isNull();
            assertThat(apiSession.getAttribute("isUserManager")).isNull();
        }

        @Test
        void cancelUserCreation_doesNotCallTheApi() {
            givenCompletedJourney(false);

            userController.cancelUserCreation(apiSession);

            assertThat(apiSession.getAttribute("user")).isNull();
            assertThat(apiSession.getAttribute("isUserManager")).isNull();
            verifyNoInteractions(createUserApiService);
        }

        @Test
        void handleDataApiException_forbiddenRedirectsToNotAuthorised() {
            ModelAndView result = userController.handleDataApiException(new UserDataApiClientException("x", 403),
                    new MockHttpServletRequest("POST", "/admin/user/create/check-answers"));

            assertThat(((RedirectView) result.getView()).getUrl()).isEqualTo("/not-authorised");
        }

        @Test
        void handleDataApiException_notFoundShowsNotFoundPageForGetAndContextualPageForPost() {
            ModelAndView get = userController.handleDataApiException(
                    new UserDataApiClientException("x", 404), new MockHttpServletRequest("GET", "/admin/user/create/firm"));
            ModelAndView post = userController.handleDataApiException(
                    new UserDataApiClientException("x", 404), new MockHttpServletRequest("POST", "/admin/user/create/check-answers"));

            assertThat(get.getViewName()).isEqualTo("errors/error-404");
            assertThat(post.getViewName()).isEqualTo("errors/error-generic");
            assertThat(post.getModel().get("errorMessage").toString()).doesNotContain("404");
        }

        @Test
        void handleDataApiException_gatewayErrorsShowGenericErrorPage() {
            for (int status : new int[] {502, 503, 504}) {
                ModelAndView result = userController.handleDataApiException(
                        new UserDataApiClientException("raw https://internal/uri", status),
                        new MockHttpServletRequest("POST", "/admin/user/create/check-answers"));

                assertThat(result.getViewName()).isEqualTo("errors/error-generic");
                assertThat(result.getModel().get("errorMessage").toString()).doesNotContain("internal", "http");
            }
        }

        @Test
        void handleDataApiException_preservesRoleAssignmentFailureResponse() {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/portal/admin/users/manage/123/assign-roles");
            request.setContextPath("/portal");
            ModelAndView result = userController.handleDataApiException(new UserDataApiClientException("x", 503), request);

            assertThat(result.getStatus().value()).isEqualTo(503);
            assertThat(result.getModel().get("errorMessage").toString())
                    .contains("Check the user’s assigned roles before trying again");
        }

        @Test
        void handleClientAuthorizationRequired_redirectsToReauthenticate() {
            RedirectView result = userController.handleClientAuthorizationRequired(
                    new ClientAuthorizationRequiredException("azure"));

            assertThat(result.getUrl()).isEqualTo("/oauth2/authorization/azure");
        }
    }
}
