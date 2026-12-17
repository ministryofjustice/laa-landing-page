package uk.gov.justice.laa.portal.landingpage.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import uk.gov.justice.laa.datauserapi.contracts.domain.UserType;
import uk.gov.justice.laa.datauserapi.contracts.response.UserProfileDetailView;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClient;
import uk.gov.justice.laa.portal.landingpage.config.DataApiFeatureFlagService;
import uk.gov.justice.laa.portal.landingpage.dto.CurrentUserPermissions;
import uk.gov.justice.laa.portal.landingpage.entity.Permission;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserMultiFirmConversionAccessServiceTest {
    @Mock private AccessControlService accessControlService;
    @Mock private UserProfileQueryService profiles;
    @Mock private DataApiFeatureFlagService flags;
    @Mock private OAuth2AuthorizedClientRepository authorizedClients;
    @Mock private OAuth2AuthorizedClient authorizedClient;
    @Mock private UserDataApiClient client;

    private UserMultiFirmConversionAccessService service;
    private MockHttpServletRequest request;
    private OAuth2AuthenticationToken authentication;
    private final UUID profileId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new UserMultiFirmConversionAccessService(accessControlService, profiles, flags);
        request = new MockHttpServletRequest();
        request.getSession();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        var authorities = AuthorityUtils.createAuthorityList("USER");
        var principal = new DefaultOAuth2User(authorities, Map.of("name", "user", "sub", "subject", "oid", "oid"), "name");
        authentication = new OAuth2AuthenticationToken(principal, authorities, "azure");
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    @Test
    void suppliedProfileUsesApiPermissionsAndActorWithoutFetchingTargetAgain() {
        when(flags.isConvertUserToMultiFirmDataApiEnabled()).thenReturn(true);
        cachePermissions("EDIT_EXTERNAL_USER", "CONVERT_USER_TO_MULTI_FIRM");
        when(profiles.getCurrentProfile()).thenReturn(profile(UUID.randomUUID(), UserType.INTERNAL, true));
        var target = profile(profileId, UserType.EXTERNAL, true);

        assertThat(service.canConvertProfile(target)).isTrue();
        verify(profiles, never()).getMultiFirmConversionProfile(any());
        verify(accessControlService, never()).canEditUser(anyString());
    }

    @Test
    void suppliedProfileIsDeniedWhenApiPermissionIsMissing() {
        when(flags.isConvertUserToMultiFirmDataApiEnabled()).thenReturn(true);
        cachePermissions("EDIT_EXTERNAL_USER");

        assertThat(service.canConvertProfile(profile(profileId, UserType.EXTERNAL, true))).isFalse();
        verify(profiles, never()).getCurrentProfile();
    }

    @Test
    void suppliedProfileIsDeniedForExternalActor() {
        when(flags.isConvertUserToMultiFirmDataApiEnabled()).thenReturn(true);
        cachePermissions("EDIT_EXTERNAL_USER", "CONVERT_USER_TO_MULTI_FIRM");
        when(profiles.getCurrentProfile()).thenReturn(profile(UUID.randomUUID(), UserType.EXTERNAL, true));

        assertThat(service.canConvertProfile(profile(profileId, UserType.EXTERNAL, true))).isFalse();
    }

    @Test
    void suppliedProfileIsDeniedForInactiveInternalActor() {
        when(flags.isConvertUserToMultiFirmDataApiEnabled()).thenReturn(true);
        cachePermissions("EDIT_EXTERNAL_USER", "CONVERT_USER_TO_MULTI_FIRM");
        when(profiles.getCurrentProfile()).thenReturn(profile(UUID.randomUUID(), UserType.INTERNAL, false));

        assertThat(service.canConvertProfile(profile(profileId, UserType.EXTERNAL, true))).isFalse();
    }

    @Test
    void suppliedProfileUsesLegacyPermissionsWhenConversionFlagIsOff() {
        when(accessControlService.authenticatedUserHasPermission(Permission.EDIT_EXTERNAL_USER)).thenReturn(true);
        when(accessControlService.canEditUser(profileId.toString())).thenReturn(true);
        when(accessControlService.authenticatedUserIsInternal()).thenReturn(true);
        when(accessControlService.authenticatedUserHasPermission(Permission.CONVERT_USER_TO_MULTI_FIRM)).thenReturn(true);

        assertThat(service.canConvertProfile(profile(profileId, UserType.EXTERNAL, true))).isTrue();
        verify(profiles, never()).getCurrentProfile();
    }

    private void cachePermissions(String... permissions) {
        Instant now = Instant.now();
        when(authorizedClients.loadAuthorizedClient(eq("azure"), eq(authentication), any())).thenReturn(authorizedClient);
        when(authorizedClient.getAccessToken()).thenReturn(new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER, "token", now, now.plusSeconds(3600)));
        when(client.currentUserPermissions(eq("token"), eq("oid"), anyString()))
                .thenReturn(new CurrentUserPermissions(List.of(permissions)));
        new CurrentUserPermissionsService(authorizedClients, client).load(request, authentication, false);
    }

    private UserProfileDetailView profile(UUID id, UserType type, boolean active) {
        return new UserProfileDetailView(id, active, type, "bob@example.test", "Bob", "Firm", "12345",
                false, null, null, false, UUID.randomUUID(), false, true, List.of(), List.of());
    }
}
