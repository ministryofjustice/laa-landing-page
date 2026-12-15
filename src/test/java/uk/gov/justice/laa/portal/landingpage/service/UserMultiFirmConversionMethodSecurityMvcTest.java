package uk.gov.justice.laa.portal.landingpage.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.view.InternalResourceViewResolver;
import uk.gov.justice.laa.datauserapi.contracts.domain.UserAccountStatus;
import uk.gov.justice.laa.datauserapi.contracts.domain.UserType;
import uk.gov.justice.laa.datauserapi.contracts.response.UserProfileDetailView;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClient;
import uk.gov.justice.laa.portal.landingpage.config.DataApiFeatureFlagService;
import uk.gov.justice.laa.portal.landingpage.controller.UserController;
import uk.gov.justice.laa.portal.landingpage.dto.ConvertToMultiFirmAuditEvent;
import uk.gov.justice.laa.portal.landingpage.dto.CurrentUserPermissions;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@ExtendWith(MockitoExtension.class)
class UserMultiFirmConversionMethodSecurityMvcTest {
    private static final String PATH = "/admin/users/edit/{id}/convert-to-multi-firm";
    private static final String EDIT = "EDIT_EXTERNAL_USER";
    private static final String CONVERT = "CONVERT_USER_TO_MULTI_FIRM";
    private final UUID profileId = UUID.randomUUID();
    private final UUID targetEntraObjectId = UUID.randomUUID();

    @Mock private AccessControlService legacyAccess;
    @Mock private UserProfileQueryService profiles;
    @Mock private DataApiFeatureFlagService flags;
    @Mock private UserMultiFirmConversionApiService conversion;
    @Mock private EventService events;
    @Mock private UserService users;
    @Mock private OAuth2AuthorizedClientRepository authorizedClients;
    @Mock private OAuth2AuthorizedClient authorizedClient;
    @Mock private UserDataApiClient client;

    private AnnotationConfigApplicationContext context;
    private MockMvc mvc;
    private MockHttpSession session;
    private OAuth2AuthenticationToken authentication;

    @BeforeEach
    void setUp() {
        var authorities = AuthorityUtils.createAuthorityList("USER");
        var principal = new DefaultOAuth2User(authorities, Map.of("name", "actor", "sub", "subject", "oid", "oid"), "name");
        authentication = new OAuth2AuthenticationToken(principal, authorities, "azure");
        SecurityContextHolder.getContext().setAuthentication(authentication);
        session = new MockHttpSession();
        when(flags.isConvertUserToMultiFirmDataApiEnabled()).thenReturn(true);

        final var access = new UserMultiFirmConversionAccessService(legacyAccess, profiles, flags);
        context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("conversion-test", Map.of(
                "feature.flag.disable.user", "false", "feature.flag.edit.user.details", "false")));
        context.register(MethodSecurityConfiguration.class);
        context.registerBean("userMultiFirmConversionAccessService", UserMultiFirmConversionAccessService.class, () -> access);
        context.registerBean(UserController.class, () -> new UserController(null, users, null, events, null,
                null, legacyAccess, null, null, null, null, null, null, null, null, null, profiles, flags,
                null, null, conversion, access));
        context.refresh();
        mvc = MockMvcBuilders.standaloneSetup(context.getBean(UserController.class))
                .setViewResolvers(new InternalResourceViewResolver("/", ".html")).build();
    }

    @AfterEach
    void tearDown() {
        context.close();
        SecurityContextHolder.clearContext();
    }

    @Test
    void permittedInternalActorCanGetFormAndPostConversion() throws Exception {
        cachePermissions(EDIT, CONVERT);
        when(profiles.getCurrentProfile()).thenReturn(profile(UUID.randomUUID(), UserType.INTERNAL, true, UUID.randomUUID()));
        when(profiles.getMultiFirmConversionProfile(profileId))
                .thenReturn(profile(profileId, UserType.EXTERNAL, true, targetEntraObjectId));
        when(conversion.isEnabled()).thenReturn(true);

        mvc.perform(get(PATH, profileId).session(session).principal(authentication))
                .andExpect(status().isOk()).andExpect(view().name("convert-to-multi-firm/index"));
        mvc.perform(post(PATH, profileId).session(session).principal(authentication).param("convertToMultiFirm", "true"))
                .andExpect(redirectedUrl("/admin/users/manage/" + profileId))
                .andExpect(flash().attribute("successMessage", "User has been successfully converted to a multi-firm user"));

        verify(conversion).convert(targetEntraObjectId);
        verify(events).logEvent(any(ConvertToMultiFirmAuditEvent.class));
        verifyNoInteractions(users, legacyAccess);
    }

    @Test
    void missingPermissionSnapshotDeniesGetAndPost() throws Exception {
        assertGetAndPostDenied();
        verifyNoInteractions(profiles);
    }

    @ParameterizedTest
    @ValueSource(strings = {EDIT, CONVERT})
    void eitherMissingPermissionDeniesGetAndPost(String onlyPermission) throws Exception {
        cachePermissions(onlyPermission);
        assertGetAndPostDenied();
        verifyNoInteractions(profiles);
    }

    @ParameterizedTest
    @CsvSource({"EXTERNAL, true, EXTERNAL", "INTERNAL, false, EXTERNAL", "INTERNAL, true, INTERNAL"})
    void invalidActorOrTargetDeniesGetAndPost(UserType actorType, boolean actorActive, UserType targetType) throws Exception {
        cachePermissions(EDIT, CONVERT);
        when(profiles.getCurrentProfile()).thenReturn(profile(UUID.randomUUID(), actorType, actorActive, UUID.randomUUID()));
        when(profiles.getMultiFirmConversionProfile(profileId))
                .thenReturn(profile(profileId, targetType, true, targetEntraObjectId));
        assertGetAndPostDenied();
    }

    private void assertGetAndPostDenied() throws Exception {
        mvc.perform(get(PATH, profileId).session(session).principal(authentication))
                .andExpect(redirectedUrl("/not-authorised"));
        mvc.perform(post(PATH, profileId).session(session).principal(authentication).param("convertToMultiFirm", "true"))
                .andExpect(redirectedUrl("/not-authorised"));
        verify(conversion, never()).convert(any());
        verifyNoInteractions(events, users, legacyAccess);
    }

    private void cachePermissions(String... permissions) {
        var request = new MockHttpServletRequest();
        request.setSession(session);
        Instant now = Instant.now();
        when(authorizedClients.loadAuthorizedClient(eq("azure"), eq(authentication), any())).thenReturn(authorizedClient);
        when(authorizedClient.getAccessToken()).thenReturn(new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER, "token", now, now.plusSeconds(3600)));
        when(client.currentUserPermissions(eq("token"), eq("oid"), anyString()))
                .thenReturn(new CurrentUserPermissions(List.of(permissions)));
        new CurrentUserPermissionsService(authorizedClients, client).load(request, authentication, false);
    }

    private UserProfileDetailView profile(UUID id, UserType type, boolean active, UUID entraObjectId) {
        return new UserProfileDetailView(id, active, type, "bob@example.test", "Bob", "Firm", "12345",
                false, UserAccountStatus.ACTIVE, null, false, entraObjectId, false, true, List.of(), List.of());
    }

    @Configuration
    @EnableMethodSecurity
    static class MethodSecurityConfiguration {
    }
}