package uk.gov.justice.laa.portal.landingpage.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.view.InternalResourceViewResolver;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClientException;
import uk.gov.justice.laa.portal.landingpage.dto.PaginatedFirmDirectory;
import uk.gov.justice.laa.portal.landingpage.exception.GlobalExceptionHandler;
import uk.gov.justice.laa.portal.landingpage.service.AccessControlService;
import uk.gov.justice.laa.portal.landingpage.service.LoginService;
import uk.gov.justice.laa.portal.landingpage.service.firmdirectory.FirmDirectoryProvider;
import uk.gov.justice.laa.portal.landingpage.service.firmdirectory.FirmDirectoryProviderResolver;

import java.util.List;
import java.util.stream.Stream;

import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Exercises firm directory request validation and exception handling through Spring MVC.
 */
@ExtendWith(MockitoExtension.class)
class FirmDirectoryControllerExceptionHandlingMvcTest {

    private static final String FIRM_URL = "/admin/firmDirectory/25966";

    @Mock
    private AccessControlService accessControlService;
    @Mock
    private LoginService loginService;
    @Mock
    private FirmDirectoryProviderResolver firmDirectoryProviderResolver;
    @Mock
    private FirmDirectoryProvider firmDirectoryProvider;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        FirmDirectoryController controller = new FirmDirectoryController(accessControlService,
                loginService, firmDirectoryProviderResolver);
        ReflectionTestUtils.setField(controller, "firmDirectoryEnabled", true);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setViewResolvers(new InternalResourceViewResolver("/", ".html"))
                .build();
        lenient().when(firmDirectoryProviderResolver.resolve()).thenReturn(firmDirectoryProvider);
    }

    @Test
    void firmDirectoryUsesDefaultSorting() throws Exception {
        PaginatedFirmDirectory page = new PaginatedFirmDirectory();
        page.setFirmDirectories(List.of());
        when(firmDirectoryProvider.getFirmsPage(null, null, 1, 10, "name", "asc")).thenReturn(page);

        mockMvc.perform(get("/admin/firmDirectory"))
                .andExpect(status().isOk())
                .andExpect(view().name("firm-directory/search-page"));

        verify(firmDirectoryProvider).getFirmsPage(null, null, 1, 10, "name", "asc");
    }

    @ParameterizedTest
    @CsvSource({"name, asc", "code, desc", "type, DESC"})
    void firmDirectoryAcceptsSupportedSorting(String sort, String direction) throws Exception {
        PaginatedFirmDirectory page = new PaginatedFirmDirectory();
        page.setFirmDirectories(List.of());
        when(firmDirectoryProvider.getFirmsPage(null, null, 1, 10, sort, direction)).thenReturn(page);

        mockMvc.perform(get("/admin/firmDirectory").param("sort", sort).param("direction", direction))
                .andExpect(status().isOk());

        verify(firmDirectoryProvider).getFirmsPage(null, null, 1, 10, sort, direction);
    }

    @ParameterizedTest
    @MethodSource("invalidSorting")
    void firmDirectoryRejectsInvalidSorting(String parameter, String value) throws Exception {
        mockMvc.perform(get("/admin/firmDirectory").param(parameter, value))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(firmDirectoryProviderResolver, firmDirectoryProvider);
    }

    private static Stream<Arguments> invalidSorting() {
        return Stream.of(
                Arguments.of("sort", "invalid"),
                Arguments.of("direction", "invalid"),
                Arguments.of("sort", ""),
                Arguments.of("direction", ""),
                Arguments.of("sort", "a".repeat(8192)),
                Arguments.of("direction", "a".repeat(8192)));
    }

    @Test
    void apiForbiddenRedirectsToNotAuthorised() throws Exception {
        when(firmDirectoryProvider.getFirm("25966")).thenThrow(new UserDataApiClientException("x", 403));

        mockMvc.perform(get(FIRM_URL))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/not-authorised"));
    }

    @Test
    void apiNotFoundRendersNotFoundPage() throws Exception {
        when(firmDirectoryProvider.getFirm("25966")).thenThrow(new UserDataApiClientException("x", 404));

        mockMvc.perform(get(FIRM_URL))
                .andExpect(status().isNotFound())
                .andExpect(view().name("errors/error-404"));
    }

    @Test
    void apiServiceFailureRendersGenericErrorPage() throws Exception {
        when(firmDirectoryProvider.getFirm("25966")).thenThrow(new UserDataApiClientException("x", 503));

        mockMvc.perform(get(FIRM_URL))
                .andExpect(status().isInternalServerError())
                .andExpect(view().name("errors/error-generic"));
    }

    @Test
    void bulkDeactivateRedirectsToEncodedFirmDetailsWithoutLeakingIdAsQueryParam() throws Exception {
        when(firmDirectoryProvider.validateFirmId("25966")).thenReturn("25966");

        mockMvc.perform(post(FIRM_URL + "/confirmation"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(FIRM_URL));
    }
}
