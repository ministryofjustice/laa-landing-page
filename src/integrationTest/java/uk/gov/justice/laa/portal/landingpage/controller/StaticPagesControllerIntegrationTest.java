package uk.gov.justice.laa.portal.landingpage.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;

import uk.gov.justice.laa.portal.landingpage.constants.ModelAttributes;
import uk.gov.justice.laa.portal.landingpage.entity.Announcement;
import uk.gov.justice.laa.portal.landingpage.entity.AnnouncementLevel;
import uk.gov.justice.laa.portal.landingpage.repository.AnnouncementRepository;

@ActiveProfiles("test")
@TestPropertySource(properties = "FEATURE_FLAG_UNAUTHENTICATED_LANDING_PAGE_ENABLED=true")
public class StaticPagesControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private AnnouncementRepository announcementRepository;

    private List<Announcement> testAnnouncements = List.of();

    @AfterEach
    void cleanUpAnnouncements() {
        announcementRepository.deleteAll(testAnnouncements);
    }

    @Test
    void getCookies_shouldReturnCookiesPage() throws Exception {
        // When & Then
        mockMvc.perform(get("/cookies"))
                .andExpect(status().isOk())
                .andExpect(view().name("footer/cookies"))
                .andExpect(model().attribute(ModelAttributes.PAGE_TITLE, "Cookies"));
    }

    @Test
    void getCookies_shouldBeAccessibleWithoutAuthentication() throws Exception {
        // When & Then - Test that cookies page is publicly accessible
        mockMvc.perform(get("/cookies"))
                .andExpect(status().isOk())
                .andExpect(view().name("footer/cookies"));
    }

    @Test
    void getCookies_shouldSetCorrectModelAttributes() throws Exception {
        // When
        MvcResult result = mockMvc.perform(get("/cookies"))
                .andExpect(status().isOk())
                .andReturn();

        // Then
        assertThat(result.getModelAndView().getModel())
                .containsEntry(ModelAttributes.PAGE_TITLE, "Cookies");
        assertThat(result.getModelAndView().getViewName())
                .isEqualTo("footer/cookies");
    }

    @Test
    void getStart_displaysActiveAnnouncementsInPriorityOrderAndLimitsTheList() throws Exception {
        LocalDateTime now = LocalDateTime.now().withNano(0);
        Announcement criticalNewest = announcement("Critical newest", AnnouncementLevel.CRITICAL, now, now.plusHours(1));
        Announcement criticalOlder = announcement("Critical older", AnnouncementLevel.CRITICAL, now.minusHours(1), null);
        Announcement warning = announcement("Warning announcement", AnnouncementLevel.WARNING, now.minusHours(2), null);
        Announcement info = announcement("Info announcement", AnnouncementLevel.INFO, now.minusHours(3), null);
        Announcement future = announcement("Future announcement", AnnouncementLevel.CRITICAL, now.plusMinutes(1), null);
        Announcement expired = announcement("Expired announcement", AnnouncementLevel.CRITICAL, now.minusHours(1), now);
        testAnnouncements = announcementRepository.saveAllAndFlush(
                List.of(criticalNewest, criticalOlder, warning, info, future, expired));

        MvcResult result = mockMvc.perform(get("/start"))
                .andExpect(status().isOk())
                .andExpect(view().name("start"))
                .andReturn();

        List<?> renderedAnnouncements = (List<?>) result.getModelAndView().getModel().get("announcements");
        assertThat(renderedAnnouncements)
                .extracting(announcement -> ((Announcement) announcement).getTitle())
                .containsExactly("Critical newest", "Critical older", "Warning announcement");
        assertThat(result.getResponse().getContentAsString())
                .contains("Critical newest", "Critical older", "Warning announcement")
                .doesNotContain("Info announcement", "Future announcement", "Expired announcement");
    }

    @Test
    void getStart_displaysInfoAnnouncementAsImportantWhenNoHigherPriorityAnnouncementIsActive() throws Exception {
        LocalDateTime now = LocalDateTime.now().withNano(0);
        Announcement info = announcement("Information update", AnnouncementLevel.INFO, now.minusHours(1), null);
        testAnnouncements = announcementRepository.saveAllAndFlush(List.of(info));

        MvcResult result = mockMvc.perform(get("/start"))
                .andExpect(status().isOk())
                .andExpect(view().name("start"))
                .andReturn();

        assertThat(result.getResponse().getContentAsString())
                .contains("Information update", "Information update message", ">Important<");
    }

    private Announcement announcement(String title, AnnouncementLevel level,
                                      LocalDateTime startsAt, LocalDateTime expiresAt) {
        return Announcement.builder()
                .title(title)
                .message(title + " message")
                .level(level)
                .startsAt(startsAt)
                .expiresAt(expiresAt)
                .build();
    }
}
