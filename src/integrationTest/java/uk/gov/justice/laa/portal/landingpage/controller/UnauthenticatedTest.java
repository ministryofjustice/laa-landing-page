package uk.gov.justice.laa.portal.landingpage.controller;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@TestPropertySource(properties = "FEATURE_FLAG_UNAUTHENTICATED_LANDING_PAGE_ENABLED=true")
public class UnauthenticatedTest extends BaseIntegrationTest {

    @Test
    void shouldRedirectAnonymousUser() throws Exception {
        this.mockMvc
                .perform(get("/admin/users"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void shouldShowStartPage() throws Exception {
        this.mockMvc.perform(get("/start"))
                .andExpect(status().isOk())
                .andExpect(view().name("start"));
    }

    @Test
    void shouldRedirectAnonymousUserToStart() throws Exception {
        this.mockMvc
                .perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/start"));
    }

    @Test
    void shouldRedirectAuthenticatedUserToHome() throws Exception {
        this.mockMvc
                .perform(get("/").with(defaultOauth2Login(defaultLoggedInUser)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/home"));
    }
}
