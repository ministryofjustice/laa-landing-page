package uk.gov.justice.laa.portal.landingpage.controller;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.mockito.ArgumentMatchers.any;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import org.springframework.core.MethodParameter;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.ui.ConcurrentModel;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.web.servlet.view.InternalResourceViewResolver;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;

import jakarta.servlet.http.HttpSession;
import uk.gov.justice.laa.portal.landingpage.config.MapperConfig;
import uk.gov.justice.laa.portal.landingpage.dto.EntraUserDto;
import uk.gov.justice.laa.portal.landingpage.entity.AuthzRole;
import uk.gov.justice.laa.portal.landingpage.entity.AppRole;
import uk.gov.justice.laa.portal.landingpage.entity.EntraUser;
import uk.gov.justice.laa.portal.landingpage.entity.Permission;
import uk.gov.justice.laa.portal.landingpage.entity.UserProfile;
import uk.gov.justice.laa.portal.landingpage.exception.GlobalExceptionHandler;
import uk.gov.justice.laa.portal.landingpage.exception.UserNotFoundException;
import uk.gov.justice.laa.portal.landingpage.model.LaaApplicationForView;
import uk.gov.justice.laa.portal.landingpage.model.UserSessionData;
import uk.gov.justice.laa.portal.landingpage.service.AccessControlService;
import uk.gov.justice.laa.portal.landingpage.service.EventService;
import uk.gov.justice.laa.portal.landingpage.service.FirmService;
import uk.gov.justice.laa.portal.landingpage.service.LoginService;
import uk.gov.justice.laa.portal.landingpage.service.UserService;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@ExtendWith(MockitoExtension.class)
class LoginControllerTest {

    @Mock
    private LoginService loginService;
    @Mock
    private FirmService firmService;
    @Mock
    private UserService userService;
    @Mock
    private EventService eventService;

    @Mock
    private HttpSession session;

    @Mock
    private Authentication authentication;

    @Mock
    private OAuth2AuthorizedClient authClient;

    @InjectMocks
    private LoginController controller;

    private ModelMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new MapperConfig().modelMapper();
    }

    @Test
    void givenUnauthenticatedUser_thenRedirectsToStart() {
        ReflectionTestUtils.setField(controller, "unauthenticatedStartPageEnabled", true);

        // Arrange
        Model model = new ConcurrentModel();

        // Act
        String viewIndex = controller.index(authentication);

        // Assert
        assertThat(viewIndex).isEqualTo("redirect:/start");
        assertThat(model.getAttribute("successMessage")).isNull();
    }

    @Test
    void givenFeatureFlagStartPageDisabled_thenAnonymousUserRedirectsToHome() {
        assertThat(controller.index(null)).isEqualTo("redirect:/home");
        assertThat(controller.index(anonymousAuthentication())).isEqualTo("redirect:/home");
        assertThat(controller.index(authentication)).isEqualTo("redirect:/home");
    }

    @Test
    void givenFeatureFlagStartPageEnabled_thenNullAndAnonymousAuthenticationRedirectToStart() {
        ReflectionTestUtils.setField(controller, "unauthenticatedStartPageEnabled", true);

        assertThat(controller.index(null)).isEqualTo("redirect:/start");
        assertThat(controller.index(anonymousAuthentication())).isEqualTo("redirect:/start");
    }

    private Authentication anonymousAuthentication() {
        return new AnonymousAuthenticationToken("key", "anonymousUser",
                List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")));
    }

    @Test
    void whenLogoutConfirmation_thenReturnsLogoutConfirmationTemplate() {

        // Arrange
        Model model = new ConcurrentModel();

        // Act
        String result = controller.logoutConfirmation();

        // Assert
        assertThat(result).isEqualTo("logout-confirmation");
        assertThat(model.getAttribute("successMessage")).isNull();
    }

    @Test
    void givenAuthenticatedUser_thenRedirectsToHome() {

        // Arrange
        ReflectionTestUtils.setField(controller, "unauthenticatedStartPageEnabled", true);
        Model model = new ConcurrentModel();
        when(authentication.isAuthenticated()).thenReturn(true);

        // Act
        String viewIndex = controller.index(authentication);

        // Assert
        assertThat(viewIndex).isEqualTo("redirect:/home");
        // Since we're redirecting to home, no model attributes are set in the index method
        assertThat(model.getAttribute("successMessage")).isNull();
    }

    @Test
    void givenBlankEmail_whenHandleLoginPost_thenRedirectsWithErrorFlash() {

        // Arrange
        RedirectAttributes attrs = new RedirectAttributesModelMap();

        // Act
        RedirectView result = controller.handleLogin("   ", attrs);

        // Assert
        assertThat(result.getUrl()).isEqualTo("/");
        assertThat(attrs.getFlashAttributes().get("errorMessage"))
                .isEqualTo("An incorrect Username or Password was specified");
    }

    @Test
    void givenNullEmail_whenHandleLoginPost_thenRedirectsWithErrorFlash() {

        // Arrange
        RedirectAttributes attrs = new RedirectAttributesModelMap();

        // Act
        RedirectView result = controller.handleLogin(null, attrs);

        // Assert
        assertThat(result.getUrl()).isEqualTo("/");
        assertThat(attrs.getFlashAttributes().get("errorMessage"))
                .isEqualTo("An incorrect Username or Password was specified");
    }

    @Test
    void givenValidEmail_whenHandleLoginPost_thenRedirectsToAzure() {

        // Arrange
        String email = "foo@bar.com";
        String expectedUrl = "https://login.test/?hint=foo%40bar.com";
        when(loginService.buildAzureLoginUrl(email)).thenReturn(expectedUrl);
        RedirectAttributes attrs = new RedirectAttributesModelMap();

        // Act
        RedirectView result = controller.handleLogin(email, attrs);

        // Assert
        assertThat(result.getUrl()).isEqualTo(expectedUrl);
        verify(loginService).buildAzureLoginUrl(email);
        assertThat(attrs.getFlashAttributes()).isEmpty();
    }

    @Test
    void givenLoginServiceThrowsException_whenHandleLoginPost_thenRedirectsWithError() {

        // Arrange
        String email = "exception@test.com";
        when(loginService.buildAzureLoginUrl(email)).thenThrow(new RuntimeException("Azure URL build failed"));
        RedirectAttributes attrs = new RedirectAttributesModelMap();

        // Act
        RedirectView result = controller.handleLogin(email, attrs);

        // Assert
        assertThat(result.getUrl()).isEqualTo("/");
    }

    @Test
    void givenAuthenticatedUser_whenHomeGet_thenPopulatesModelAndReturnsHomeView() {

        // Arrange
        Model model = new ConcurrentModel();
        UserSessionData mockSessionData = UserSessionData.builder()
                .name("Test User")
                .build();
        when(loginService.processUserSession(any(Authentication.class), any(OAuth2AuthorizedClient.class),
                any(HttpSession.class)))
                .thenReturn(mockSessionData);

        // Act
        String viewName = controller.home(model, authentication, session, authClient);

        // Assert
        assertThat(viewName).isEqualTo("home");
        assertThat(model.getAttribute("name")).isEqualTo("Test User");
        verify(loginService).processUserSession(authentication, authClient, session);
    }

    @Test
    void givenAuthenticatedUser_whenHomeGet_thenPopulatesModelWithFirmDirectoryAndReturnsHomeView() {
        // Arrange
        Model model = new ConcurrentModel();
        EntraUser entraUser = EntraUser.builder()
                .email("test@test.com")
                .userProfiles(Set.of(UserProfile.builder()
                        .activeProfile(true)
                        .appRoles(Set.of(AppRole.builder()
                                .permissions(Set.of(Permission.VIEW_FIRM_DIRECTORY))
                                .authzRole(true)
                                .build()))
                        .build()))
                .build();
        EntraUserDto userDto = mapper.map(entraUser, EntraUserDto.class);
        UserSessionData mockSessionData = UserSessionData.builder()
                .name("Test User")
                .user(userDto)
                .build();
        when(loginService.getCurrentEntraUser(authentication)).thenReturn(entraUser);
        when(loginService.processUserSession(any(Authentication.class), any(OAuth2AuthorizedClient.class),
                any(HttpSession.class)))
                .thenReturn(mockSessionData);

        // Act
        String viewName = controller.home(model, authentication, session, authClient);

        // Assert
        assertThat(viewName).isEqualTo("home");
        assertThat(model.getAttribute("name")).isEqualTo("Test User");
        assertThat(model.getAttribute("canViewFirmDirectory")).isEqualTo(true);
        verify(loginService).processUserSession(authentication, authClient, session);
    }

    @Test
    void givenAuthenticatedUser_whenHomeGet_thenPopulatesModelAndReturnsHomeViewWithAdmin() {

        // Arrange
        Model model = new ConcurrentModel();
        UUID userId = UUID.randomUUID();
        EntraUserDto user = EntraUserDto.builder().id(userId.toString()).build();
        UserSessionData mockSessionData = UserSessionData.builder()
                .name("Test User")
                .user(user)
                .build();
        when(loginService.processUserSession(any(Authentication.class), any(OAuth2AuthorizedClient.class),
                any(HttpSession.class)))
                .thenReturn(mockSessionData);
        when(userService.getUserPermissionsByUserId(user.getId())).thenReturn(Set.of(Permission.VIEW_EXTERNAL_USER));

        // Act
        String viewName = controller.home(model, authentication, session, authClient);

        // Assert
        assertThat(viewName).isEqualTo("home");
        assertThat(model.getAttribute("name")).isEqualTo("Test User");
        assertThat(model.getAttribute("isAdminUser")).isEqualTo(true);
        verify(loginService).processUserSession(authentication, authClient, session);
    }

    @Test
    void givenAuthenticatedUser_whenHomeGet_thenPopulatesModelAndReturnsHomeViewWithoutAdmin() {

        // Arrange
        Model model = new ConcurrentModel();
        UUID userId = UUID.randomUUID();
        EntraUserDto user = EntraUserDto.builder().id(userId.toString()).build();
        UserSessionData mockSessionData = UserSessionData.builder()
                .name("Test User")
                .user(user)
                .build();
        when(loginService.processUserSession(any(Authentication.class), any(OAuth2AuthorizedClient.class),
                any(HttpSession.class)))
                .thenReturn(mockSessionData);
        when(userService.getUserPermissionsByUserId(user.getId())).thenReturn(Set.of());

        // Act
        String viewName = controller.home(model, authentication, session, authClient);

        // Assert
        assertThat(viewName).isEqualTo("home");
        assertThat(model.getAttribute("name")).isEqualTo("Test User");
        assertThat(model.getAttribute("isAdminUser")).isEqualTo(false);
        verify(loginService).processUserSession(authentication, authClient, session);
    }

    @Test
    void givenAuthenticatedUser_whenHomeGet_thenPopulatesModelAndReturnsHomeViewWithoutUser() {

        // Arrange
        Model model = new ConcurrentModel();
        UUID userId = UUID.randomUUID();
        UserSessionData mockSessionData = UserSessionData.builder()
                .name("Test User")
                .build();
        when(loginService.processUserSession(any(Authentication.class), any(OAuth2AuthorizedClient.class),
                any(HttpSession.class)))
                .thenReturn(mockSessionData);

        // Act
        String viewName = controller.home(model, authentication, session, authClient);

        // Assert
        assertThat(viewName).isEqualTo("home");
        assertThat(model.getAttribute("name")).isEqualTo("Test User");
        assertThat(model.getAttribute("isAdminUser")).isEqualTo(false);
        verify(loginService).processUserSession(authentication, authClient, session);
    }

    @Test
    void givenNullSessionData_whenHomeGet_thenReturnsHomeViewWithoutData() {

        // Arrange
        Model model = new ConcurrentModel();
        when(loginService.processUserSession(any(Authentication.class), any(OAuth2AuthorizedClient.class),
                any(HttpSession.class)))
                .thenReturn(null);

        // Act
        String viewName = controller.home(model, authentication, session, authClient);

        // Assert
        assertThat(viewName).isEqualTo("home");
        assertThat(model.asMap()).doesNotContainKey("name");
        verify(loginService).processUserSession(authentication, authClient, session);
    }

    @Test
    void givenUserNotInSilas_whenHomeGet_thenPropagatesUserNotFoundException() {
        UserNotFoundException exception = new UserNotFoundException("User is not registered in the SiLAS database");
        when(loginService.processUserSession(authentication, authClient, session)).thenThrow(exception);

        assertThat(assertThrows(UserNotFoundException.class,
                () -> controller.home(new ConcurrentModel(), authentication, session, authClient)))
                .isSameAs(exception);
    }

    @Test
    void givenUserNotInSilas_whenHomeRequested_thenReturns403WithExistingErrorPage() throws Exception {
        HandlerMethodArgumentResolver clientResolver = mock(HandlerMethodArgumentResolver.class);
        when(clientResolver.supportsParameter(any()))
                .thenAnswer(invocation -> invocation
                        .<MethodParameter>getArgument(0)
                        .getParameterType().equals(OAuth2AuthorizedClient.class));
        when(clientResolver.resolveArgument(any(), any(), any(), any())).thenReturn(authClient);
        when(loginService.processUserSession(any(), any(), any()))
                .thenThrow(new UserNotFoundException("User with Entra ID private-id is not registered in SiLAS"));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(clientResolver)
                .setViewResolvers(new InternalResourceViewResolver("/", ".html"))
                .build();

        mockMvc.perform(get("/home").principal(authentication))
                .andExpect(status().isForbidden())
                .andExpect(view().name("errors/error-403"))
                .andExpect(model().attributeDoesNotExist("errorMessage"));
    }

    @Test
    void givenLoginServiceThrowsException_whenHomeGet_thenPropagatesException() {

        RuntimeException exception = new RuntimeException("Error processing session");
        when(loginService.processUserSession(any(Authentication.class), any(OAuth2AuthorizedClient.class),
                any(HttpSession.class)))
                .thenThrow(exception);

        assertThat(assertThrows(RuntimeException.class,
                () -> controller.home(new ConcurrentModel(), authentication, session, authClient)))
                .hasCause(exception);
    }

    @Test
    void givenLoginServiceThrowsException_whenHomeRequested_thenReturns500Page() throws Exception {
        HandlerMethodArgumentResolver clientResolver = mock(HandlerMethodArgumentResolver.class);
        when(clientResolver.supportsParameter(any()))
                .thenAnswer(invocation -> invocation
                        .<MethodParameter>getArgument(0)
                        .getParameterType().equals(OAuth2AuthorizedClient.class));
        when(clientResolver.resolveArgument(any(), any(), any(), any())).thenReturn(authClient);
        when(loginService.processUserSession(any(), any(), any()))
                .thenThrow(new RuntimeException("Error processing session"));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(clientResolver)
                .setViewResolvers(new InternalResourceViewResolver("/", ".html"))
                .build();

        mockMvc.perform(get("/home").principal(authentication))
                .andExpect(status().isInternalServerError())
                .andExpect(view().name("errors/error-500"));
    }

    @Test
    void whenHandleException_thenReturns500Page() {
        assertThat(controller.handleException(new Exception())).isEqualTo("errors/error-500");
    }

    @Test
    void whenLogoutSuccess_thenReturnsLogoutTemplate() {
        // Arrange & Act
        String result = controller.logoutSuccess();

        // Assert
        assertThat(result).isEqualTo("logout");
    }

    @Test
    void home_userWithNoRoles_internalUser() throws IOException {
        // Given
        Model model = new ConcurrentModel();
        String userId = UUID.randomUUID().toString();
        UserSessionData userSessionDataWithNoRoles = UserSessionData.builder()
                .laaApplications(null) // No roles assigned
                .user(EntraUserDto.builder().id(userId).build())
                .name("Test User")
                .build();

        when(loginService.processUserSession(any(Authentication.class), any(OAuth2AuthorizedClient.class), any(HttpSession.class)))
                .thenReturn(userSessionDataWithNoRoles);
        when(userService.isInternal(userId)).thenReturn(true);

        // When
        String viewName = controller.home(model, authentication, session, authClient);

        // Then
        assertThat(viewName).isEqualTo("home");
        assertThat(model.getAttribute("userHasNoRoles")).isEqualTo(true);
        assertThat(model.getAttribute("isInternalUser")).isEqualTo(true);
    }

    @Test
    void home_userWithNoRoles_externalUser() throws IOException {
        // Given
        Model model = new ConcurrentModel();
        String userId = UUID.randomUUID().toString();
        UserSessionData userSessionDataWithNoRoles = UserSessionData.builder()
                .laaApplications(Set.of()) // No roles assigned
                .user(EntraUserDto.builder().id(userId).build())
                .name("Test User")
                .build();

        when(loginService.processUserSession(any(Authentication.class), any(OAuth2AuthorizedClient.class), any(HttpSession.class)))
                .thenReturn(userSessionDataWithNoRoles);
        when(userService.isInternal(userId)).thenReturn(false);

        // When
        String viewName = controller.home(model, authentication, session, authClient);

        // Then
        assertThat(viewName).isEqualTo("home");
        assertThat(model.getAttribute("userHasNoRoles")).isEqualTo(true);
        assertThat(model.getAttribute("isInternalUser")).isEqualTo(false);
    }

    @Test
    void home_userWithRoles_shouldNotSetNoRolesFlags() throws IOException {
        // Given
        Model model = new ConcurrentModel();
        UserSessionData userSessionDataWithRoles = UserSessionData.builder()
                .laaApplications(Set.of(
                    LaaApplicationForView.builder()
                        .name("Test App")
                        .title("Test Application")
                        .build()))
                .user(EntraUserDto.builder().id(UUID.randomUUID().toString()).build())
                .name("Test User")
                .build();

        when(loginService.processUserSession(any(Authentication.class), any(OAuth2AuthorizedClient.class), any(HttpSession.class)))
                .thenReturn(userSessionDataWithRoles);

        // When
        String viewName = controller.home(model, authentication, session, authClient);

        // Then
        assertThat(viewName).isEqualTo("home");
        assertThat(model.getAttribute("userHasNoRoles")).isEqualTo(false);
        assertThat(model.getAttribute("isInternalUser")).isNull();
    }

    @Test
    void givenCurrentUserHasSilasAdminRole_whenHomeGet_thenSetsHasSilasAdminRoleTrue() throws IOException {
        // Arrange
        Model model = new ConcurrentModel();
        String userId = UUID.randomUUID().toString();
        UserSessionData userSessionData = UserSessionData.builder()
                .user(EntraUserDto.builder().id(userId).build())
                .name("Test User")
                .build();

        when(loginService.processUserSession(any(Authentication.class), any(OAuth2AuthorizedClient.class), any(HttpSession.class)))
                .thenReturn(userSessionData);

        EntraUser mockCurrentUser = mock(EntraUser.class);
        when(loginService.getCurrentEntraUser(authentication)).thenReturn(mockCurrentUser);

        try (MockedStatic<AccessControlService> mocked = mockStatic(AccessControlService.class)) {
            mocked.when(() -> AccessControlService.userHasAuthzRole(mockCurrentUser, AuthzRole.SILAS_ADMINISTRATION.getRoleName()))
                    .thenReturn(true);

            // Act
            String viewName = controller.home(model, authentication, session, authClient);

            // Assert
            assertThat(viewName).isEqualTo("home");
            assertThat(model.getAttribute("hasSilasAdminRole")).isEqualTo(true);
        }
    }

    @Test
    void givenCurrentUserDoesNotHaveSilasAdminRole_whenHomeGet_thenSetsHasSilasAdminRoleFalse() throws IOException {
        // Arrange
        Model model = new ConcurrentModel();
        String userId = UUID.randomUUID().toString();
        UserSessionData userSessionData = UserSessionData.builder()
                .user(EntraUserDto.builder().id(userId).build())
                .name("Test User")
                .build();

        when(loginService.processUserSession(any(Authentication.class), any(OAuth2AuthorizedClient.class), any(HttpSession.class)))
                .thenReturn(userSessionData);

        EntraUser mockCurrentUser = mock(EntraUser.class);
        when(loginService.getCurrentEntraUser(authentication)).thenReturn(mockCurrentUser);

        try (MockedStatic<AccessControlService> mocked = mockStatic(AccessControlService.class)) {
            mocked.when(() -> AccessControlService.userHasAuthzRole(mockCurrentUser, AuthzRole.SILAS_ADMINISTRATION.getRoleName()))
                    .thenReturn(false);

            // Act
            String viewName = controller.home(model, authentication, session, authClient);

            // Assert
            assertThat(viewName).isEqualTo("home");
            assertThat(model.getAttribute("hasSilasAdminRole")).isEqualTo(false);
        }
    }

    @Test
    void whenStepUpChallengeFails_thenReturnsExplicitFailurePage() {
        Model model = new ConcurrentModel();

        String result = controller.stepUpFailed(model);

        assertThat(result).isEqualTo("step-up-failed");
        assertThat(model.getAttribute("stepUpFailureTitle"))
                .isEqualTo("We could not confirm your identity");
        assertThat(model.getAttribute("stepUpFailureMessage")).isNotNull();
    }
}
