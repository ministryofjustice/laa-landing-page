package uk.gov.justice.laa.portal.landingpage.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;

import uk.gov.justice.laa.portal.landingpage.constants.ModelAttributes;
import uk.gov.justice.laa.portal.landingpage.entity.Announcement;
import uk.gov.justice.laa.portal.landingpage.entity.AnnouncementLevel;
import uk.gov.justice.laa.portal.landingpage.repository.AnnouncementRepository;

@ExtendWith(MockitoExtension.class)
class StaticPagesControllerTest {

    @Mock
    private AnnouncementRepository announcementRepository;

    @InjectMocks
    private StaticPagesController staticPagesController;

    private Model model;

    @BeforeEach
    void setUp() {
        model = new ExtendedModelMap();
        ReflectionTestUtils.setField(staticPagesController, "unauthenticatedStartPageEnabled", true);
    }

    @Test
    void cookies_shouldReturnCookiesTemplate() {
        // When
        String viewName = staticPagesController.cookies(model);

        // Then
        assertThat(viewName).isEqualTo("footer/cookies");
    }

    @Test
    void cookies_shouldSetPageTitleAttribute() {
        // When
        staticPagesController.cookies(model);

        // Then
        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Cookies");
    }

    @Test
    void cookies_shouldReturnCorrectTemplateAndSetModel() {
        // When
        String viewName = staticPagesController.cookies(model);

        // Then
        assertThat(viewName).isEqualTo("footer/cookies");
        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Cookies");
    }

    @Test
    void cookies_shouldNotModifyExistingModelAttributes() {
        // Given
        model.addAttribute("existingAttribute", "existingValue");

        // When
        staticPagesController.cookies(model);

        // Then
        assertThat(model.getAttribute("existingAttribute")).isEqualTo("existingValue");
        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Cookies");
    }

    @Test
    void accessibility_shouldReturnAccessibilityTemplate() {
        // When
        String viewName = staticPagesController.accessibility(model);

        // Then
        assertThat(viewName).isEqualTo("footer/accessibility");
    }

    @Test
    void accessibility_shouldSetPageTitleAttribute() {
        // When
        staticPagesController.accessibility(model);

        // Then
        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Accessibility");
    }

    @Test
    void accessibility_shouldReturnCorrectTemplateAndSetModel() {
        // When
        String viewName = staticPagesController.accessibility(model);

        // Then
        assertThat(viewName).isEqualTo("footer/accessibility");
        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Accessibility");
    }

    @Test
    void accessibility_shouldNotModifyExistingModelAttributes() {
        // Given
        model.addAttribute("existingAttribute", "existingValue");

        // When
        staticPagesController.accessibility(model);

        // Then
        assertThat(model.getAttribute("existingAttribute")).isEqualTo("existingValue");
        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Accessibility");
    }

    @Test
    void help_shouldReturnCorrectTemplateAndSetModel() {
        String viewName = staticPagesController.help(model);

        assertThat(viewName).isEqualTo("help");
        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Help");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "https://portal-laa.dev.external-identity.service.justice.gov.uk",
        "https://portal-laa.test.external-identity.service.justice.gov.uk",
        "https://laa-sign-in.external-identity.service.justice.gov.uk"
    })
    void start_shouldReturnCorrectTemplateAndSetModel(String externalIdentityServiceLink) {
        ReflectionTestUtils.setField(staticPagesController, "unauthenticatedStartPageEnabled", true);
        ReflectionTestUtils.setField(staticPagesController, "externalIdentityServiceLink", externalIdentityServiceLink);
        model.addAttribute("existingAttribute", "existingValue");

        String viewName = staticPagesController.start(model);

        assertThat(viewName).isEqualTo("start");
        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Start");
        assertThat(model.getAttribute("externalIdentityServiceLink")).isEqualTo(externalIdentityServiceLink);
        assertThat(model.getAttribute("existingAttribute")).isEqualTo("existingValue");
    }

    @Test
    void start_shouldRedirectToHomeWhenDisabled() {
        ReflectionTestUtils.setField(staticPagesController, "unauthenticatedStartPageEnabled", false);

        assertThat(staticPagesController.start(model)).isEqualTo("redirect:/home");
    }

    @Test
    void start_shouldLoadActiveAnnouncementsIntoModel() {
        List<Announcement> announcements = List.of(
                Announcement.builder().title("Maintenance").level(AnnouncementLevel.WARNING).build(),
                Announcement.builder().title("Information").level(AnnouncementLevel.INFO).build());
        when(announcementRepository.findActiveAnnouncements(any(LocalDateTime.class),
                eq(AnnouncementLevel.CRITICAL), eq(AnnouncementLevel.WARNING), eq(PageRequest.of(0, 3))))
                .thenReturn(announcements);
        LocalDateTime before = LocalDateTime.now();

        String viewName = staticPagesController.start(model);
        LocalDateTime after = LocalDateTime.now();

        assertThat(viewName).isEqualTo("start");
        assertThat(model.getAttribute("announcements")).isEqualTo(announcements);
        ArgumentCaptor<LocalDateTime> now = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(announcementRepository).findActiveAnnouncements(now.capture(),
                eq(AnnouncementLevel.CRITICAL), eq(AnnouncementLevel.WARNING), eq(PageRequest.of(0, 3)));
        assertThat(now.getValue()).isBetween(before, after);
    }

    @Test
    void start_shouldDisplayEmptyAnnouncementsWhenNoneAreActive() {
        when(announcementRepository.findActiveAnnouncements(any(LocalDateTime.class),
                eq(AnnouncementLevel.CRITICAL), eq(AnnouncementLevel.WARNING), eq(PageRequest.of(0, 3))))
                .thenReturn(List.of());

        staticPagesController.start(model);

        assertThat(model.getAttribute("announcements")).isEqualTo(List.of());
    }
}
