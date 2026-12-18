package uk.gov.justice.laa.portal.landingpage.service;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import uk.gov.justice.laa.datauserapi.contracts.response.UserView;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClient;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClientException;

import java.util.Objects;

/**
 * Fetches the signed-in user's own account and active profile from laa-data-user-api for the
 * My Account Details page, replacing direct reads of entra_user/user_profile/firm/office/app/app_role.
 */
@Service
@RequiredArgsConstructor
public class MyAccountQueryService {

    private final UserDataApiClient userDataApiClient;
    private final OAuth2AuthorizedClientRepository authorizedClients;
    private final ObjectProvider<HttpServletRequest> requests;

    public UserView getMyAccount() {
        UserView view = call((token, oid, cid) -> userDataApiClient.getUserAccount(token, oid, cid));
        if (view == null || view.userAccount() == null || view.activeProfile() == null
                || view.userAccount().firstName() == null || view.userAccount().lastName() == null
                || view.userAccount().email() == null || view.activeProfile().userType() == null
                || view.activeProfile().roles() == null || view.activeProfile().roles().stream().anyMatch(Objects::isNull)
                || (view.activeProfile().offices() != null && view.activeProfile().offices().stream().anyMatch(Objects::isNull))) {
            throw unavailable();
        }
        return view;
    }

    private <T> T call(UserDataApiSession.ApiCall<T> query) {
        try {
            return UserDataApiSession.call(authorizedClients, requests.getObject(), query);
        } catch (RestClientException e) {
            throw unavailable();
        }
    }

    private UserDataApiClientException unavailable() {
        return new UserDataApiClientException("My account details unavailable", 503);
    }
}
