package uk.gov.justice.laa.portal.landingpage.controller;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;

import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.TemplateSpec;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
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
import uk.gov.justice.laa.portal.landingpage.dto.DeleteUserAttemptAuditEvent;
import uk.gov.justice.laa.portal.landingpage.dto.EntraUserDto;
import uk.gov.justice.laa.portal.landingpage.dto.FirmDto;
import uk.gov.justice.laa.portal.landingpage.dto.PaginatedAuditUsers;
import uk.gov.justice.laa.portal.landingpage.dto.PaginatedDeletedUsers;
import uk.gov.justice.laa.portal.landingpage.dto.ReinviteUserAuditEvent;
import uk.gov.justice.laa.portal.landingpage.entity.DeleteUserReason;
import uk.gov.justice.laa.portal.landingpage.entity.EntraUser;
import uk.gov.justice.laa.portal.landingpage.entity.InvitationStatus;
import uk.gov.justice.laa.portal.landingpage.entity.Permission;
import uk.gov.justice.laa.portal.landingpage.entity.SilasAccountStatus;
import uk.gov.justice.laa.portal.landingpage.entity.UserProfileSilasStatus;
import uk.gov.justice.laa.portal.landingpage.entity.UserType;
import uk.gov.justice.laa.portal.landingpage.forms.FirmSearchForm;
import uk.gov.justice.laa.portal.landingpage.forms.UserTypeForm;
import uk.gov.justice.laa.portal.landingpage.model.DeletedUser;
import uk.gov.justice.laa.portal.landingpage.repository.EntraUserRepository;
import uk.gov.justice.laa.portal.landingpage.service.AccessControlService;
import uk.gov.justice.laa.portal.landingpage.service.AuditExportService;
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
import uk.gov.justice.laa.portal.landingpage.techservices.TechServicesErrorResponse;
import uk.gov.justice.laa.portal.landingpage.techservices.TechServicesUser;
import uk.gov.justice.laa.portal.landingpage.utils.LogMonitoring;
import uk.gov.justice.laa.portal.landingpage.utils.StatusTagClassUtil;

@ExtendWith(MockitoExtension.class)
class AuditControllerTest {

    private AuditController auditController;

    @Mock
    private UserService userService;

    @Mock
    private LoginService loginService;

    @Mock
    private EventService eventService;

    @Mock
    private AccessControlService accessControlService;

    @Mock
    private AuthenticatedUser authenticatedUser;

    @Mock
    private AuditExportService auditExportService;

    @Mock
    private TechServicesClient techServicesClient;

    @Mock
    private FirmService firmService;

    @Mock
    private Authentication mockAuthentication;

    @Mock
    private UserAccountStatusService userAccountStatusService;

    @Mock
    private ExternalUserPollingService externalUserPollingService;

    @Mock
    private EntraUserRepository entraUserRepository;

    @Mock
    private UiLabelsProperties uiLabelsProperties;

    @Mock
    private UserReactivationRequestService userReactivationRequestService;

    @Mock
    private UserDeletionApiService userDeletionApiService;

    private PaginatedAuditUsers mockPaginatedUsers;
    private List<AppRoleDto> mockSilasRoles;
    private Model model;

    @BeforeEach
    void setUp() {
        auditController = new AuditController(userService, loginService, eventService, accessControlService,
                auditExportService, firmService, authenticatedUser, techServicesClient, userAccountStatusService, externalUserPollingService,
                entraUserRepository, userReactivationRequestService, uiLabelsProperties, new StatusTagClassUtil(),
                userDeletionApiService);
        model = new ExtendedModelMap();

        // Setup mock audit users
        AuditUserDto user1 = AuditUserDto.builder()
                .name("John Doe")
                .email("john.doe@example.com")
                .userId(UUID.randomUUID().toString())
                .userType("External")
                .firmAssociation("Test Firm")
                .firmCode("123456")
                .accountStatus(SilasAccountStatus.ACTIVE)
                .isMultiFirmUser(false)
                .profileCount(1)
                .build();

        mockPaginatedUsers = PaginatedAuditUsers.builder()
                .users(List.of(user1))
                .totalUsers(1L)
                .totalPages(1)
                .currentPage(1)
                .pageSize(10)
                .build();

        // Setup mock SiLAS roles
        AppRoleDto role1 = new AppRoleDto();
        role1.setId(UUID.randomUUID().toString());
        role1.setName("Global Admin");

        mockSilasRoles = List.of(role1);

    }

    @ParameterizedTest
    @CsvSource({
        "false, reinvite-external-user, Re-invite John Doe",
        "true, reinvite-external-user-check-answers, Check your answers - Re-invite John Doe"
    })
    void reinviteUserPages_loadUserByEntraOid(boolean checkAnswers, String expectedView, String expectedTitle) {
        UUID entraOid = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        EntraUserDto entraUser = EntraUserDto.builder().id(userId.toString()).build();
        AuditUserDetailDto userDetail = AuditUserDetailDto.builder()
                .userId(userId.toString())
                .entraOid(entraOid.toString())
                .fullName("John Doe")
                .email("john.doe@example.com")
                .firstName("John")
                .lastName("Doe")
                .build();
        when(userService.findUserByUserEntraId(entraOid.toString())).thenReturn(entraUser);
        when(userService.getAuditUserDetailByEntraId(userId)).thenReturn(userDetail);

        String view = checkAnswers
                ? auditController.reinviteUserCheckAnswers(entraOid, model)
                : auditController.reinviteUser(entraOid, model);

        assertThat(view).isEqualTo(expectedView);
        assertThat(model.getAttribute("user")).isSameAs(userDetail);
        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo(expectedTitle);
        verify(userService).findUserByUserEntraId(entraOid.toString());
        verify(userService).getAuditUserDetailByEntraId(userId);
        verify(techServicesClient, never()).getUser(any());

        String html = renderReinvitePage(view);
        assertThat(html).contains("/admin/users/audit/" + userId + "?isEntraId=true", "Cancel");
        if (checkAnswers) {
            assertThat(html).contains("Check your answers", "john.doe@example.com", "John", "Doe",
                    "Confirm and re-invite user", "method=\"post\"",
                    "type=\"hidden\" name=\"_csrf\" value=\"test-csrf-token\"",
                    "/admin/users/audit/" + entraOid + "/reinvite-user/confirm");
            assertThat(html).contains("Account type", "External");
            assertThat(html).doesNotContain("User Access", "disabled", "not available yet");
        } else {
            assertThat(html).contains("Re-invite John Doe", "Microsoft Entra invitation",
                    "/admin/users/audit/" + entraOid + "/reinvite-user/check-answers", "Continue");
        }
    }

    @ParameterizedTest
    @CsvSource({
        "true, true, true, true, true",
        "false, true, true, true, false",
        "true, false, true, true, false",
        "true, true, false, true, false",
        "true, true, true, false, true"
    })
    void showDeleteUserStartPage_displaysGuidanceAndAvailableAlternatives(
            boolean featureEnabled, boolean userEnabled, boolean canDisable, boolean canReinvite,
            boolean expectedDeactivateLink) {
        UUID userId = UUID.randomUUID();
        UUID entraOid = UUID.randomUUID();
        UUID profileId = UUID.randomUUID();
        AuditUserDetailDto user = AuditUserDetailDto.builder()
                .userId(userId.toString()).entraOid(entraOid.toString()).fullName("John Doe")
                .enabled(userEnabled)
                .profiles(List.of(AuditUserDetailDto.AuditProfileDto.builder()
                        .profileId(profileId.toString()).activeProfile(true).build()))
                .build();
        org.springframework.test.util.ReflectionTestUtils.setField(auditController, "disableUserFeatureEnabled", featureEnabled);
        when(userService.getAuditUserDetailByEntraId(userId)).thenReturn(user);
        if (featureEnabled && userEnabled) {
            when(accessControlService.canDisableUser(userId.toString())).thenReturn(canDisable);
        }
        when(accessControlService.canReinviteExternalUser(entraOid.toString())).thenReturn(canReinvite);

        String view = auditController.showDeleteUserStartPage(userId.toString(), model);

        assertThat(view).isEqualTo("user-audit/delete-user-start-page");
        assertThat(model.getAttribute("user")).isSameAs(user);
        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Delete John Doe");
        String html = renderReinvitePage(view);
        assertThat(html).contains("Delete John Doe", "permanently remove this user's account information and access",
                "deactivate a user", "re-invite a user", "Continue", "Cancel",
                "/admin/users/audit/entra/" + userId + "/delete/reason",
                "/admin/users/audit/" + userId + "?isEntraId=true");
        if (expectedDeactivateLink) {
            assertThat(html).contains("/admin/users/manage/" + userId + "/deactivate", "profileId=" + profileId);
        } else {
            assertThat(html).doesNotContain("/deactivate");
        }
        if (canReinvite) {
            assertThat(html).contains("/admin/users/audit/" + entraOid + "/reinvite-user");
        } else {
            assertThat(html).doesNotContain("/reinvite-user");
        }
        verifyNoMoreInteractions(techServicesClient, eventService);
    }

    @ParameterizedTest
    @CsvSource({"false, External, Third party", "true, Third party, External"})
    void reinviteCheckAnswers_displaysAccountTypeBasedOnMultiFirmFlag(
            boolean multiFirm, String expectedAccountType, String otherAccountType) {
        model.addAttribute("user", AuditUserDetailDto.builder()
                .userId(UUID.randomUUID().toString())
                .entraOid(UUID.randomUUID().toString())
                .isMultiFirmUser(multiFirm)
                .build());

        String html = renderReinvitePage("reinvite-external-user-check-answers");

        assertThat(html).contains("Account type", expectedAccountType).doesNotContain(otherAccountType);
    }

    @ParameterizedTest
    @CsvSource({
        "SUCCESS, SUCCESS",
        "NOT_FOUND, USER_NOT_FOUND",
        "API_FAILURE, API_FAILURE"
    })
    void confirmReinviteUser_handlesOutcomeWithoutChangingSilasAccess(String responseCode, String expectedOutcome) {
        UUID entraOid = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID initiatedByOid = UUID.randomUUID();
        AuditUserDetailDto userDetail = AuditUserDetailDto.builder()
                .userId(userId.toString()).entraOid(entraOid.toString())
                .fullName("John Doe").email("john.doe@example.com")
                .firstName("John").lastName("Doe").build();
        when(userService.findUserByUserEntraId(entraOid.toString()))
                .thenReturn(EntraUserDto.builder().id(userId.toString()).build());
        when(userService.getAuditUserDetailByEntraId(userId)).thenReturn(userDetail);
        when(loginService.getCurrentEntraUser(mockAuthentication))
                .thenReturn(EntraUser.builder().entraOid(initiatedByOid.toString()).build());
        TechServicesApiResponse<Void> response = "SUCCESS".equals(responseCode)
                ? TechServicesApiResponse.success(null)
                : TechServicesApiResponse.error(TechServicesErrorResponse.builder()
                    .code(responseCode).message("Sensitive upstream error that must not be displayed").build());
        when(techServicesClient.reinviteUser(entraOid)).thenReturn(response);
        RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

        String view = auditController.confirmReinviteUser(entraOid, mockAuthentication, model, redirectAttributes);

        if ("SUCCESS".equals(responseCode)) {
            assertThat(view).isEqualTo("redirect:/admin/users/audit/{id}/reinvite-user/success");
            assertThat(redirectAttributes.getFlashAttributes().get("reinvitedUser")).isSameAs(userDetail);
            assertThat(redirectAttributes.getAttribute("id")).isEqualTo(entraOid.toString());
            model.addAllAttributes(redirectAttributes.getFlashAttributes());
            String successView = auditController.reinviteUserSuccess(entraOid, model, new RedirectAttributesModelMap());
            assertThat(successView).isEqualTo("reinvite-external-user-success");
            assertThat(renderReinvitePage(successView)).contains("User re-invited",
                    "A new invitation has been sent to", "john.doe@example.com",
                    "The user's existing SiLAS roles and access have not been changed.");
        } else {
            assertThat(view).isEqualTo("reinvite-external-user-check-answers");
            assertThat(redirectAttributes.getFlashAttributes()).isEmpty();
            String html = renderReinvitePage(view);
            assertThat(html).contains("We could not re-invite this user", "No changes have been made",
                    "/admin/users/audit/" + entraOid + "/reinvite-user/confirm");
            assertThat(html).doesNotContain("Sensitive upstream error", "A new invitation has been sent to");
            assertThat(html).contains("NOT_FOUND".equals(responseCode)
                    ? "existing Microsoft identity could not be found" : "Please try again.");
        }
        ArgumentCaptor<ReinviteUserAuditEvent> event = ArgumentCaptor.forClass(ReinviteUserAuditEvent.class);
        verify(eventService).logEvent(event.capture());
        assertThat(event.getValue().getUserId()).isEqualTo(initiatedByOid);
        assertThat(event.getValue().getDescription()).contains(userId.toString(), entraOid.toString(), expectedOutcome);
        verify(userService).findUserByUserEntraId(entraOid.toString());
        verify(userService).getAuditUserDetailByEntraId(userId);
        verify(techServicesClient).reinviteUser(entraOid);
        verifyNoMoreInteractions(userService, techServicesClient, eventService, entraUserRepository);
    }

    @ParameterizedTest
    @CsvSource({"false", "true"})
    void reinviteUserSuccess_withoutMatchingSuccessfulRequest_redirectsToInformation(boolean otherUserFlash) {
        UUID entraOid = UUID.randomUUID();
        if (otherUserFlash) {
            model.addAttribute("reinvitedUser", AuditUserDetailDto.builder()
                    .entraOid(UUID.randomUUID().toString()).build());
        }
        RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

        String view = auditController.reinviteUserSuccess(entraOid, model, redirectAttributes);

        assertThat(view).isEqualTo("redirect:/admin/users/audit/{id}/reinvite-user");
        assertThat(redirectAttributes.getAttribute("id")).isEqualTo(entraOid.toString());
        verifyNoMoreInteractions(userService, techServicesClient, eventService);
    }

    private String renderReinvitePage(String view) {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        MockServletContext servletContext = new MockServletContext();
        MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
        WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
                .buildExchange(request, new MockHttpServletResponse()));
        context.setVariables(model.asMap());
        context.setVariable("_csrf", new org.springframework.security.web.csrf.DefaultCsrfToken(
                "X-CSRF-TOKEN", "_csrf", "test-csrf-token"));
        context.setVariable("uiLabels", Map.of("email", "Email", "firstName", "First name", "lastName", "Last name"));

        return engine.process(new TemplateSpec(view, Set.of("#main-content"), TemplateMode.HTML, null), context);
    }

    @ParameterizedTest(name = "User can view internal users: {0}, view external users={1} and searchByUserType={2} then expectedUserType={3} and userTypeusedInService={4}")
    @CsvSource({
        // GA, and other roles with full user access
        "true, true, , '', ''",
        // IUM, IUA, IUV scenarios
        "true, false, , ALL, INTERNAL",
        "true, false, '', ALL, INTERNAL",
        "true, false, ALL, ALL, INTERNAL",
        "true, false, EXTERNAL, ALL, INTERNAL",
        "true, false, INTERNAL, INTERNAL, INTERNAL",
        // EUV, EUM or EUA scenarios
        "false, true, , ALL, ALL_EXTERNAL",
        "false, true, ALL, ALL, ALL_EXTERNAL",
        "false, true, INTERNAL, ALL, ALL_EXTERNAL",
        "false, true, EXTERNAL, EXTERNAL, EXTERNAL",
        "false, true, ALL, ALL, ALL_EXTERNAL",
    })
    @DisplayName("Display audit table with different user type selections and permissions")
    void displayAuditTable_returnsAuditView(boolean viewInternalUsers, boolean viewExternalUsers,
                                            String searchByUserType, String expectedUserType, String userTypeusedInService) {
        // Given
        when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_INTERNAL_USER)).thenReturn(viewInternalUsers);
        when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_EXTERNAL_USER)).thenReturn(viewExternalUsers);
        when(userService.getAuditUsers(anyString(), any(), any(), any(), any(), anyInt(), anyInt(),
                anyString(), anyString(), eq(false), any(), any())).thenReturn(mockPaginatedUsers);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSelectedUserType(searchByUserType);

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then
        assertThat(viewName).isEqualTo("user-audit/users");
        assertThat(model.getAttribute("users")).isEqualTo(mockPaginatedUsers.getUsers());
        assertThat(model.getAttribute("accountStatusClasses")).isEqualTo(Map.of(
                "ACTIVE", "govuk-tag--green",
                "DEACTIVATED", "govuk-tag--red",
                "ACTIVATION_REQUIRED", "govuk-tag--grey",
                "UNKNOWN", "govuk-tag--grey"));
        assertThat(model.getAttribute("requestedPageSize")).isEqualTo(10);
        assertThat(model.getAttribute("actualPageSize")).isEqualTo(1);
        assertThat(model.getAttribute("page")).isEqualTo(1);
        assertThat(model.getAttribute("totalUsers")).isEqualTo(1L);
        assertThat(model.getAttribute("totalPages")).isEqualTo(1);
        assertThat(model.getAttribute("search")).isEqualTo("");
        assertThat(model.getAttribute("selectedSilasRole")).isEqualTo("");
        assertThat(model.getAttribute("sort")).isEqualTo("name");
        assertThat(model.getAttribute("direction")).isEqualTo("asc");
        assertThat(model.getAttribute("silasRoles")).isEqualTo(mockSilasRoles);
        assertThat(model.getAttribute("selectedUserType")).isEqualTo(expectedUserType);

        UserTypeForm userTypeForm = StringUtils.isEmpty(userTypeusedInService) ? null : UserTypeForm.valueOf(userTypeusedInService);
        verify(userService, times(1)).getAuditUsers("", null, null, null,
                userTypeForm, 1, 10, "name", "asc", false, null, null);
        verify(userService, times(1)).getAllSilasRoles();
    }

    @Test
    void displayAuditTable_withSearchTerm_filtersResults() {
        // Given
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        when(userService.getAuditUsers(eq("john"), any(), any(), any(), any(), anyInt(), anyInt(),
                anyString(), anyString(), eq(false), any(), any())).thenReturn(mockPaginatedUsers);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSearch("john");

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then
        assertThat(viewName).isEqualTo("user-audit/users");
        assertThat(model.getAttribute("search")).isEqualTo("john");

        verify(userService, times(1)).getAuditUsers("john", null, null, null, null,  1, 10, "name", "asc", false, null, null);
    }

    @Test
    void displayAuditTable_withValidFirmId_filtersResults() {
        // Given
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        UUID firmId = UUID.randomUUID();
        when(userService.getAuditUsers(anyString(), eq(firmId), any(), any(), any(), anyInt(), anyInt(),
                anyString(), anyString(), eq(false), any(), any())).thenReturn(mockPaginatedUsers);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSelectedFirmId(firmId.toString());

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then
        assertThat(viewName).isEqualTo("user-audit/users");

        verify(userService, times(1)).getAuditUsers("", firmId, null, null, null,  1, 10, "name", "asc", false, null, null);
    }

    @Test
    void displayAuditTable_withInvalidFirmId_ignoresFilter() {
        // Given
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        when(userService.getAuditUsers(anyString(), isNull(), any(), any(), any(), anyInt(), anyInt(),
                anyString(), anyString(), eq(false), any(), any())).thenReturn(mockPaginatedUsers);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSelectedFirmId("invalid-uuid");

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then
        assertThat(viewName).isEqualTo("user-audit/users");

        verify(userService, times(1)).getAuditUsers("", null, null, null, null,  1, 10, "name", "asc", false, null, null);
    }

    @Test
    void displayAuditTable_withSilasRole_filtersResults() {
        // Given
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        when(userService.getAuditUsers(anyString(), any(), eq("Global Admin"), any(), any(), anyInt(), anyInt(),
                anyString(), anyString(), eq(false), any(), any())).thenReturn(mockPaginatedUsers);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSilasRole("Global Admin");

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then
        assertThat(viewName).isEqualTo("user-audit/users");
        assertThat(model.getAttribute("selectedSilasRole")).isEqualTo("Global Admin");

        verify(userService, times(1)).getAuditUsers("", null, "Global Admin",
                null, null, 1, 10, "name", "asc", false, null, null);
    }

    @Test
    void displayAuditTable_withCustomPageSize_usesProvidedSize() {
        // Given
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        when(userService.getAuditUsers(anyString(), any(), any(), any(), any(), anyInt(), eq(25),
                anyString(), anyString(), eq(false), any(), any())).thenReturn(mockPaginatedUsers);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSize(25);

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then
        assertThat(viewName).isEqualTo("user-audit/users");
        assertThat(model.getAttribute("requestedPageSize")).isEqualTo(25);

        verify(userService, times(1)).getAuditUsers("", null, null, null, null, 1, 25, "name", "asc", false, null, null);
    }

    @Test
    void displayAuditTable_withCustomPage_usesProvidedPage() {
        // Given
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        when(userService.getAuditUsers(anyString(), any(), any(), any(), any(), eq(2), anyInt(),
                anyString(), anyString(), eq(false), any(), any())).thenReturn(mockPaginatedUsers);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setPage(2);

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then
        assertThat(viewName).isEqualTo("user-audit/users");
        assertThat(model.getAttribute("page")).isEqualTo(2);

        verify(userService, times(1)).getAuditUsers("", null, null, null,
                null, 2, 10, "name", "asc", false, null, null);
    }

    @Test
    void displayAuditTable_withCustomSort_usesProvidedSort() {
        // Given
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        when(userService.getAuditUsers(anyString(), any(), anyString(), any(), any(), anyInt(), anyInt(),
                eq("email"), eq("desc"), eq(false), any(), any())).thenReturn(mockPaginatedUsers);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSilasRole("");
        criteria.setSort("email");
        criteria.setDirection("desc");

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then
        assertThat(viewName).isEqualTo("user-audit/users");
        assertThat(model.getAttribute("sort")).isEqualTo("email");
        assertThat(model.getAttribute("direction")).isEqualTo("desc");

        verify(userService, times(1)).getAuditUsers("", null, "", null, null, 1, 10, "email", "desc", false, null, null);
    }

    @Test
    void displayAuditTable_withAllFilters_combinesAllFilters() {
        // Given
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        UUID firmId = UUID.randomUUID();
        when(userService.getAuditUsers(eq("test"), eq(firmId), eq("Global Admin"), any(), any(), eq(2), eq(25),
                eq("email"), eq("desc"), eq(false), any(), any())).thenReturn(mockPaginatedUsers);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSearch("test");
        criteria.setSelectedFirmId(firmId.toString());
        criteria.setSilasRole("Global Admin");
        criteria.setPage(2);
        criteria.setSize(25);
        criteria.setSort("email");
        criteria.setDirection("desc");

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then
        assertThat(viewName).isEqualTo("user-audit/users");
        assertThat(model.getAttribute("search")).isEqualTo("test");
        assertThat(model.getAttribute("selectedSilasRole")).isEqualTo("Global Admin");
        assertThat(model.getAttribute("selectedAppId")).isEqualTo("");
        assertThat(model.getAttribute("page")).isEqualTo(2);
        assertThat(model.getAttribute("requestedPageSize")).isEqualTo(25);
        assertThat(model.getAttribute("sort")).isEqualTo("email");
        assertThat(model.getAttribute("direction")).isEqualTo("desc");

        verify(userService, times(1)).getAuditUsers("test", firmId, "Global Admin", null, null,  2, 25, "email",
                "desc", false, null, null);
    }

    @Test
    void displayAuditTable_withEmptyResults_returnsEmptyList() {
        // Given
        PaginatedAuditUsers emptyResults = PaginatedAuditUsers.builder()
                .users(Collections.emptyList())
                .totalUsers(0L)
                .totalPages(0)
                .currentPage(1)
                .pageSize(10)
                .build();

        when(userService.getAuditUsers(anyString(), any(), any(), any(), any(), anyInt(), anyInt(),
                anyString(), anyString(), eq(false), any(), any())).thenReturn(emptyResults);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then
        assertThat(viewName).isEqualTo("user-audit/users");
        assertThat(model.getAttribute("users")).isEqualTo(Collections.emptyList());
        assertThat(model.getAttribute("totalUsers")).isEqualTo(0L);
        assertThat(model.getAttribute("totalPages")).isEqualTo(0);
        assertThat(model.getAttribute("actualPageSize")).isEqualTo(0);
    }

    @Test
    void displayAuditTable_withFirmSearchText_setsFirmSearchForm() {
        // Given
        when(userService.getAuditUsers(anyString(), any(), any(), any(), any(), anyInt(), anyInt(),
                anyString(), anyString(), eq(false), any(), any())).thenReturn(mockPaginatedUsers);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setFirmSearch("Test Firm");

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then
        assertThat(viewName).isEqualTo("user-audit/users");
        assertThat(model.containsAttribute("firmSearch")).isTrue();
    }

    @Test
    void displayAuditTable_withValidAppId_filtersResults() {
        // Given
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        UUID appId = UUID.randomUUID();
        when(userService.getAuditUsers(anyString(), any(), any(), eq(appId), any(), anyInt(), anyInt(),
                anyString(), anyString(), eq(false), any(), any())).thenReturn(mockPaginatedUsers);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSelectedAppId(appId.toString());

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then
        assertThat(viewName).isEqualTo("user-audit/users");

        verify(userService, times(1)).getAuditUsers("", null, null, appId,
                null, 1, 10, "name", "asc", false, null, null);
    }

    @Test
    void displayAuditTable_withInvalidAppId_logsError() {
        // Given
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        when(userService.getAuditUsers(anyString(), any(), any(), eq(null), any(), anyInt(), anyInt(),
                anyString(), anyString(), eq(false), any(), any())).thenReturn(mockPaginatedUsers);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);
        ListAppender<ILoggingEvent> listAppender = LogMonitoring
                .addListAppenderToLogger(AuditTableSearchCriteria.class);
        String selectedAppId = "notAValidUUID";
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSelectedAppId(selectedAppId);

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then
        assertThat(viewName).isEqualTo("user-audit/users");

        List<ILoggingEvent> logEvents = LogMonitoring.getLogsByLevel(listAppender, Level.WARN);
        assertThat(logEvents.size()).isEqualTo(1);
        ILoggingEvent logEvent = logEvents.getFirst();
        assertThat(logEvent.getFormattedMessage()).isEqualTo("Invalid app ID format: " + selectedAppId);
        verify(userService, times(1)).getAuditUsers("", null, null,
                null, null, 1, 10, "name", "asc", false, null, null);
    }

    @Test
    void displayAuditTable_withInvalidUserType_logsError() {
        // Given
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        String userType = "invalidUserType";
        when(userService.getAuditUsers(anyString(), any(), any(), any(), eq(null), anyInt(), anyInt(),
                anyString(), anyString(), eq(false), any(), any())).thenReturn(mockPaginatedUsers);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);
        ListAppender<ILoggingEvent> listAppender = LogMonitoring
                .addListAppenderToLogger(AuditTableSearchCriteria.class);
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSelectedUserType(userType);

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then
        assertThat(viewName).isEqualTo("user-audit/users");

        List<ILoggingEvent> logEvents = LogMonitoring.getLogsByLevel(listAppender, Level.WARN);
        assertThat(logEvents.size()).isEqualTo(1);
        ILoggingEvent logEvent = logEvents.getFirst();
        assertThat(logEvent.getFormattedMessage()).isEqualTo("Invalid user type provided: " + userType);
        verify(userService, times(1)).getAuditUsers("", null, null, null, null,
                1, 10, "name", "asc", false, null, null);
    }

    @Test
    void displayAuditTable_withUserTypeNull_logsError() {
        // Given
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        when(userService.getAuditUsers(anyString(), any(), any(), any(), eq(null), anyInt(), anyInt(),
                anyString(), anyString(), eq(false), any(), any())).thenReturn(mockPaginatedUsers);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);

        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSelectedUserType(null);

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then
        assertThat(viewName).isEqualTo("user-audit/users");

        verify(userService, times(1)).getAuditUsers("", null, null, null,
                null,  1, 10, "name", "asc", false, null, null);
    }

    @Test
    void displayAuditTable_withUserType_filtersResults() {
        // Given
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        when(userService.getAuditUsers(anyString(), any(), any(), any(), eq(UserTypeForm.INTERNAL), anyInt(),
                anyInt(),
                anyString(), anyString(), eq(false), any(), any())).thenReturn(mockPaginatedUsers);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSelectedUserType(UserTypeForm.INTERNAL.name());

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then
        assertThat(viewName).isEqualTo("user-audit/users");
        assertThat(model.getAttribute("selectedUserType")).isEqualTo("INTERNAL");

        verify(userService, times(1)).getAuditUsers("", null, null, null, UserTypeForm.INTERNAL, 1, 10, "name",
                "asc", false, null, null);
    }


    @Test
    void displayAuditTable_withMultiFirm_filtersResults() {
        // Given
        when(userService.getAuditUsers(anyString(), any(), any(), any(), any(), anyInt(), anyInt(),
                anyString(), anyString(), eq(false), any(), any())).thenReturn(mockPaginatedUsers);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSelectedUserType(UserTypeForm.MULTI_FIRM.name());

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then
        assertThat(viewName).isEqualTo("user-audit/users");
        assertThat(model.getAttribute("selectedUserType")).isEqualTo("MULTI_FIRM");

        verify(userService, times(1)).getAuditUsers("", null, null, null, UserTypeForm.MULTI_FIRM, 1, 10, "name",
                "asc", false, null, null);
    }

    @Test
    void displayAuditTable_withWithSelectedAppIdEmpty_appIdNull() {
        // Given
        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        String selectedAppId = "";
        when(userService.getAuditUsers(anyString(), any(), any(), eq(null), any(), anyInt(), anyInt(),
                anyString(), anyString(), eq(false), any(), any())).thenReturn(mockPaginatedUsers);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSelectedAppId(selectedAppId);

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then
        assertThat(viewName).isEqualTo("user-audit/users");

        verify(userService, times(1)).getAuditUsers("", null, null,
                null, null, 1, 10, "name", "asc", false, null, null);
    }

    @Test
    void displayUserAuditDetail_withValidUserId_returnsDetailView() {
        // Given
        final UUID userId = UUID.randomUUID();
        final String entraOid = UUID.randomUUID().toString();
        AuditUserDetailDto mockUserDetail = AuditUserDetailDto
                .builder()
                .userId(userId.toString())
                .entraOid(entraOid)
                .email("john.doe@example.com")
                .firstName("John")
                .lastName("Doe")
                .fullName("John Doe")
                .isMultiFirmUser(false)
                .profiles(Collections.emptyList())
                .build();

        TechServicesUser.GuestUserStatus guestUserStatus = TechServicesUser.GuestUserStatus.builder()
                .disabledReason("UserRequest")
                .build();

        TechServicesUser.CustomSecurityAttributes customSecurityAttributes = TechServicesUser.CustomSecurityAttributes.builder()
                .guestUserStatus(guestUserStatus)
                .build();

        TechServicesUser techServicesUser = TechServicesUser.builder()
                .id(UUID.randomUUID().toString())
                .givenName("Test")
                .surname("User")
                .customSecurityAttributes(customSecurityAttributes)
                .build();

        GetUserResponse getUserResponse = GetUserResponse.builder()
                .success(true)
                .user(techServicesUser)
                .build();

        TechServicesApiResponse<GetUserResponse> techServicesResponse =
                TechServicesApiResponse.success(getUserResponse);

        when(accessControlService.canResendActivationForAuditUser(userId.toString()))
                .thenReturn(true);
        when(accessControlService.canReinviteExternalUser(entraOid)).thenReturn(true);

        when(techServicesClient.getUser(any())).thenReturn(techServicesResponse);
        when(userService.getAuditUserDetail(userId, 1, 5)).thenReturn(mockUserDetail);

        when(userAccountStatusService
                .getDisableUserReasonNameByEntraDescription(eq("UserRequest")))
                .thenReturn("User Request");

        when(userService.determineStatusBadgeForAuditUser(any(AuditUserDetailDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);

        EntraUserDto entraUserDto = EntraUserDto.builder()
                .id(UUID.randomUUID().toString())
                .entraOid(entraOid)
                .firstName("Test")
                .lastName("User")
                .invitationStatus(InvitationStatus.VERIFICATION_SUCCESS)
                .build();
        when(userService.findUserByUserEntraId(anyString())).thenReturn(entraUserDto);

        String viewName = auditController.displayUserAuditDetail(userId, 1, 5, false, 1, model);

        assertThat(viewName).isEqualTo("user-audit/details");
        StatusTagClassUtil statusTagClassUtil = new StatusTagClassUtil();
        assertThat(model.getAttribute("accountStatusClasses")).isEqualTo(statusTagClassUtil.accountStatusClasses());
        assertThat(model.getAttribute("userProfileStatusClasses")).isEqualTo(statusTagClassUtil.userProfileStatusClasses());
        assertThat(model.getAttribute("reactivationRequestStatusClasses"))
                .isEqualTo(statusTagClassUtil.reactivationRequestStatusClasses());

        assertThat(model.getAttribute("user")).isEqualTo(mockUserDetail);

        TechServicesUser returnedTechServicesUser =
                (TechServicesUser) model.getAttribute("entraUser");

        assertThat(returnedTechServicesUser).isNotNull();
        assertThat(model.getAttribute("entraUserDisableReason"))
                .isEqualTo("User Request");

        assertThat(model.getAttribute("showResendVerificationLink"))
                .isEqualTo(true);
        assertThat(model.getAttribute("canReinviteUser")).isEqualTo(true);

        assertThat(model.getAttribute("lastSuccessfulLogin"))
                .isNull();

        verify(accessControlService, times(1))
                .canResendActivationForAuditUser(userId.toString());

        verify(userService, times(1))
                .getAuditUserDetail(userId, 1, 5);
    }

    @Test
    void displayUserAuditDetail_withValidUserId_returnsDetailView_LastSuccessfulLoginIsNotNull() {
        // Given
        final UUID userId = UUID.randomUUID();
        final String entraOid = UUID.randomUUID().toString();
        AuditUserDetailDto mockUserDetail = AuditUserDetailDto
                .builder()
                .userId(userId.toString())
                .entraOid(entraOid)
                .email("john.doe@example.com")
                .firstName("John")
                .lastName("Doe")
                .fullName("John Doe")
                .isMultiFirmUser(false)
                .profiles(Collections.emptyList())
                .build();

        TechServicesUser.GuestUserStatus guestUserStatus = TechServicesUser.GuestUserStatus.builder()
                .disabledReason("UserRequest")
                .build();

        TechServicesUser.CustomSecurityAttributes customSecurityAttributes = TechServicesUser.CustomSecurityAttributes.builder()
                .guestUserStatus(guestUserStatus)
                .build();

        TechServicesUser techServicesUser = TechServicesUser.builder()
                .id(UUID.randomUUID().toString())
                .givenName("Test")
                .surname("User")
                .lastSuccessfulSignIn("1970-01-01T00:00:00Z")
                .customSecurityAttributes(customSecurityAttributes)
                .build();

        GetUserResponse getUserResponse = GetUserResponse.builder()
                .success(true)
                .user(techServicesUser)
                .build();

        TechServicesApiResponse<GetUserResponse> techServicesResponse =
                TechServicesApiResponse.success(getUserResponse);

        when(accessControlService.canResendActivationForAuditUser(userId.toString()))
                .thenReturn(true);

        when(techServicesClient.getUser(any())).thenReturn(techServicesResponse);
        when(userService.getAuditUserDetail(userId, 1, 5)).thenReturn(mockUserDetail);

        when(userAccountStatusService
                .getDisableUserReasonNameByEntraDescription(eq("UserRequest")))
                .thenReturn("User Request");

        when(userService.determineStatusBadgeForAuditUser(any(AuditUserDetailDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);

        EntraUserDto entraUserDto = EntraUserDto.builder()
                .id(UUID.randomUUID().toString())
                .entraOid(entraOid)
                .firstName("Test")
                .lastName("User")
                .invitationStatus(InvitationStatus.VERIFICATION_SUCCESS)
                .build();
        when(userService.findUserByUserEntraId(anyString())).thenReturn(entraUserDto);

        String viewName = auditController.displayUserAuditDetail(userId, 1, 5, false, 1, model);

        assertThat(viewName).isEqualTo("user-audit/details");

        assertThat(model.getAttribute("user")).isEqualTo(mockUserDetail);

        TechServicesUser returnedTechServicesUser =
                (TechServicesUser) model.getAttribute("entraUser");

        assertThat(returnedTechServicesUser).isNotNull();
        assertThat(model.getAttribute("entraUserDisableReason"))
                .isEqualTo("User Request");

        assertThat(model.getAttribute("showResendVerificationLink"))
                .isEqualTo(true);

        assertThat(model.getAttribute("lastSuccessfulLogin")).isNotNull();

        verify(accessControlService, times(1))
                .canResendActivationForAuditUser(userId.toString());

        verify(userService, times(1))
                .getAuditUserDetail(userId, 1, 5);
    }

    @Test
    void displayUserAuditDetail_withValidUserId_returnsRawDisableReasonWhenNotAvailable() {
        // Given
        final UUID userId = UUID.randomUUID();
        final String entraOid = UUID.randomUUID().toString();
        AuditUserDetailDto mockUserDetail = AuditUserDetailDto
                .builder()
                .userId(userId.toString())
                .entraOid(entraOid)
                .email("john.doe@example.com")
                .firstName("John")
                .lastName("Doe")
                .fullName("John Doe")
                .isMultiFirmUser(false)
                .profiles(Collections.emptyList())
                .build();

        TechServicesUser.GuestUserStatus guestUserStatus = TechServicesUser.GuestUserStatus.builder()
                .disabledReason("UserRequest")
                .build();

        TechServicesUser.CustomSecurityAttributes customSecurityAttributes = TechServicesUser.CustomSecurityAttributes.builder()
                .guestUserStatus(guestUserStatus)
                .build();

        TechServicesUser techServicesUser = TechServicesUser.builder()
                .id(UUID.randomUUID().toString())
                .givenName("Test")
                .surname("User")
                .customSecurityAttributes(customSecurityAttributes)
                .build();

        GetUserResponse getUserResponse = GetUserResponse.builder()
                .success(true)
                .user(techServicesUser)
                .build();

        TechServicesApiResponse<GetUserResponse> techServicesResponse = TechServicesApiResponse.success(getUserResponse);

        when(techServicesClient.getUser(any())).thenReturn(techServicesResponse);
        when(userService.getAuditUserDetail(userId, 1, 5)).thenReturn(mockUserDetail);
        when(userAccountStatusService.getDisableUserReasonNameByEntraDescription(eq("UserRequest"))).thenReturn("Unknown");
        when(userService.determineStatusBadgeForAuditUser(any(AuditUserDetailDto.class))).thenReturn(UserProfileSilasStatus.COMPLETE);

        EntraUserDto entraUserDto = EntraUserDto.builder()
                .id(UUID.randomUUID().toString())
                .entraOid(entraOid)
                .firstName("Test")
                .lastName("User")
                .invitationStatus(InvitationStatus.VERIFICATION_SUCCESS)
                .build();
        when(userService.findUserByUserEntraId(anyString())).thenReturn(entraUserDto);

        // When
        String viewName = auditController.displayUserAuditDetail(userId, 1, 5, false, 1, model);

        // Then
        assertThat(viewName).isEqualTo("user-audit/details");
        assertThat(model.getAttribute("user")).isEqualTo(mockUserDetail);
        TechServicesUser returnedTechServicesUser = (TechServicesUser) model.getAttribute("entraUser");
        assertThat(returnedTechServicesUser).isNotNull();
        assertThat(returnedTechServicesUser.getCustomSecurityAttributes().getGuestUserStatus().getDisabledReason()).isEqualTo("UserRequest");
        verify(userService, times(1)).getAuditUserDetail(userId, 1, 5);
    }

    @Test
    void displayUserAuditDetail_withMultiFirmUser_returnsDetailViewWithAllProfiles() {
        // Given
        final UUID userId = UUID.randomUUID();
        final String entraOid = UUID.randomUUID().toString();
        AppRoleDto appRoleDto = AppRoleDto.builder()
                .id(UUID.randomUUID().toString())
                .name("Role 1")
                .userTypeRestriction(new UserType[] { UserType.EXTERNAL })
                .app(AppDto.builder()
                        .name("App 1")
                        .build())
                .build();

        // Create multiple profiles for multi-firm user
        AuditUserDetailDto.AuditProfileDto profile1 = AuditUserDetailDto.AuditProfileDto
                .builder()
                .profileId(UUID.randomUUID().toString())
                .firmName("Smith & Associates")
                .firmCode("SA123")
                .officeRestrictions("Access to All Offices")
                .activeProfile(true)
                .roles(List.of(appRoleDto))
                .build();

        AuditUserDetailDto.AuditProfileDto profile2 = AuditUserDetailDto.AuditProfileDto
                .builder()
                .profileId(UUID.randomUUID().toString())
                .firmName("Jones Law Firm")
                .firmCode("JL456")
                .officeRestrictions("2 office(s) selected")
                .activeProfile(false)
                .roles(List.of(appRoleDto))
                .build();

        AuditUserDetailDto mockUserDetail = AuditUserDetailDto
                .builder()
                .userId(userId.toString())
                .entraOid(entraOid)
                .email("multi.user@example.com")
                .firstName("Multi")
                .lastName("User")
                .fullName("Multi User")
                .isMultiFirmUser(true)
                .profiles(List.of(profile1, profile2))
                .build();
        Map<String, List<String>> expectedList = new HashMap<>();
        expectedList.put("App 1", List.of("Role 1"));

        TechServicesUser techServicesUser = TechServicesUser.builder()
                .id(UUID.randomUUID().toString())
                .givenName("Test")
                .surname("User")
                .build();

        GetUserResponse getUserResponse = GetUserResponse.builder()
                .success(true)
                .user(techServicesUser)
                .build();

        TechServicesApiResponse<GetUserResponse> techServicesResponse = TechServicesApiResponse.success(getUserResponse);

        when(techServicesClient.getUser(any())).thenReturn(techServicesResponse);
        when(userService.getAuditUserDetail(userId, 1, 10)).thenReturn(mockUserDetail);
        when(userService.determineStatusBadgeForAuditUser(any(AuditUserDetailDto.class))).thenReturn(UserProfileSilasStatus.COMPLETE);

        EntraUserDto entraUserDto = EntraUserDto.builder()
                .id(UUID.randomUUID().toString())
                .entraOid(entraOid)
                .firstName("Test")
                .lastName("User")
                .invitationStatus(InvitationStatus.VERIFICATION_SUCCESS)
                .build();
        when(userService.findUserByUserEntraId(anyString())).thenReturn(entraUserDto);

        // When
        String viewName = auditController.displayUserAuditDetail(userId, 1, 10, false, 1, model);

        // Then
        AuditUserDetailDto resultUserDetails = (AuditUserDetailDto) model.getAttribute("user");
        assertThat(viewName).isEqualTo("user-audit/details");
        assertThat(resultUserDetails).isEqualTo(mockUserDetail);
        Assertions.assertNotNull(resultUserDetails);
        assertThat(resultUserDetails.getProfiles().get(0).getRolesGroupByAppName()).isEqualTo(expectedList);
        assertThat(resultUserDetails.getProfiles().get(1).getRolesGroupByAppName()).isEqualTo(expectedList);

        // Verify user has multiple profiles
        AuditUserDetailDto result = (AuditUserDetailDto) model
                .getAttribute("user");
        assertThat(result.isMultiFirmUser()).isTrue();
        assertThat(result.getProfiles()).hasSize(2);
        assertThat(result.getProfiles().get(0).isActiveProfile()).isTrue();
        assertThat(result.getProfiles().get(1).isActiveProfile()).isFalse();

        verify(userService, times(1)).getAuditUserDetail(userId, 1, 10);
    }

    @Test
    void displayUserAuditDetail_withPaginationParams_callsServiceWithParams() {
        // Given
        final UUID userId = UUID.randomUUID();
        final String entraOid = UUID.randomUUID().toString();
        int profilePage = 2;
        int profileSize = 5;

        AuditUserDetailDto mockUserDetail = AuditUserDetailDto
                .builder()
                .userId(userId.toString())
                .entraOid(entraOid)
                .email("multi.user@example.com")
                .firstName("Multi")
                .lastName("User")
                .fullName("Multi User")
                .isMultiFirmUser(true)
                .profiles(Collections.emptyList())
                .totalProfiles(25)
                .totalProfilePages(5)
                .currentProfilePage(2)
                .build();

        TechServicesUser techServicesUser = TechServicesUser.builder()
                .id(UUID.randomUUID().toString())
                .givenName("Test")
                .surname("User")
                .build();

        GetUserResponse getUserResponse = GetUserResponse.builder()
                .success(true)
                .user(techServicesUser)
                .build();

        TechServicesApiResponse<GetUserResponse> techServicesResponse = TechServicesApiResponse.success(getUserResponse);

        when(techServicesClient.getUser(any())).thenReturn(techServicesResponse);
        when(userService.getAuditUserDetail(userId, profilePage, profileSize)).thenReturn(mockUserDetail);
        when(userService.determineStatusBadgeForAuditUser(any(AuditUserDetailDto.class))).thenReturn(UserProfileSilasStatus.COMPLETE);

        EntraUserDto entraUserDto = EntraUserDto.builder()
                .id(UUID.randomUUID().toString())
                .entraOid(entraOid)
                .firstName("Test")
                .lastName("User")
                .invitationStatus(InvitationStatus.VERIFICATION_SUCCESS)
                .build();
        when(userService.findUserByUserEntraId(anyString())).thenReturn(entraUserDto);

        // When
        String viewName = auditController.displayUserAuditDetail(userId, profilePage, profileSize, false, 1, model);

        // Then
        assertThat(viewName).isEqualTo("user-audit/details");
        assertThat(model.getAttribute("user")).isEqualTo(mockUserDetail);
        verify(userService, times(1)).getAuditUserDetail(userId, profilePage, profileSize);
    }

    @Test
    void displayCompleteUserAuditDetail_withValidUserId_returnsDetailView() {
        // Given
        UUID userId = UUID.randomUUID();
        AuditUserDetailDto mockUserDetail = AuditUserDetailDto
                .builder()
                .userId(userId.toString())
                .email("john.doe@example.com")
                .firstName("John")
                .lastName("Doe")
                .fullName("John Doe")
                .isMultiFirmUser(false)
                .profiles(Collections.emptyList())
                .build();

        TechServicesUser.GuestUserStatus guestUserStatus = TechServicesUser.GuestUserStatus.builder()
                .disabledReason("UserRequest")
                .build();

        TechServicesUser.CustomSecurityAttributes customSecurityAttributes = TechServicesUser.CustomSecurityAttributes.builder()
                .guestUserStatus(guestUserStatus)
                .build();

        TechServicesUser techServicesUser = TechServicesUser.builder()
                .id(UUID.randomUUID().toString())
                .givenName("Test")
                .surname("User")
                .customSecurityAttributes(customSecurityAttributes)
                .build();

        GetUserResponse getUserResponse = GetUserResponse.builder()
                .success(true)
                .user(techServicesUser)
                .build();

        TechServicesApiResponse<GetUserResponse> techServicesResponse = TechServicesApiResponse.success(getUserResponse);

        when(techServicesClient.getUser(any())).thenReturn(techServicesResponse);
        when(userService.getAuditUserDetail(userId, 1, 5)).thenReturn(mockUserDetail);
        when(userAccountStatusService
                .getDisableUserReasonNameByEntraDescription(eq("UserRequest")))
                .thenReturn("User Request");

        when(userService.determineStatusBadgeForAuditUser(any(AuditUserDetailDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);

        // When
        String viewName = auditController.displayFullUserAuditDetail(userId, 1, 5, false, model);

        // Then
        assertThat(viewName).isEqualTo("user-audit/full-details");
        assertThat(model.getAttribute("user")).isEqualTo(mockUserDetail);
        TechServicesUser returnedTechServicesUser = (TechServicesUser) model.getAttribute("entraUser");
        assertThat(returnedTechServicesUser).isNotNull();
        assertThat(model.getAttribute("entraUserDisableReason")).isEqualTo("User Request");
        verify(userService, times(1)).getAuditUserDetail(userId, 1, 5);
    }

    @Test
    void deleteUserAudit_whenValidReason_shouldRedirectToCheckAnswer() {

        String entraUserId = UUID.randomUUID().toString();
        String reasonId = UUID.randomUUID().toString();
        AuditUserDetailDto userDetail = AuditUserDetailDto.builder().fullName("Charlie Wilson").build();
        DeleteUserReason deleteReason = DeleteUserReason.builder().label("Test reason").build();
        deleteReason.setId(UUID.fromString(reasonId));

        when(userService.getAuditUserDetailByEntraId(UUID.fromString(entraUserId))).thenReturn(userDetail);
        when(userService.getDeleteUserReasons(true)).thenReturn(List.of(deleteReason));

        HttpSession session = mock(HttpSession.class);
        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String viewName = auditController.deleteUserAudit(entraUserId, reasonId, session, model, redirectAttributes);

        assertThat(viewName).isEqualTo("redirect:/admin/users/audit/entra/{id}/delete/check-answer");
        verify(redirectAttributes).addAttribute("id", entraUserId);
        verify(session).setAttribute("deleteReasonId", UUID.fromString(reasonId));
    }

    @Test
    void deleteUserAuditCheckAnswer_shouldDisplayPage() {

        UUID reasonId = UUID.randomUUID();
        String entraUserId = UUID.randomUUID().toString();
        AuditUserDetailDto userDetail = AuditUserDetailDto.builder().fullName("Charlie Wilson").build();
        DeleteUserReason deleteReason = DeleteUserReason.builder().label("Test reason").build();
        deleteReason.setId(reasonId);
        HttpSession session = mock(HttpSession.class);

        when(session.getAttribute("deleteReasonId")).thenReturn(reasonId);
        when(userService.getAuditUserDetailByEntraId(UUID.fromString(entraUserId))).thenReturn(userDetail);
        when(userService.getDeleteUserReasons(true)).thenReturn(List.of(deleteReason));

        String viewName = auditController.deleteUserAuditCheckAnswer(entraUserId, session, model, mock(RedirectAttributes.class));

        assertThat(viewName).isEqualTo("user-audit/delete-user-check-answer");
        assertThat(model.getAttribute("user")).isEqualTo(userDetail);
        assertThat(model.getAttribute("deleteReason")).isEqualTo(deleteReason);
    }

    @Test
    void deleteUserAuditCheckAnswer_whenSessionMissingReason_shouldRedirect() {

        String entraUserId = UUID.randomUUID().toString();
        HttpSession session = mock(HttpSession.class);
        when(session.getAttribute("deleteReasonId")).thenReturn(null);
        AuditUserDetailDto userDetail = AuditUserDetailDto.builder().fullName("Charlie Wilson").build();

        when(userService.getAuditUserDetailByEntraId(UUID.fromString(entraUserId)))
                .thenReturn(userDetail);

        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String viewName = auditController.deleteUserAuditCheckAnswer(entraUserId, session, model, redirectAttributes);

        assertThat(viewName).isEqualTo("redirect:/admin/users/audit/entra/{id}/delete/reason");
        verify(redirectAttributes).addAttribute("id", entraUserId);
    }

    @Test
    void confirmDeleteUserAudit_whenDeleteSucceeds_shouldShowSuccessPage() {

        UUID reasonId = UUID.randomUUID();
        UUID currentUserId = UUID.randomUUID();
        HttpSession session = mock(HttpSession.class);

        when(session.getAttribute("deleteReasonId")).thenReturn(reasonId);

        AuditUserDetailDto userDetail = AuditUserDetailDto.builder().fullName("Charlie Wilson").build();
        DeleteUserReason deleteReason = DeleteUserReason.builder().label("Test reason").build();
        deleteReason.setId(reasonId);

        EntraUser currentUser = EntraUser.builder().id(currentUserId).entraOid(UUID.randomUUID().toString()).build();
        DeletedUser deletedUser = mock(DeletedUser.class);

        String entraUserId = UUID.randomUUID().toString();
        when(deletedUser.getDeleteReasonLabel()).thenReturn("Test reason");
        when(userService.getAuditUserDetailByEntraId(UUID.fromString(entraUserId))).thenReturn(userDetail);
        when(userService.getDeleteUserReasons(true)).thenReturn(List.of(deleteReason));
        when(loginService.getCurrentEntraUser(any())).thenReturn(currentUser);
        when(userService.getUserProfilesByEntraUserId(UUID.fromString(entraUserId))).thenReturn(Collections.emptyList());
        when(userService.deleteEntraUserWithoutProfile(anyString(), any(UUID.class), any(UUID.class))).thenReturn(deletedUser);

        String viewName = auditController.confirmDeleteUserAudit(entraUserId, mockAuthentication, session, model,
                mock(RedirectAttributes.class), mock(HttpServletResponse.class));

        assertThat(viewName).isEqualTo("user-audit/delete-user-success");
        verify(session).removeAttribute("deleteReasonId");
    }

    @Test
    void confirmDeleteUserAudit_whenApiEnabled_deletesEntraUserWithoutLegacyDeletionOrAuditWrite() {
        UUID reasonId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        String targetEntraOid = UUID.randomUUID().toString();
        HttpSession session = mock(HttpSession.class);
        when(session.getAttribute("deleteReasonId")).thenReturn(reasonId);
        when(userDeletionApiService.isEnabled()).thenReturn(true);

        AuditUserDetailDto userDetail = AuditUserDetailDto.builder()
                .userId(userId.toString())
                .entraOid(targetEntraOid)
                .fullName("Charlie Wilson")
                .build();
        DeleteUserReason reason = DeleteUserReason.builder().code("LeftFirm").label("Left Firm").build();
        reason.setId(reasonId);
        when(userService.getAuditUserDetailByEntraId(userId)).thenReturn(userDetail);
        when(userService.getDeleteUserReasons(true)).thenReturn(List.of(reason));

        String view = auditController.confirmDeleteUserAudit(userId.toString(), mockAuthentication, session, model,
                mock(RedirectAttributes.class), mock(HttpServletResponse.class));

        assertThat(view).isEqualTo("user-audit/delete-user-success");
        verify(userDeletionApiService).deleteUser(mockAuthentication, targetEntraOid, "LeftFirm");
        verify(userService, never()).getUserProfilesByEntraUserId(any());
        verify(userService, never()).deleteExternalUser(anyString(), any(), anyString());
        verify(userService, never()).deleteEntraUserWithoutProfile(anyString(), any(), any());
        verify(eventService, never()).logEvent(any());
        verify(session).removeAttribute("deleteReasonId");
    }

    @Test
    void confirmDeleteUserAudit_whenApiReturnsBadRequest_showsValidationErrorWithoutLegacyDeletion() {
        UUID reasonId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        String targetEntraOid = UUID.randomUUID().toString();
        HttpSession session = mock(HttpSession.class);
        when(session.getAttribute("deleteReasonId")).thenReturn(reasonId);
        when(userDeletionApiService.isEnabled()).thenReturn(true);

        AuditUserDetailDto userDetail = AuditUserDetailDto.builder()
                .userId(userId.toString())
                .entraOid(targetEntraOid)
                .fullName("Charlie Wilson")
                .build();
        DeleteUserReason reason = DeleteUserReason.builder().code("LeftFirm").label("Left Firm").build();
        reason.setId(reasonId);
        when(userService.getAuditUserDetailByEntraId(userId)).thenReturn(userDetail);
        when(userService.getDeleteUserReasons(true)).thenReturn(List.of(reason));
        doThrow(new UserDataApiClientException("Data API returned status 400", 400))
                .when(userDeletionApiService).deleteUser(mockAuthentication, targetEntraOid, "LeftFirm");

        String view = auditController.confirmDeleteUserAudit(userId.toString(), mockAuthentication, session, model,
                mock(RedirectAttributes.class), mock(HttpServletResponse.class));

        assertThat(view).isEqualTo("user-audit/delete-user-check-answer");
        assertThat(model.getAttribute("globalErrorMessage"))
                .isEqualTo("The user could not be deleted. Check the deletion reason and try again.");
        assertThat(model.getAttribute("user")).isSameAs(userDetail);
        verify(userService, never()).deleteExternalUser(anyString(), any(), anyString());
        verify(userService, never()).deleteEntraUserWithoutProfile(anyString(), any(), any());
        verify(eventService, never()).logEvent(any());
    }

    @Test
    void confirmDeleteUserAudit_whenSessionMissingReason_shouldRedirect() {

        String entraUserId = UUID.randomUUID().toString();
        HttpSession session = mock(HttpSession.class);

        when(session.getAttribute("deleteReasonId")).thenReturn(null);

        AuditUserDetailDto userDetail = AuditUserDetailDto.builder().fullName("Charlie Wilson").build();
        when(userService.getAuditUserDetailByEntraId(UUID.fromString(entraUserId))).thenReturn(userDetail);

        RedirectAttributes redirectAttributes = mock(RedirectAttributes.class);
        String viewName = auditController.confirmDeleteUserAudit(entraUserId, mockAuthentication, session, model,
                redirectAttributes, mock(HttpServletResponse.class));

        assertThat(viewName).isEqualTo("redirect:/admin/users/audit/entra/{id}/delete/reason");

        verify(redirectAttributes).addAttribute("id", entraUserId);
        verify(userService, never()).deleteEntraUserWithoutProfile(anyString(), any(), any());
    }

    @Test
    void confirmDeleteUserAudit_whenDeleteFails_shouldReturnErrorView() {

        UUID reasonId = UUID.randomUUID();
        UUID currentUserId = UUID.randomUUID();
        String entraUserId = UUID.randomUUID().toString();
        HttpSession session = mock(HttpSession.class);

        when(session.getAttribute("deleteReasonId")).thenReturn(reasonId);
        AuditUserDetailDto userDetail = AuditUserDetailDto.builder().fullName("Charlie Wilson").build();
        DeleteUserReason deleteReason = DeleteUserReason.builder().label("Test reason").build();
        deleteReason.setId(reasonId);
        EntraUser currentUser = EntraUser.builder().id(currentUserId).entraOid(UUID.randomUUID().toString()).build();

        when(userService.getAuditUserDetailByEntraId(UUID.fromString(entraUserId))).thenReturn(userDetail);
        when(userService.getDeleteUserReasons(true)).thenReturn(List.of(deleteReason));
        when(loginService.getCurrentEntraUser(any())).thenReturn(currentUser);
        when(userService.getUserProfilesByEntraUserId(UUID.fromString(entraUserId))).thenReturn(Collections.emptyList());
        when(userService.deleteEntraUserWithoutProfile(anyString(), any(UUID.class), any(UUID.class))).thenThrow(new RuntimeException("Failed to delete user"));

        String viewName = auditController.confirmDeleteUserAudit(entraUserId, mockAuthentication, session, model,
                mock(RedirectAttributes.class), mock(HttpServletResponse.class));

        assertThat(viewName).isEqualTo("user-audit/delete-user-check-answer");
        assertThat(model.getAttribute("globalErrorMessage")).isEqualTo("User delete failed, please try again later");
        verify(eventService).logEvent(any(DeleteUserAttemptAuditEvent.class));
    }

    @Test
    void deleteUserAudit_whenReasonMissing_shouldReturnValidationError() {

        String entraUserId = UUID.randomUUID().toString();
        AuditUserDetailDto userDetail = AuditUserDetailDto.builder().fullName("Charlie Wilson").build();
        when(userService.getAuditUserDetailByEntraId(UUID.fromString(entraUserId))).thenReturn(userDetail);
        String viewName = auditController.deleteUserAudit(entraUserId, null, mock(HttpSession.class), model,
                mock(RedirectAttributes.class));

        assertThat(viewName).isEqualTo("user-audit/delete-user-reason");
        assertThat(model.getAttribute("fieldErrorMessage")).isEqualTo("Please select a reason.");
    }

    @Test
    void downloadAuditCsv_shouldReturnSuccess() {

        UUID selectedFirmId = UUID.randomUUID();
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSearch("TestSearch");
        criteria.setSort("name");
        criteria.setDirection("asc");
        criteria.setSelectedFirmId(selectedFirmId.toString());

        AuditUserDto page1User =
                AuditUserDto.builder().name("P1").email("p1@example.com").build();
        List<AuditUserDto> page1Users = Collections.nCopies(500, page1User);

        AuditUserDto page2User =
                AuditUserDto.builder().name("P2").email("p2@example.com").build();
        List<AuditUserDto> page2Users = List.of(page2User);

        PaginatedAuditUsers page1 = PaginatedAuditUsers.builder()
                .users(page1Users)
                .currentPage(1)
                .pageSize(500)
                .build();

        PaginatedAuditUsers page2 = PaginatedAuditUsers.builder()
                .users(page2Users)
                .currentPage(2)
                .pageSize(500)
                .build();

        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        when(userService.getAuditUsers(
                eq("TestSearch"), any(), any(), any(), any(), eq(1), eq(500), eq("name"), eq("asc"),
                eq(true), any(), any())).thenReturn(page1);

        when(userService.getAuditUsers(
                eq("TestSearch"), any(), any(), any(), any(), eq(2), eq(500), eq("name"), eq("asc"),
                eq(true), any(), any())).thenReturn(page2);

        byte[] csvBytes = "Name,Email\nP1,p1@example.com\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        AuditExportService.AuditCsvExport export = new AuditExportService.AuditCsvExport("audit.csv", csvBytes);
        when(auditExportService.downloadAuditCsv(any(), any(), any())).thenReturn(export);

        ResponseEntity<byte[]> response = auditController.downloadAuditCsv(criteria, mockAuthentication);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isEqualTo(csvBytes);

        HttpHeaders headers = response.getHeaders();
        assertThat(headers.getContentType()).isEqualTo(MediaType.parseMediaType("text/csv"));
        assertThat(headers.getContentDisposition().getType()).isEqualTo("attachment");
        assertThat(headers.getContentDisposition().getFilename()).isEqualTo("audit.csv");

        verify(userService, times(1)).getAuditUsers("TestSearch", selectedFirmId, null,
                null, null, 1, 500, "name", "asc", true,
                null, null);
        verify(userService, times(1)).getAuditUsers("TestSearch", selectedFirmId,
                null, null, null, 2, 500, "name", "asc", true,
                null, null);
        verify(auditExportService, times(1)).downloadAuditCsv(any(), any(), any());
    }

    @Test
    void downloadAuditCsvWithNerverActivated_shouldReturnSuccess() {

        UUID selectedFirmId = UUID.randomUUID();
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSearch("TestSearch");
        criteria.setSort("name");
        criteria.setDirection("asc");
        criteria.setSelectedFirmId(selectedFirmId.toString());
        criteria.setNeverActivated(true);

        AuditUserDto page1User =
                AuditUserDto.builder().name("P1").email("p1@example.com").build();
        List<AuditUserDto> page1Users = Collections.nCopies(500, page1User);

        AuditUserDto page2User =
                AuditUserDto.builder().name("P2").email("p2@example.com").build();
        List<AuditUserDto> page2Users = List.of(page2User);

        PaginatedAuditUsers page1 = PaginatedAuditUsers.builder()
                .users(page1Users)
                .currentPage(1)
                .pageSize(500)
                .build();

        PaginatedAuditUsers page2 = PaginatedAuditUsers.builder()
                .users(page2Users)
                .currentPage(2)
                .pageSize(500)
                .build();

        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        when(userService.getAuditUsers(
                eq("TestSearch"), any(), any(), any(), any(), eq(1), eq(500), eq("name"), eq("asc"), eq(true), any(), any())).thenReturn(page1);

        when(userService.getAuditUsers(
                eq("TestSearch"), any(), any(), any(), any(), eq(2), eq(500), eq("name"), eq("asc"), eq(true), any(), any())).thenReturn(page2);

        byte[] csvBytes = "Name,Email\nP1,p1@example.com\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        AuditExportService.AuditCsvExport export = new AuditExportService.AuditCsvExport("audit.csv", csvBytes);
        when(auditExportService.downloadAuditCsv(any(), any(), any())).thenReturn(export);

        ResponseEntity<byte[]> response = auditController.downloadAuditCsv(criteria, mockAuthentication);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isEqualTo(csvBytes);

        HttpHeaders headers = response.getHeaders();
        assertThat(headers.getContentType()).isEqualTo(MediaType.parseMediaType("text/csv"));
        assertThat(headers.getContentDisposition().getType()).isEqualTo("attachment");
        assertThat(headers.getContentDisposition().getFilename()).isEqualTo("audit.csv");

        verify(userService, times(1)).getAuditUsers("TestSearch", selectedFirmId,
                null, null, null, 1, 500, "name", "asc", true, true, null);
        verify(userService, times(1)).getAuditUsers("TestSearch", selectedFirmId,
                null, null, null, 2, 500, "name", "asc", true, true, null);
        verify(auditExportService, times(1)).downloadAuditCsv(any(), any(), any());
    }

    @Test
    void downloadInternalUserAuditCsv_shouldReturnSuccess() {

        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSearch("TestSearch");
        criteria.setSort("name");
        criteria.setDirection("asc");
        criteria.setSelectedUserType(UserTypeForm.INTERNAL.name());

        AuditUserDto page1User =
                AuditUserDto.builder().name("P1").email("p1@example.com").build();
        List<AuditUserDto> page1Users = Collections.nCopies(500, page1User);

        AuditUserDto page2User =
                AuditUserDto.builder().name("P2").email("p2@example.com").build();
        List<AuditUserDto> page2Users = List.of(page2User);

        PaginatedAuditUsers page1 = PaginatedAuditUsers.builder()
                .users(page1Users)
                .currentPage(1)
                .pageSize(500)
                .build();

        PaginatedAuditUsers page2 = PaginatedAuditUsers.builder()
                .users(page2Users)
                .currentPage(2)
                .pageSize(500)
                .build();

        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        when(userService.getAuditUsers(
                eq("TestSearch"), any(), any(), any(), any(), eq(1), eq(500), eq("name"), eq("asc"), eq(true), any(), any())).thenReturn(page1);

        when(userService.getAuditUsers(
                eq("TestSearch"), any(), any(), any(), any(), eq(2), eq(500), eq("name"), eq("asc"), eq(true), any(), any())).thenReturn(page2);

        byte[] csvBytes = "Name,Email\nP1,p1@example.com\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        AuditExportService.AuditCsvExport export = new AuditExportService.AuditCsvExport("audit.csv", csvBytes);
        when(auditExportService.downloadAuditCsv(any(), any(), any())).thenReturn(export);

        ResponseEntity<byte[]> response = auditController.downloadAuditCsv(criteria, mockAuthentication);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isEqualTo(csvBytes);

        HttpHeaders headers = response.getHeaders();
        assertThat(headers.getContentType()).isEqualTo(MediaType.parseMediaType("text/csv"));
        assertThat(headers.getContentDisposition().getType()).isEqualTo("attachment");
        assertThat(headers.getContentDisposition().getFilename()).isEqualTo("audit.csv");

        verify(userService, times(1)).getAuditUsers("TestSearch", null,
                null, null, UserTypeForm.INTERNAL, 1, 500, "name", "asc", true, null, null);
        verify(userService, times(1)).getAuditUsers("TestSearch", null,
                null, null, UserTypeForm.INTERNAL, 2, 500, "name", "asc", true, null, null);
        verify(auditExportService, times(1)).downloadAuditCsv(any(), any(), any());
    }

    @Test
    void downloadInternalUserWithFirmSelectionAuditCsv_shouldReturnException() {

        UUID selectedFirmId = UUID.randomUUID();
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSearch("TestSearch");
        criteria.setSort("name");
        criteria.setDirection("asc");
        criteria.setSelectedUserType(UserTypeForm.INTERNAL.name());
        criteria.setSelectedFirmId(selectedFirmId.toString());

        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        assertThatThrownBy(() -> auditController.downloadAuditCsv(criteria, mockAuthentication))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Invalid Search criteria provided");
    }

    @Test
    void downloadAuditCsvWithNoSearchText_shouldSucceedWhenFirmSelected() {

        UUID selectedFirmId = UUID.randomUUID();
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        // search is intentionally null – firm is selected, no text filter entered
        criteria.setSort("name");
        criteria.setDirection("asc");
        criteria.setSelectedFirmId(selectedFirmId.toString());

        List<AuditUserDto> users = List.of(AuditUserDto.builder().name("P1").email("p1@example.com").build());
        PaginatedAuditUsers page = PaginatedAuditUsers.builder()
                .users(users)
                .currentPage(1)
                .pageSize(500)
                .build();

        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        when(userService.getAuditUsers(eq(""), any(), any(), any(), any(), eq(1), eq(500), eq("name"),
                eq("asc"), eq(true), any(), any())).thenReturn(page);

        byte[] csvBytes = "Name,Email\nP1,p1@example.com\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        AuditExportService.AuditCsvExport export = new AuditExportService.AuditCsvExport("audit.csv", csvBytes);
        when(auditExportService.downloadAuditCsv(any(), any(), any())).thenReturn(export);

        ResponseEntity<byte[]> response = auditController.downloadAuditCsv(criteria, mockAuthentication);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isEqualTo(csvBytes);
        verify(auditExportService, times(1)).downloadAuditCsv(any(), any(), any());
    }

    @Test
    void downloadExternalUserWithNoFirmSelectionAuditCsv_shouldReturnException() {

        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSearch("TestSearch");
        criteria.setSort("name");
        criteria.setDirection("asc");
        criteria.setSelectedUserType(UserTypeForm.EXTERNAL.name());

        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        assertThatThrownBy(() -> auditController.downloadAuditCsv(criteria, mockAuthentication))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Invalid Search criteria provided");
    }

    @Test
    void downloadAuditCsvWithNoSearchTextAndNoFirmSelection_shouldReturnException() {

        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        // No search text, no firm selected, no INTERNAL user type
        criteria.setSort("name");
        criteria.setDirection("asc");

        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        assertThatThrownBy(() -> auditController.downloadAuditCsv(criteria, mockAuthentication))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Invalid Search criteria provided");
    }

    @Test
    void downloadInternalUserAuditCsvWithFirmSelected_shouldReturnException() {

        UUID selectedFirmId = UUID.randomUUID();
        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSort("name");
        criteria.setDirection("asc");
        criteria.setSelectedUserType(UserTypeForm.INTERNAL.name());
        criteria.setSelectedFirmId(selectedFirmId.toString());

        when(accessControlService.authenticatedUserHasPermission(any())).thenReturn(true);
        assertThatThrownBy(() -> auditController.downloadAuditCsv(criteria, mockAuthentication))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Invalid Search criteria provided");
    }

    @Test
    void displayAuditTable_externalSingleFirmUser_firmAutoAppliedInModel() {
        // Given - user can only see external users; their firm is auto-applied server-side
        UUID autoFirmId = UUID.randomUUID();
        EntraUser entraUser = EntraUser.builder().build();

        when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_INTERNAL_USER)).thenReturn(false);
        when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_EXTERNAL_USER)).thenReturn(true);
        when(loginService.getCurrentEntraUser(mockAuthentication)).thenReturn(entraUser);
        when(firmService.getUserFirm(entraUser)).thenReturn(Optional.of(FirmDto.builder().id(autoFirmId).name("Auto Firm").build()));
        when(userService.getAuditUsers(anyString(), eq(autoFirmId), any(), any(), any(), anyInt(), anyInt(),
                anyString(), anyString(), eq(false), any(), any())).thenReturn(mockPaginatedUsers);
        when(userService.getAllSilasRoles()).thenReturn(mockSilasRoles);

        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();

        // When
        String viewName = auditController.displayAuditTable(criteria, model, mockAuthentication);

        // Then - the FirmSearchForm in the model must carry the auto-applied firm ID
        // so the export button's data-firm-selected evaluates to true
        assertThat(viewName).isEqualTo("user-audit/users");
        FirmSearchForm firmSearch = (FirmSearchForm) model.getAttribute("firmSearch");
        assertThat(firmSearch).isNotNull();
        assertThat(firmSearch.getSelectedFirmId()).isEqualTo(autoFirmId.toString());
    }

    @Test
    void downloadAuditCsvForExternalSingleFirmUser_shouldAutoApplyFirmAndSucceed() {
        // Given - user can only see external users; no firm ID or user type in criteria
        UUID autoFirmId = UUID.randomUUID();
        EntraUser entraUser = EntraUser.builder().build();

        when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_INTERNAL_USER)).thenReturn(false);
        when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_EXTERNAL_USER)).thenReturn(true);
        when(loginService.getCurrentEntraUser(mockAuthentication)).thenReturn(entraUser);
        when(firmService.getUserFirm(entraUser)).thenReturn(Optional.of(FirmDto.builder().id(autoFirmId).name("Test Firm").build()));

        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSort("name");
        criteria.setDirection("asc");

        AuditUserDto user = AuditUserDto.builder().name("Jane Doe").email("jane@example.com").build();
        PaginatedAuditUsers singlePage = PaginatedAuditUsers.builder()
                .users(List.of(user)).currentPage(1).pageSize(500).build();

        when(userService.getAuditUsers(eq(""), eq(autoFirmId), any(), any(), any(),
                eq(1), eq(500), eq("name"), eq("asc"), eq(true), any(), any())).thenReturn(singlePage);

        byte[] csvBytes = "Name,Email\nJane Doe,jane@example.com\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        AuditExportService.AuditCsvExport export = new AuditExportService.AuditCsvExport("audit.csv", csvBytes);
        when(auditExportService.downloadAuditCsv(any(), any(), any())).thenReturn(export);

        // When
        ResponseEntity<byte[]> response = auditController.downloadAuditCsv(criteria, mockAuthentication);

        // Then
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isEqualTo(csvBytes);
        verify(userService, times(1)).getAuditUsers("", autoFirmId, null, null,
                UserTypeForm.ALL_EXTERNAL, 1, 500, "name", "asc", true, null, null);
        verify(auditExportService, times(1)).downloadAuditCsv(any(), any(), any());
    }

    @Test
    void downloadAuditCsvForExternalSingleFirmUser_noFirmAvailable_shouldThrow() {
        // Given - user can only see external users, but no firm can be resolved
        EntraUser entraUser = EntraUser.builder().build();

        when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_INTERNAL_USER)).thenReturn(false);
        when(accessControlService.authenticatedUserHasPermission(Permission.VIEW_EXTERNAL_USER)).thenReturn(true);
        when(loginService.getCurrentEntraUser(mockAuthentication)).thenReturn(entraUser);
        when(firmService.getUserFirm(entraUser)).thenReturn(Optional.empty());

        AuditTableSearchCriteria criteria = new AuditTableSearchCriteria();
        criteria.setSort("name");
        criteria.setDirection("asc");

        // When / Then
        assertThatThrownBy(() -> auditController.downloadAuditCsv(criteria, mockAuthentication))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Invalid Search criteria provided");
    }

    @Test
    void resendActivationEmail_whenSuccess() {
        UUID userId = UUID.randomUUID();

        TechServicesApiResponse<SendUserVerificationEmailResponse> successResponse =
                TechServicesApiResponse.success(
                        SendUserVerificationEmailResponse.builder()
                                .message("Verification email sent successfully")
                                .build()
                );

        when(userService.sendVerificationEmail(userId.toString())).thenReturn(successResponse);
        when(accessControlService.canSendVerificationEmail(userId.toString())).thenReturn(true);

        RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

        // when
        String view = auditController.resendActivationEmail(userId, redirectAttributes);

        // then
        assertThat(view).isEqualTo("redirect:/admin/users/audit/" + userId);
        assertThat(redirectAttributes.getFlashAttributes())
                .extractingByKey("successMessage")
                .isEqualTo("Verification email sent successfully");
    }

    @Test
    void resendActivationEmail_whenError() {
        UUID userId = UUID.randomUUID();

        TechServicesApiResponse<SendUserVerificationEmailResponse> errorResponse =
                mock(TechServicesApiResponse.class, RETURNS_DEEP_STUBS);

        when(errorResponse.isSuccess()).thenReturn(false);
        when(errorResponse.getError().getMessage()).thenReturn("Failed to generate and send activation code via email.");

        when(userService.sendVerificationEmail(userId.toString())).thenReturn(errorResponse);
        when(accessControlService.canSendVerificationEmail(userId.toString())).thenReturn(true);

        RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

        // when
        String view = auditController.resendActivationEmail(userId, redirectAttributes);

        // then
        assertThat(view).isEqualTo("redirect:/admin/users/audit/" + userId);
        assertThat(redirectAttributes.getFlashAttributes()).containsKey("errorMessage");
        assertThat(redirectAttributes.getFlashAttributes().get("errorMessage"))
                .isEqualTo("Failed to generate and send activation code via email.");
    }

    @Test
    void showDeleteUserAuditReason_shouldDisplayReasonPage() {
        String entraUserId = UUID.randomUUID().toString();
        AuditUserDetailDto userDetail = AuditUserDetailDto.builder().fullName("Charlie Wilson").build();
        DeleteUserReason deleteReason = DeleteUserReason.builder().label("Test reason").build();
        deleteReason.setId(UUID.randomUUID());

        when(userService.getAuditUserDetailByEntraId(UUID.fromString(entraUserId))).thenReturn(userDetail);
        when(userService.getDeleteUserReasons(true)).thenReturn(List.of(deleteReason));

        String viewName = auditController.showDeleteUserAuditReason(entraUserId, model);

        assertThat(viewName).isEqualTo("user-audit/delete-user-reason");
        assertThat(model.getAttribute("user")).isEqualTo(userDetail);
        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Remove access - Charlie Wilson");
        assertThat((List<?>) model.getAttribute("deleteReasons")).hasSize(1);
    }

    @Test
    void displayUserAuditDetail_withAccountStatusHistory_returnsFirstPage() {
        UUID userId = UUID.randomUUID();
        AuditUserDetailDto userDetail = buildAuditUserDetail(userId, accountStatusHistory(25));
        stubDetailDependencies(userId, userDetail);

        auditController.displayUserAuditDetail(userId, 1, 5, false, 1, model);

        assertThat((List<?>) model.getAttribute("accountStatusHistoryPage")).hasSize(10);
        assertThat(model.getAttribute("historyPage")).isEqualTo(1);
        assertThat(model.getAttribute("historyTotalPages")).isEqualTo(3);
        assertThat(model.getAttribute("historyTotalRecords")).isEqualTo(25);
        assertThat(model.getAttribute("historyFirstRecord")).isEqualTo(1);
        assertThat(model.getAttribute("historyLastRecord")).isEqualTo(10);
    }

    @Test
    void displayUserAuditDetail_withAccountStatusHistory_returnsMiddlePage() {
        UUID userId = UUID.randomUUID();
        AuditUserDetailDto userDetail = buildAuditUserDetail(userId, accountStatusHistory(25));
        stubDetailDependencies(userId, userDetail);

        auditController.displayUserAuditDetail(userId, 1, 5, false, 2, model);

        assertThat((List<?>) model.getAttribute("accountStatusHistoryPage")).hasSize(10);
        assertThat(model.getAttribute("historyPage")).isEqualTo(2);
        assertThat(model.getAttribute("historyFirstRecord")).isEqualTo(11);
        assertThat(model.getAttribute("historyLastRecord")).isEqualTo(20);
    }

    @Test
    void displayUserAuditDetail_withAccountStatusHistory_returnsPartialLastPage() {
        UUID userId = UUID.randomUUID();
        AuditUserDetailDto userDetail = buildAuditUserDetail(userId, accountStatusHistory(25));
        stubDetailDependencies(userId, userDetail);

        auditController.displayUserAuditDetail(userId, 1, 5, false, 3, model);

        assertThat((List<?>) model.getAttribute("accountStatusHistoryPage")).hasSize(5);
        assertThat(model.getAttribute("historyPage")).isEqualTo(3);
        assertThat(model.getAttribute("historyFirstRecord")).isEqualTo(21);
        assertThat(model.getAttribute("historyLastRecord")).isEqualTo(25);
    }

    @Test
    void displayUserAuditDetail_withPageBeyondLastPage_clampsToLastPage() {
        UUID userId = UUID.randomUUID();
        AuditUserDetailDto userDetail = buildAuditUserDetail(userId, accountStatusHistory(25));
        stubDetailDependencies(userId, userDetail);

        auditController.displayUserAuditDetail(userId, 1, 5, false, 99, model);

        assertThat(model.getAttribute("historyPage")).isEqualTo(3);
        assertThat((List<?>) model.getAttribute("accountStatusHistoryPage")).hasSize(5);
    }

    @Test
    void displayUserAuditDetail_withPageBelowOne_clampsToFirstPage() {
        UUID userId = UUID.randomUUID();
        AuditUserDetailDto userDetail = buildAuditUserDetail(userId, accountStatusHistory(25));
        stubDetailDependencies(userId, userDetail);

        auditController.displayUserAuditDetail(userId, 1, 5, false, 0, model);

        assertThat(model.getAttribute("historyPage")).isEqualTo(1);
    }

    @Test
    void displayUserAuditDetail_withNoAccountStatusHistory_returnsEmptyPage() {
        UUID userId = UUID.randomUUID();
        AuditUserDetailDto userDetail = buildAuditUserDetail(userId, null);
        stubDetailDependencies(userId, userDetail);

        auditController.displayUserAuditDetail(userId, 1, 5, false, 1, model);

        assertThat((List<?>) model.getAttribute("accountStatusHistoryPage")).isEmpty();
        assertThat(model.getAttribute("historyPage")).isEqualTo(1);
        assertThat(model.getAttribute("historyTotalPages")).isEqualTo(1);
        assertThat(model.getAttribute("historyTotalRecords")).isEqualTo(0);
        assertThat(model.getAttribute("historyFirstRecord")).isEqualTo(0);
        assertThat(model.getAttribute("historyLastRecord")).isEqualTo(0);
    }

    private List<AccountStatusHistoryDto> accountStatusHistory(int count) {
        return Collections.nCopies(count, AccountStatusHistoryDto.builder().statusChange("Change").build());
    }

    private AuditUserDetailDto buildAuditUserDetail(UUID userId, List<AccountStatusHistoryDto> history) {
        return AuditUserDetailDto.builder()
                .userId(userId.toString())
                .entraOid(UUID.randomUUID().toString())
                .fullName("John Doe")
                .profiles(Collections.emptyList())
                .accountStatusHistory(history)
                .build();
    }

    private void stubDetailDependencies(UUID userId, AuditUserDetailDto userDetail) {
        GetUserResponse getUserResponse = GetUserResponse.builder()
                .success(true)
                .user(TechServicesUser.builder().id(UUID.randomUUID().toString()).build())
                .build();
        when(userService.getAuditUserDetail(userId, 1, 5)).thenReturn(userDetail);
        when(techServicesClient.getUser(any())).thenReturn(TechServicesApiResponse.success(getUserResponse));
        when(userService.determineStatusBadgeForAuditUser(any(AuditUserDetailDto.class)))
                .thenReturn(UserProfileSilasStatus.COMPLETE);
        when(userService.findUserByUserEntraId(anyString())).thenReturn(EntraUserDto.builder()
                .id(UUID.randomUUID().toString())
                .entraOid(userDetail.getEntraOid())
                .invitationStatus(InvitationStatus.VERIFICATION_SUCCESS)
                .build());
    }

    @Test
    void displayDeletedUsers_shouldDisplayDeletedUsersPage() {
        PaginatedDeletedUsers paginatedDeletedUsers = PaginatedDeletedUsers.builder()
                .deletedUsers(Collections.emptyList())
                .totalDeletedUsers(0L)
                .totalPages(1)
                .currentPage(1)
                .pageSize(10)
                .build();

        when(userService.getDeletedUsers(null, 1, 10, "statusChangedDate", "desc"))
                .thenReturn(paginatedDeletedUsers);

        String viewName = auditController.displayDeletedUsers(null, 1, 10, "statusChangedDate", "desc", model);

        assertThat(viewName).isEqualTo("user-audit/deleted-users");
        assertThat(model.getAttribute("deletedUsers")).isEqualTo(Collections.emptyList());
        assertThat(model.getAttribute("totalDeletedUsers")).isEqualTo(0L);
        assertThat(model.getAttribute("totalPages")).isEqualTo(1);
        assertThat(model.getAttribute("currentPage")).isEqualTo(1);
        assertThat(model.getAttribute("sort")).isEqualTo("statusChangedDate");
        assertThat(model.getAttribute("direction")).isEqualTo("desc");
    }
}
