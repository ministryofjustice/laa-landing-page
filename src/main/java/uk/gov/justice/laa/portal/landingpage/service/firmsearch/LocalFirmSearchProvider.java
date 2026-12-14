package uk.gov.justice.laa.portal.landingpage.service.firmsearch;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import uk.gov.justice.laa.portal.landingpage.dto.FirmDto;
import uk.gov.justice.laa.portal.landingpage.entity.EntraUser;
import uk.gov.justice.laa.portal.landingpage.service.AccessControlService;
import uk.gov.justice.laa.portal.landingpage.service.FirmService;
import uk.gov.justice.laa.portal.landingpage.service.LoginService;

import java.util.List;

/**
 * {@link FirmSearchProvider} backed by the local database, used when the firm search data API
 * feature flag is off. This is today's existing behaviour, unchanged.
 */
@Component
public class LocalFirmSearchProvider implements FirmSearchProvider {

    private final LoginService loginService;
    private final FirmService firmService;
    private final AccessControlService accessControlService;

    public LocalFirmSearchProvider(LoginService loginService, FirmService firmService,
                                   AccessControlService accessControlService) {
        this.loginService = loginService;
        this.firmService = firmService;
        this.accessControlService = accessControlService;
    }

    @Override
    public List<FirmDto> searchFirms(Authentication authentication, String query, int limit) {
        EntraUser entraUser = loginService.getCurrentEntraUser(authentication);

        List<FirmDto> firms = accessControlService.authenticatedUserIsInternal()
                ? firmService.searchFirms(query)
                : firmService.getUserAccessibleFirms(entraUser, query);

        return firms.stream().limit(limit).toList();
    }

    @Override
    public FirmDto getFirm(String firmId) {
        return firmService.getFirm(firmId);
    }
}
