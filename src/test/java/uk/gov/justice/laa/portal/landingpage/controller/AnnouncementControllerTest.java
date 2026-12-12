package uk.gov.justice.laa.portal.landingpage.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import uk.gov.justice.laa.portal.landingpage.dto.AnnouncementForm;
import uk.gov.justice.laa.portal.landingpage.entity.Announcement;
import uk.gov.justice.laa.portal.landingpage.entity.AnnouncementLevel;
import uk.gov.justice.laa.portal.landingpage.repository.AnnouncementRepository;
import uk.gov.justice.laa.portal.landingpage.service.AnnouncementService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnnouncementControllerTest {
    @Mock
    private AnnouncementRepository repository;
    private AnnouncementController controller;
    private ExtendedModelMap model;
    private RedirectAttributesModelMap redirects;

    @BeforeEach
    void setUp() {
        controller = new AnnouncementController(new AnnouncementService(repository));
        model = new ExtendedModelMap();
        redirects = new RedirectAttributesModelMap();
    }

    @Test
    void listPopulatesPaginationAndSort() {
        Pageable pageable = PageRequest.of(1, 10, Sort.by(Sort.Direction.DESC, "startsAt", "id"));
        Announcement announcement = announcement(UUID.randomUUID());
        when(repository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(announcement), pageable, 12));
        assertThat(controller.manageAnnouncements(2, null, false, model)).isEqualTo("manage-announcement");
        assertThat(model.getAttribute("announcements")).isEqualTo(List.of(announcement));
        assertThat(model.getAttribute("page")).isEqualTo(2);
        assertThat(model.getAttribute("firstAnnouncement")).isEqualTo(11L);
    }

    @Test
    void pageIsClampedAtBothEnds() {
        Pageable first = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "startsAt", "id"));
        Pageable requested = PageRequest.of(5, 10, Sort.by(Sort.Direction.DESC, "startsAt", "id"));
        when(repository.findAll(first)).thenReturn(Page.empty(first));
        when(repository.findAll(requested)).thenReturn(Page.empty(requested));
        controller.manageAnnouncements(-1, null, false, model);
        assertThat(model.getAttribute("page")).isEqualTo(1);
        controller.manageAnnouncements(6, null, false, model);
        assertThat(model.getAttribute("page")).isEqualTo(1);
    }

    @Test
    void createAndEditFormsArePopulated() {
        UUID id = UUID.randomUUID();
        Announcement existing = announcement(id);
        when(repository.findById(id)).thenReturn(Optional.of(existing));
        when(repository.findAll(any(Pageable.class))).thenAnswer(invocation -> Page.empty(invocation.getArgument(0)));
        controller.manageAnnouncements(1, null, true, model);
        assertThat(((AnnouncementForm) model.getAttribute("announcementForm")).getLevel()).isEqualTo(AnnouncementLevel.INFO);
        controller.manageAnnouncements(1, id, false, model);
        AnnouncementForm form = (AnnouncementForm) model.getAttribute("announcementForm");
        assertThat(form.getTitle()).isEqualTo("Original");
        assertThat(form.getStartsAt()).isEqualTo(existing.getStartsAt());
        assertThat(model.getAttribute("selected")).isEqualTo(id);
    }

    @Test
    void createAndUpdateUseFormValues() {
        AnnouncementForm form = form();
        BeanPropertyBindingResult errors = new BeanPropertyBindingResult(form, "announcementForm");
        LocalDate before = LocalDate.now();
        assertThat(controller.createAnnouncement(form, errors, 0, model, redirects))
                .isEqualTo("redirect:/admin/manage-announcements?page=1");
        ArgumentCaptor<Announcement> saved = ArgumentCaptor.forClass(Announcement.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getStartsAt()).isBetween(before.atStartOfDay(), LocalDate.now().atStartOfDay());
        assertThat(saved.getValue().getTitle()).isEqualTo("Updated");

        UUID id = UUID.randomUUID();
        Announcement existing = announcement(id);
        when(repository.findById(id)).thenReturn(Optional.of(existing));
        assertThat(controller.updateAnnouncement(id, form, errors, 2, model, redirects))
                .isEqualTo("redirect:/admin/manage-announcements?page=2");
        assertThat(existing.getTitle()).isEqualTo("Updated");
        verify(repository).save(existing);
    }

    @Test
    void invalidDateRangePreservesFormAndDoesNotSave() {
        UUID id = UUID.randomUUID();
        Announcement existing = announcement(id);
        AnnouncementForm form = form();
        form.setStartsAt(LocalDateTime.parse("2026-12-02T09:00"));
        form.setExpiresAt(LocalDateTime.parse("2026-12-01T09:00"));
        BeanPropertyBindingResult errors = new BeanPropertyBindingResult(form, "announcementForm");
        when(repository.findById(id)).thenReturn(Optional.of(existing));
        when(repository.findAll(any(Pageable.class))).thenAnswer(invocation -> Page.empty(invocation.getArgument(0)));
        assertThat(controller.updateAnnouncement(id, form, errors, 1, model, redirects)).isEqualTo("manage-announcement");
        assertThat(errors.hasFieldErrors("expiresAt")).isTrue();
        assertThat(existing.getTitle()).isEqualTo("Original");
        assertThat(model.getAttribute("selected")).isEqualTo(id);
        verify(repository, never()).save(any());
    }

    @Test
    void deleteAndMissingIds() {
        UUID id = UUID.randomUUID();
        Announcement existing = announcement(id);
        when(repository.findById(id)).thenReturn(Optional.of(existing));
        assertThat(controller.deleteAnnouncement(id, 2, redirects)).isEqualTo("redirect:/admin/manage-announcements?page=2");
        verify(repository).delete(existing);
        UUID missing = UUID.randomUUID();
        when(repository.findById(missing)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> controller.deleteAnnouncement(missing, 1, redirects))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    private AnnouncementForm form() {
        AnnouncementForm form = new AnnouncementForm();
        form.setTitle("Updated");
        form.setMessage("Message");
        form.setLevel(AnnouncementLevel.WARNING);
        return form;
    }

    private Announcement announcement(UUID id) {
        return Announcement.builder().id(id).title("Original").message("Message").level(AnnouncementLevel.INFO)
                .startsAt(LocalDateTime.parse("2026-12-01T09:00")).build();
    }
}
