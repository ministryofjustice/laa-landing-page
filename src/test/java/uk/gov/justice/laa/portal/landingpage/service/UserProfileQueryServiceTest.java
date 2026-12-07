package uk.gov.justice.laa.portal.landingpage.service;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import uk.gov.justice.laa.datauserapi.contracts.domain.UserProfileSilasStatus;
import uk.gov.justice.laa.datauserapi.contracts.domain.UserType;
import uk.gov.justice.laa.datauserapi.contracts.dto.PageMetadata;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClient;
import uk.gov.justice.laa.portal.landingpage.client.UserProfileQuery;
import uk.gov.justice.laa.portal.landingpage.client.UserProfileQueryPage;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UserProfileQueryServiceTest {

    private static final UUID BOB_ID = UUID.fromString("12345000-0000-0000-0000-000000000001");

    private UserDataApiClient userDataApiClient;
    private UserProfileQueryService service;

    @BeforeEach
    void setUp() {
        userDataApiClient = mock(UserDataApiClient.class);
        var authorizedClients = mock(OAuth2AuthorizedClientRepository.class);
        var request = mock(HttpServletRequest.class);
        ObjectProvider<HttpServletRequest> requests = new ObjectProvider<>() {
            @Override
            public HttpServletRequest getObject() {
                return request;
            }
        };
        service = new UserProfileQueryService(userDataApiClient, authorizedClients, requests);

        var accessToken = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "alice-token",
                Instant.now(), Instant.now().plusSeconds(3600));
        var authorizedClient = mock(OAuth2AuthorizedClient.class);
        when(authorizedClient.getAccessToken()).thenReturn(accessToken);
        when(authorizedClients.loadAuthorizedClient(anyString(), any(), any())).thenReturn(authorizedClient);

        var principal = new DefaultOAuth2User(List.of(), Map.of("sub", "alice-oid", "oid", "alice-oid"), "sub");
        var authentication = new OAuth2AuthenticationToken(principal, List.of(), "azure");
        authentication.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void keepsEveryRowWhenSomeAccountsHaveNoActivatedProfileYet() {
        var profileWithoutActivation = new UserProfileQueryPage.Profile(null, null, "Alaeya Kaur",
                "alley.kaur@gmail.com", "", true, null, false, false);
        var profileWithProfile = new UserProfileQueryPage.Profile(BOB_ID, UserType.EXTERNAL, "Bob",
                "bob@example.test", "Legal Services", false, UserProfileSilasStatus.COMPLETE, true, true);
        var page = new UserProfileQueryPage(List.of(profileWithoutActivation, profileWithProfile),
                new PageMetadata(0, 10, 2, 1));
        when(userDataApiClient.queryUserProfiles(anyString(), anyString(), anyString(), any(UserProfileQuery.class)))
                .thenReturn(page);

        var query = new UserProfileQuery(0, 10, "fullName,asc", "", null, null, null, false, false);
        var result = service.search(query);

        assertThat(result.getUsers()).hasSize(2);
        assertThat(result.getUsers().get(0).id()).isNull();
        assertThat(result.getUsers().get(0).userType()).isNull();
        assertThat(result.getUsers().get(0).silasStatus()).isEqualTo(uk.gov.justice.laa.portal.landingpage.entity.UserProfileSilasStatus.UNKNOWN);
        assertThat(result.getUsers().get(1).id()).isEqualTo(BOB_ID);
        assertThat(result.getUsers().get(1).silasStatus()).isEqualTo(uk.gov.justice.laa.portal.landingpage.entity.UserProfileSilasStatus.COMPLETE);
    }
}
