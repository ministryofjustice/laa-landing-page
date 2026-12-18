package uk.gov.justice.laa.portal.landingpage.service.firmsearch;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import uk.gov.justice.laa.portal.landingpage.dto.FirmDto;
import uk.gov.justice.laa.portal.landingpage.entity.EntraUser;
import uk.gov.justice.laa.portal.landingpage.service.AccessControlService;
import uk.gov.justice.laa.portal.landingpage.service.FirmService;
import uk.gov.justice.laa.portal.landingpage.service.LoginService;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LocalFirmSearchProviderTest {

    @Mock
    private LoginService loginService;

    @Mock
    private FirmService firmService;

    @Mock
    private AccessControlService accessControlService;

    @Mock
    private Authentication authentication;

    private LocalFirmSearchProvider provider;

    @BeforeEach
    void setUp() {
        provider = new LocalFirmSearchProvider(loginService, firmService, accessControlService);
    }

    @Test
    void searchFirmsUsesGlobalSearchForInternalActor() {
        EntraUser entraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        FirmDto firm = FirmDto.builder().id(UUID.randomUUID()).name("Firm A").code("FA1").build();

        when(loginService.getCurrentEntraUser(authentication)).thenReturn(entraUser);
        when(accessControlService.authenticatedUserIsInternal()).thenReturn(true);
        when(firmService.searchFirms("Firm")).thenReturn(List.of(firm));

        List<FirmDto> result = provider.searchFirms(authentication, "Firm", 100);

        assertThat(result).containsExactly(firm);
        verify(firmService, never()).getUserAccessibleFirms(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void searchFirmsUsesAccessibleFirmsForExternalActor() {
        EntraUser entraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        FirmDto firm = FirmDto.builder().id(UUID.randomUUID()).name("Firm B").code("FB1").build();

        when(loginService.getCurrentEntraUser(authentication)).thenReturn(entraUser);
        when(accessControlService.authenticatedUserIsInternal()).thenReturn(false);
        when(firmService.getUserAccessibleFirms(entraUser, "Firm")).thenReturn(List.of(firm));

        List<FirmDto> result = provider.searchFirms(authentication, "Firm", 100);

        assertThat(result).containsExactly(firm);
        verify(firmService, never()).searchFirms(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void searchFirmsLimitsResults() {
        EntraUser entraUser = EntraUser.builder().id(UUID.randomUUID()).build();
        List<FirmDto> firms = List.of(
                FirmDto.builder().id(UUID.randomUUID()).name("Firm A").code("FA1").build(),
                FirmDto.builder().id(UUID.randomUUID()).name("Firm B").code("FB1").build(),
                FirmDto.builder().id(UUID.randomUUID()).name("Firm C").code("FC1").build());

        when(loginService.getCurrentEntraUser(authentication)).thenReturn(entraUser);
        when(accessControlService.authenticatedUserIsInternal()).thenReturn(true);
        when(firmService.searchFirms("Firm")).thenReturn(firms);

        List<FirmDto> result = provider.searchFirms(authentication, "Firm", 2);

        assertThat(result).hasSize(2);
    }

    @Test
    void getFirmDelegatesToFirmService() {
        FirmDto expected = FirmDto.builder().id(UUID.randomUUID()).name("Firm").code("F1").build();
        String firmId = expected.getId().toString();
        when(firmService.getFirm(firmId)).thenReturn(expected);

        assertThat(provider.getFirm(firmId)).isSameAs(expected);
    }
}
