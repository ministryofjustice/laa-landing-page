package uk.gov.justice.laa.portal.landingpage.controller;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.mockito.ArgumentMatchers.any;
import org.mockito.Mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;

import uk.gov.justice.laa.datauserapi.contracts.domain.UserAccountStatus;
import uk.gov.justice.laa.datauserapi.contracts.domain.UserProfileSilasStatus;
import uk.gov.justice.laa.datauserapi.contracts.domain.UserType;
import uk.gov.justice.laa.datauserapi.contracts.dto.AppRoleView;
import uk.gov.justice.laa.datauserapi.contracts.dto.OfficeView;
import uk.gov.justice.laa.datauserapi.contracts.response.UserAccountSummaryView;
import uk.gov.justice.laa.datauserapi.contracts.response.UserProfileDetailView;
import uk.gov.justice.laa.datauserapi.contracts.response.UserView;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClientException;
import uk.gov.justice.laa.portal.landingpage.config.MapperConfig;
import uk.gov.justice.laa.portal.landingpage.config.DataApiFeatureFlagService;
import uk.gov.justice.laa.portal.landingpage.constants.ModelAttributes;
import uk.gov.justice.laa.portal.landingpage.dto.AppDto;
import uk.gov.justice.laa.portal.landingpage.dto.AppRoleDto;
import uk.gov.justice.laa.portal.landingpage.entity.App;
import uk.gov.justice.laa.portal.landingpage.entity.AppRole;
import uk.gov.justice.laa.portal.landingpage.entity.EntraUser;
import uk.gov.justice.laa.portal.landingpage.entity.Firm;
import uk.gov.justice.laa.portal.landingpage.entity.Office;
import uk.gov.justice.laa.portal.landingpage.entity.UserProfile;
import uk.gov.justice.laa.portal.landingpage.service.AppService;
import uk.gov.justice.laa.portal.landingpage.service.LoginService;
import uk.gov.justice.laa.portal.landingpage.service.MyAccountQueryService;
import uk.gov.justice.laa.portal.landingpage.service.UserService;

@ExtendWith(MockitoExtension.class)
class HomeControllerTest {

    @Mock
    private LoginService loginService;

    @Mock
    private UserService userService;

    @Mock
    private AppService appService;

    @Mock
    private MyAccountQueryService myAccountQueryService;

    @Mock
    private DataApiFeatureFlagService dataApiFeatureFlagService;

    @Mock
    private Authentication authentication;

    private Model model;

    private HomeController homeController;

    @BeforeEach
    void setUp() {
        model = new ExtendedModelMap();
        homeController = new HomeController(loginService, userService, appService, new MapperConfig().modelMapper(),
                myAccountQueryService, dataApiFeatureFlagService);
    }

    @Test
    void testMyAccountDetails_ReturnsCorrectViewAndModelAttributes() {
        // Arrange: Set up test data
        Office office = Office.builder()
                .code("OF1")
                .address(Office.Address.builder().addressLine1("AL1").build())
                .build();

        Firm firm = Firm.builder()
                .name("Firm one")
                .code("F1")
                .offices(Set.of(office))
                .build();

        EntraUser entraUser = EntraUser.builder()
                .id(UUID.randomUUID())
                .firstName("first")
                .lastName("last")
                .email("test@email.com")
                .build();

        UserProfile userProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .firm(firm)
                .offices(Set.of())
                .userType(uk.gov.justice.laa.portal.landingpage.entity.UserType.EXTERNAL)
                .entraUser(entraUser)
                .build();

        App app = App.builder()
                .id(UUID.randomUUID())
                .name("App one")
                .build();

        AppRole appRole = AppRole.builder()
                .id(UUID.randomUUID())
                .name("Role one")
                .authzRole(false)
                .app(app)
                .build();

        app.setAppRoles(Set.of(appRole));
        userProfile.setAppRoles(Set.of(appRole));

        AppDto appDto = AppDto.builder()
                .id(app.getId().toString())
                .name("App one")
                .build();

        AppRoleDto appRoleDto = AppRoleDto.builder()
                .id(appRole.getId().toString())
                .name("Role one")
                .app(appDto)
                .build();

        // Arrange: Mock service responses
        when(dataApiFeatureFlagService.isMyAccountDataApiEnabled()).thenReturn(false);
        when(loginService.getCurrentProfile(authentication)).thenReturn(userProfile);
        when(loginService.getCurrentEntraUser(authentication)).thenReturn(entraUser);
        when(userService.getUserAppsByUserId(any())).thenReturn(Set.of(appDto));
        when(userService.getUserAppRolesByUserId(any())).thenReturn(List.of(appRoleDto));
        when(appService.getById(any())).thenReturn(Optional.of(app));

        // Act
        String viewName = homeController.myAccountDetails(model, authentication);

        // Assert: Verify view name
        assertEquals("home/my-account-details", viewName);

        // Assert: Verify model attributes
        assertThat(model.getAttribute("user")).isNotNull();
        assertThat(model.getAttribute("userOffices")).isNotNull();
        assertThat(model.getAttribute("firm")).isNotNull();
        assertThat(model.getAttribute("unrestrictedOfficeAccess")).isEqualTo(false);

        @SuppressWarnings("unchecked")
        Map<String, List<String>> appAssignments = (Map<String, List<String>>) model.getAttribute("appAssignments");
        assertThat(appAssignments).hasSize(1)
                .containsKey(appDto.getName())
                .containsValues(List.of("Access"));

        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE))
                .isEqualTo("My Account - first last");
        verifyNoInteractions(myAccountQueryService);
    }

    @Test
    void testMyAccountDetails_ReturnsCorrectViewAndModelAttributesWithAllOfficeSelected() {
        // Arrange: Set up test data
        Office office = Office.builder()
                .code("OF1")
                .address(Office.Address.builder().addressLine1("AL1").build())
                .build();

        Firm firm = Firm.builder()
                .name("Firm one")
                .code("F1")
                .offices(Set.of(office))
                .build();

        EntraUser entraUser = EntraUser.builder()
                .id(UUID.randomUUID())
                .firstName("first")
                .lastName("last")
                .email("test@email.com")
                .build();

        UserProfile userProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .firm(firm)
                .offices(Set.of())
                .userType(uk.gov.justice.laa.portal.landingpage.entity.UserType.EXTERNAL)
                .entraUser(entraUser)
                .build();

        App app = App.builder()
                .id(UUID.randomUUID())
                .name("App one")
                .build();

        AppRole appRole = AppRole.builder()
                .id(UUID.randomUUID())
                .name("Role one")
                .authzRole(false)
                .app(app)
                .build();

        app.setAppRoles(Set.of(appRole));
        userProfile.setAppRoles(Set.of(appRole));
        userProfile.setUnrestrictedOfficeAccess(true);

        AppDto appDto = AppDto.builder()
                .id(app.getId().toString())
                .name("App one")
                .build();

        AppRoleDto appRoleDto = AppRoleDto.builder()
                .id(appRole.getId().toString())
                .name("Role one")
                .app(appDto)
                .build();

        // Arrange: Mock service responses
        when(dataApiFeatureFlagService.isMyAccountDataApiEnabled()).thenReturn(false);
        when(loginService.getCurrentProfile(authentication)).thenReturn(userProfile);
        when(loginService.getCurrentEntraUser(authentication)).thenReturn(entraUser);
        when(userService.getUserAppsByUserId(any())).thenReturn(Set.of(appDto));
        when(userService.getUserAppRolesByUserId(any())).thenReturn(List.of(appRoleDto));
        when(appService.getById(any())).thenReturn(Optional.of(app));

        // Act
        String viewName = homeController.myAccountDetails(model, authentication);

        // Assert: Verify view name
        assertEquals("home/my-account-details", viewName);

        // Assert: Verify model attributes
        assertThat(model.getAttribute("user")).isNotNull();
        assertThat(model.getAttribute("userOffices")).isNotNull();
        assertThat(model.getAttribute("firm")).isNotNull();
        assertThat(model.getAttribute("unrestrictedOfficeAccess")).isEqualTo(true);

        @SuppressWarnings("unchecked")
        Map<String, List<String>> appAssignments = (Map<String, List<String>>) model.getAttribute("appAssignments");
        assertThat(appAssignments).hasSize(1)
                .containsKey(appDto.getName())
                .containsValues(List.of("Access"));

        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE))
                .isEqualTo("My Account - first last");
    }

    @Test
    void testMyAccountDetails_AppWithMultipleRoles_AssignsActualRoles() {
        // Arrange: Setup test data
        Office office = Office.builder()
                .code("OF1")
                .address(Office.Address.builder().addressLine1("AL1").build())
                .build();

        Firm firm = Firm.builder()
                .name("Firm One")
                .code("F1")
                .offices(Set.of(office))
                .build();

        EntraUser entraUser = EntraUser.builder()
                .id(UUID.randomUUID())
                .firstName("first")
                .lastName("last")
                .email("test@email.com")
                .build();

        UserProfile userProfile = UserProfile.builder()
                .id(UUID.randomUUID())
                .firm(firm)
                .offices(Set.of())
                .userType(uk.gov.justice.laa.portal.landingpage.entity.UserType.EXTERNAL)
                .entraUser(entraUser)
                .build();

        UUID appId = UUID.randomUUID();
        App app = App.builder()
                .id(appId)
                .name("App One")
                .build();

        AppRole appRole1 = AppRole.builder()
                .id(UUID.randomUUID())
                .name("Role One")
                .authzRole(false)
                .app(app)
                .build();

        AppRole appRole2 = AppRole.builder()
                .id(UUID.randomUUID())
                .name("Role Two")
                .authzRole(false)
                .app(app)
                .build();

        app.setAppRoles(Set.of(appRole1, appRole2));
        userProfile.setAppRoles(Set.of(appRole1));

        AppDto appDto = AppDto.builder()
                .id(app.getId().toString())
                .name("App One")
                .build();

        AppRoleDto appRoleDto = AppRoleDto.builder()
                .id(appRole1.getId().toString())
                .name("Role One")
                .app(appDto)
                .build();

        // Mock service responses
        when(dataApiFeatureFlagService.isMyAccountDataApiEnabled()).thenReturn(false);
        when(loginService.getCurrentProfile(authentication)).thenReturn(userProfile);
        when(loginService.getCurrentEntraUser(authentication)).thenReturn(entraUser);
        when(userService.getUserAppsByUserId(any())).thenReturn(Set.of(appDto));
        when(userService.getUserAppRolesByUserId(any())).thenReturn(List.of(appRoleDto));
        when(appService.getById(appId)).thenReturn(Optional.of(app));

        // Act
        String viewName = homeController.myAccountDetails(model, authentication);

        // Assert: View name
        assertEquals("home/my-account-details", viewName);

        // Assert: Model attributes
        assertThat(model.getAttribute("user")).isNotNull();
        assertThat(model.getAttribute("userOffices")).isNotNull();
        assertThat(model.getAttribute("firm")).isNotNull();

        @SuppressWarnings("unchecked")
        Map<String, List<String>> appAssignments = (Map<String, List<String>>) model.getAttribute("appAssignments");
        assertThat(appAssignments).hasSize(1)
                .containsKey(appDto.getName())
                .containsValues(List.of("Role One"));

        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE))
                .isEqualTo("My Account - first last");
    }

    @Test
    void testMyAccountDetails_ApiFlagEnabled_UsesSingleApiCallAndGroupsRolesByApp() {
        // Arrange: build a UserView with a multi-firm, external user who has two roles on one app
        AppRoleView roleOne = new AppRoleView(UUID.randomUUID().toString(), UUID.randomUUID().toString(),
                "App One", "client-id", "Role One", "desc", false, "ROLE_ONE", false, 1, null, List.of());
        AppRoleView roleTwo = new AppRoleView(UUID.randomUUID().toString(), UUID.randomUUID().toString(),
                "App One", "client-id", "Role Two", "desc", false, "ROLE_TWO", false, 2, null, List.of());
        OfficeView officeView = new OfficeView("OF1", "firm-1", "SW1A 1AA", "123 Main Street", null, null, "London");

        UserAccountSummaryView account = new UserAccountSummaryView(UUID.randomUUID().toString(), "test@email.com",
                "first", "last", UserAccountStatus.ACTIVE, true, false, null, null, null, 1);
        UserProfileDetailView activeProfile = new UserProfileDetailView(UUID.randomUUID(), true, UserType.EXTERNAL,
                "test@email.com", "first last", "Firm one", "F1", true, UserAccountStatus.ACTIVE,
                UserProfileSilasStatus.COMPLETE, true, UUID.randomUUID(), false, true,
                List.of(roleOne, roleTwo), List.of(officeView));

        when(dataApiFeatureFlagService.isMyAccountDataApiEnabled()).thenReturn(true);
        when(myAccountQueryService.getMyAccount()).thenReturn(new UserView(account, activeProfile));

        // Act
        String viewName = homeController.myAccountDetails(model, authentication);

        // Assert
        assertEquals("home/my-account-details", viewName);
        assertThat(model.getAttribute("isMultiFirmUser")).isEqualTo(true);
        assertThat(model.getAttribute("isInternalUser")).isEqualTo(false);
        assertThat(model.getAttribute("isUserManager")).isEqualTo(false);
        assertThat(model.getAttribute("unrestrictedOfficeAccess")).isEqualTo(false);

        @SuppressWarnings("unchecked")
        Map<String, List<String>> appAssignments = (Map<String, List<String>>) model.getAttribute("appAssignments");
        assertThat(appAssignments).hasSize(1)
                .containsEntry("App One", List.of("Role One", "Role Two"));

        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("My Account - first last");

        verifyNoInteractions(loginService, userService, appService);
    }

    @Test
    void testMyAccountDetails_ApiFlagEnabled_FirmShownOnlyForMultiFirmUsers() {
        UserAccountSummaryView account = new UserAccountSummaryView(UUID.randomUUID().toString(), "test@email.com",
                "first", "last", UserAccountStatus.ACTIVE, false, false, null, null, null, 1);
        UserProfileDetailView activeProfile = new UserProfileDetailView(UUID.randomUUID(), true, UserType.EXTERNAL,
                "test@email.com", "first last", "Firm one", "F1", false, UserAccountStatus.ACTIVE,
                UserProfileSilasStatus.COMPLETE, false, UUID.randomUUID(), true, true, List.of(), List.of());

        when(dataApiFeatureFlagService.isMyAccountDataApiEnabled()).thenReturn(true);
        when(myAccountQueryService.getMyAccount()).thenReturn(new UserView(account, activeProfile));

        homeController.myAccountDetails(model, authentication);

        assertThat(model.getAttribute("firm")).isNull();
        assertThat(model.getAttribute("unrestrictedOfficeAccess")).isEqualTo(true);
    }

    @Test
    void testMyAccountDetails_ApiFlagEnabled_IsUserManagerWhenFirmUserManagerRolePresent() {
        AppRoleView managerRole = new AppRoleView(UUID.randomUUID().toString(), UUID.randomUUID().toString(),
                "App One", "client-id", "Firm User Manager", "desc", false, "FUM", false, 1, null, List.of());
        UserAccountSummaryView account = new UserAccountSummaryView(UUID.randomUUID().toString(), "test@email.com",
                "first", "last", UserAccountStatus.ACTIVE, true, false, null, null, null, 1);
        UserProfileDetailView activeProfile = new UserProfileDetailView(UUID.randomUUID(), true, UserType.EXTERNAL,
                "test@email.com", "first last", "Firm one", "F1", true, UserAccountStatus.ACTIVE,
                UserProfileSilasStatus.COMPLETE, true, UUID.randomUUID(), false, true, List.of(managerRole), List.of());

        when(dataApiFeatureFlagService.isMyAccountDataApiEnabled()).thenReturn(true);
        when(myAccountQueryService.getMyAccount()).thenReturn(new UserView(account, activeProfile));

        homeController.myAccountDetails(model, authentication);

        assertThat(model.getAttribute("isUserManager")).isEqualTo(true);
    }

    @Test
    void testMyAccountDetails_ApiFlagEnabled_403FromApiPropagatesToExceptionHandler() {
        when(dataApiFeatureFlagService.isMyAccountDataApiEnabled()).thenReturn(true);
        UserDataApiClientException ex = new UserDataApiClientException("forbidden", 403);
        when(myAccountQueryService.getMyAccount()).thenThrow(ex);

        assertThat(org.assertj.core.api.Assertions.catchThrowable(() -> homeController.myAccountDetails(model, authentication)))
                .isSameAs(ex);
    }

    @Test
    void handleDataApiException_404RedirectsToNotAuthorised() {
        var mav = homeController.handleDataApiException(new UserDataApiClientException("not found", 404));
        assertThat(mav.getViewName()).isNull();
        assertThat(mav.getView()).isNotNull();
    }

    @Test
    void handleDataApiException_400ShowsErrorBoxOnSamePage() {
        var mav = homeController.handleDataApiException(new UserDataApiClientException("bad request", 400));
        assertThat(mav.getViewName()).isEqualTo("home/my-account-details");
        assertThat(mav.getModel()).containsKey("errorMessage");
    }

    @Test
    void handleDataApiException_5xxShowsGenericErrorPage() {
        var mav = homeController.handleDataApiException(new UserDataApiClientException("boom", 503));
        assertThat(mav.getViewName()).isEqualTo("errors/error-generic");
        assertThat(mav.getModel()).containsKey("errorMessage");
    }

}
