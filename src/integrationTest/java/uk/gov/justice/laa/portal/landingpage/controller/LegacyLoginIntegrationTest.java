package uk.gov.justice.laa.portal.landingpage.controller;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = "FEATURE_FLAG_UNAUTHENTICATED_LANDING_PAGE_ENABLED=false")
public class LegacyLoginIntegrationTest extends BaseIntegrationTest {

    @Test
    void anonymousUserIsRedirectedToAzureViaHome() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/home"));
        mockMvc.perform(get("/home"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/oauth2/authorization/azure"));
    }

    @Test
    void directStartPageRequestUsesLegacyFlow() throws Exception {
        mockMvc.perform(get("/start"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/home"));
    }

    @Test
    void authenticatedUserIsRedirectedToHome() throws Exception {
        mockMvc.perform(get("/").with(defaultOauth2Login(defaultLoggedInUser)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/home"));
    }
}
