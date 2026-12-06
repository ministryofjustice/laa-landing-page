package uk.gov.justice.laa.portal.landingpage.service;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import uk.gov.justice.laa.datauserapi.contracts.request.DeactivateUserRequest;
import uk.gov.justice.laa.datauserapi.contracts.request.ReactivateUserRequest;
import uk.gov.justice.laa.datauserapi.contracts.response.CommandResult;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClient;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClientException;
import uk.gov.justice.laa.portal.landingpage.config.DataApiFeatureFlagService;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserActivationApiServiceTest {

    private static final String ACTOR_OID = "11111111-1111-1111-1111-111111111111";

    @Mock
    private UserDataApiClient userDataApiClient;
    @Mock
    private OAuth2AuthorizedClientRepository authorizedClientRepository;
    @Mock
    private ObjectProvider<HttpServletRequest> requestProvider;
    @Mock
    private HttpServletRequest request;
    @Mock
    private OAuth2AuthorizedClient authorizedClient;
    @Mock
    private OAuth2User principal;
    @Mock
    private DataApiFeatureFlagService featureFlags;

    private UserActivationApiService service;
    private String targetEntraOid;

    @BeforeEach
    void setUp() {
        DataApiCaller dataApiCaller = new DataApiCaller(authorizedClientRepository, requestProvider,
                Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));
        service = new UserActivationApiService(userDataApiClient, dataApiCaller, featureFlags);
        targetEntraOid = UUID.randomUUID().toString();

        OAuth2AuthenticationToken authentication = new OAuth2AuthenticationToken(principal, Set.of(), "azure");
        SecurityContextHolder.getContext().setAuthentication(authentication);

        lenient().when(requestProvider.getObject()).thenReturn(request);
        lenient().when(request.getHeader("X-Correlation-ID")).thenReturn("correlation-id");
        lenient().when(principal.getAttribute("oid")).thenReturn(ACTOR_OID);
        lenient().when(authorizedClientRepository.loadAuthorizedClient(eq("azure"), eq(authentication), eq(request)))
                .thenReturn(authorizedClient);
        lenient().when(authorizedClient.getAccessToken()).thenReturn(new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER, "user-token", Instant.parse("2025-12-31T23:59:00Z"),
                Instant.parse("2026-01-01T00:01:00Z")));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void isEnabled_delegatesToFeatureFlags() {
        when(featureFlags.isUserActivationDataApiEnabled()).thenReturn(true);
        assertThat(service.isEnabled()).isTrue();
    }

    @Test
    void deactivateUser_sendsEntraObjectIdAndReason() {
        when(userDataApiClient.deactivateUser(anyString(), anyString(), anyString(), any()))
                .thenReturn(CommandResult.success("deactivated"));
        ArgumentCaptor<DeactivateUserRequest> requestCaptor = ArgumentCaptor.forClass(DeactivateUserRequest.class);

        service.deactivateUser(targetEntraOid, "Absence");

        verify(userDataApiClient).deactivateUser(eq("user-token"), eq(ACTOR_OID), eq("correlation-id"),
                requestCaptor.capture());
        assertThat(requestCaptor.getValue().userEntraObjectId()).isEqualTo(UUID.fromString(targetEntraOid));
        assertThat(requestCaptor.getValue().deactivateReason()).isEqualTo("Absence");
    }

    @Test
    void deactivateUser_whenCommandIsNotConfirmed_throwsServerError() {
        when(userDataApiClient.deactivateUser(anyString(), anyString(), anyString(), any()))
                .thenReturn(CommandResult.failure("not deactivated"));

        assertThatThrownBy(() -> service.deactivateUser(targetEntraOid, "Absence"))
                .isInstanceOfSatisfying(UserDataApiClientException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(502));
    }

    @Test
    void reactivateUser_sendsEntraObjectIdAndComments() {
        when(userDataApiClient.reactivateUser(anyString(), anyString(), anyString(), any()))
                .thenReturn(CommandResult.success("reactivated"));
        ArgumentCaptor<ReactivateUserRequest> requestCaptor = ArgumentCaptor.forClass(ReactivateUserRequest.class);

        service.reactivateUser(targetEntraOid, "Back from leave");

        verify(userDataApiClient).reactivateUser(eq("user-token"), eq(ACTOR_OID), eq("correlation-id"),
                requestCaptor.capture());
        assertThat(requestCaptor.getValue().userEntraObjectId()).isEqualTo(UUID.fromString(targetEntraOid));
        assertThat(requestCaptor.getValue().comments()).isEqualTo("Back from leave");
    }

    @Test
    void reactivateUser_whenCommandResultIsNull_throwsServerError() {
        when(userDataApiClient.reactivateUser(anyString(), anyString(), anyString(), any())).thenReturn(null);

        assertThatThrownBy(() -> service.reactivateUser(targetEntraOid, "Back from leave"))
                .isInstanceOfSatisfying(UserDataApiClientException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(502));
    }
}
