package uk.gov.justice.laa.portal.landingpage.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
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
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import uk.gov.justice.laa.portal.landingpage.constants.ModelAttributes;
import uk.gov.justice.laa.portal.landingpage.entity.Announcement;
import uk.gov.justice.laa.portal.landingpage.entity.AnnouncementLevel;
import uk.gov.justice.laa.portal.landingpage.repository.AnnouncementRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnnouncementControllerTest {

    private static final String VALID_JSON = """
            {"title":"Service update","message":"Maintenance","level":"WARNING",
             "startsAt":"2026-12-01T09:00","expiresAt":"2026-12-02T09:00"}
            """;
    private static final String DATE_ERROR = "Enter dates in the format 2026-12-01T09:00. Both dates are optional.";

    @Mock
    private AnnouncementRepository repository;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private AnnouncementController controller;
    private ExtendedModelMap model;
    private RedirectAttributesModelMap redirectAttributes;

    @BeforeEach
    void setUp() {
        controller = new AnnouncementController(repository, objectMapper);
        model = new ExtendedModelMap();
        redirectAttributes = new RedirectAttributesModelMap();
    }

    @Test
    void listPopulatesPaginationAndSort() {
        List<Announcement> announcements = List.of(announcement(UUID.randomUUID()), announcement(UUID.randomUUID()));
        Pageable pageable = PageRequest.of(1, 10, Sort.by(Sort.Direction.DESC, "startsAt", "id"));
        when(repository.findAll(pageable)).thenReturn(new PageImpl<>(announcements, pageable, 12));

        assertThat(controller.manageAnnouncements(2, null, false, model)).isEqualTo("manage-announcement");
        assertThat(model.getAttribute(ModelAttributes.PAGE_TITLE)).isEqualTo("Manage announcements");
        assertThat(model.getAttribute("announcements")).isEqualTo(announcements);
        assertThat(model.getAttribute("page")).isEqualTo(2);
        assertThat(model.getAttribute("totalPages")).isEqualTo(2);
        assertThat(model.getAttribute("totalAnnouncements")).isEqualTo(12L);
        assertThat(model.getAttribute("firstAnnouncement")).isEqualTo(11L);
        assertThat(model.getAttribute("lastAnnouncement")).isEqualTo(12L);
        assertThat(model.getAttribute("showForm")).isNull();
    }

    @Test
    void pageBelowOneIsClampedAndEmptyListHasZeroRange() {
        stubEmptyPage();

        controller.manageAnnouncements(-1, null, false, model);

        assertThat(model.getAttribute("page")).isEqualTo(1);
        assertThat(model.getAttribute("totalPages")).isEqualTo(0);
        assertThat(model.getAttribute("firstAnnouncement")).isEqualTo(0L);
        assertThat(model.getAttribute("lastAnnouncement")).isEqualTo(0L);
        verify(repository).findAll(PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "startsAt", "id")));
    }

    @Test
    void pagePastEndIsClampedToLastPage() {
        Pageable requested = PageRequest.of(5, 10, Sort.by(Sort.Direction.DESC, "startsAt", "id"));
        Pageable last = PageRequest.of(1, 10, Sort.by(Sort.Direction.DESC, "startsAt", "id"));
        when(repository.findAll(requested)).thenReturn(new PageImpl<>(List.of(), requested, 12));
        when(repository.findAll(last)).thenReturn(new PageImpl<>(List.of(announcement(UUID.randomUUID())), last, 12));

        controller.manageAnnouncements(6, null, false, model);

        assertThat(model.getAttribute("page")).isEqualTo(2);
        assertThat(model.getAttribute("firstAnnouncement")).isEqualTo(11L);
        verify(repository).findAll(last);
    }

    @Test
    void createFormContainsExampleJson() throws Exception {
        stubEmptyPage();

        controller.manageAnnouncements(1, null, true, model);

        assertThat(model.getAttribute("showForm")).isEqualTo(true);
        var json = objectMapper.readTree((String) model.getAttribute("announcementJson"));
        assertThat(json.get("title").asText()).isEmpty();
        assertThat(json.get("message").asText()).isEmpty();
        assertThat(json.get("level").asText()).isEqualTo("INFO");
        assertThat(json.get("startsAt").isNull()).isTrue();
        assertThat(json.get("expiresAt").isNull()).isTrue();
    }

    @ParameterizedTest
    @MethodSource("expiryDates")
    void selectedAnnouncementPopulatesForm(LocalDateTime expiresAt) throws Exception {
        UUID id = UUID.randomUUID();
        Announcement announcement = announcement(id);
        announcement.setExpiresAt(expiresAt);
        when(repository.findById(id)).thenReturn(Optional.of(announcement));
        stubEmptyPage();

        controller.manageAnnouncements(1, id, true, model);

        assertThat(model.getAttribute("selected")).isEqualTo(id);
        assertThat(model.getAttribute("showForm")).isEqualTo(true);
        var json = objectMapper.readTree((String) model.getAttribute("announcementJson"));
        assertThat(json.get("title").asText()).isEqualTo("Original");
        assertThat(json.get("level").asText()).isEqualTo("INFO");
        assertThat(json.get("startsAt").asText()).isEqualTo("2026-12-01T09:00");
        if (expiresAt == null) {
            assertThat(json.get("expiresAt").isNull()).isTrue();
        } else {
            assertThat(json.get("expiresAt").asText()).isEqualTo(expiresAt.toString());
        }
    }

    static Stream<Arguments> expiryDates() {
        return Stream.of(Arguments.of((Object) null), Arguments.of(LocalDateTime.parse("2026-12-02T09:00")));
    }

    @Test
    void createSavesValidAnnouncementAndRedirects() {
        assertThat(controller.createAnnouncement(VALID_JSON, 3, model, redirectAttributes))
                .isEqualTo("redirect:/admin/manage-announcements?page=3");

        ArgumentCaptor<Announcement> saved = ArgumentCaptor.forClass(Announcement.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getTitle()).isEqualTo("Service update");
        assertThat(saved.getValue().getMessage()).isEqualTo("Maintenance");
        assertThat(saved.getValue().getLevel()).isEqualTo(AnnouncementLevel.WARNING);
        assertThat(saved.getValue().getStartsAt()).isEqualTo(LocalDateTime.parse("2026-12-01T09:00"));
        assertThat(saved.getValue().getExpiresAt()).isEqualTo(LocalDateTime.parse("2026-12-02T09:00"));
        assertThat(redirectAttributes.getFlashAttributes().get("successMessage")).isEqualTo("Announcement created.");
    }

    @Test
    void createDefaultsOptionalDatesAndClampsRedirectPage() {
        LocalDate before = LocalDate.now();
        String json = """
                {"title":"Update","message":"Message","level":"INFO","startsAt":null}
                """;
        assertThat(controller.createAnnouncement(json, 0, model, redirectAttributes))
                .isEqualTo("redirect:/admin/manage-announcements?page=1");
        LocalDate after = LocalDate.now();

        ArgumentCaptor<Announcement> saved = ArgumentCaptor.forClass(Announcement.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getStartsAt()).isBetween(before.atStartOfDay(), after.atStartOfDay());
        assertThat(saved.getValue().getExpiresAt()).isNull();
    }

    @Test
    void createAcceptsMaximumTextLengthsAndCriticalLevel() {
        String title = "t".repeat(40);
        String message = "m".repeat(280);
        String json = "{\"title\":\"" + title + "\",\"message\":\"" + message + "\",\"level\":\"CRITICAL\"}";

        assertThat(controller.createAnnouncement(json, 1, model, redirectAttributes))
                .isEqualTo("redirect:/admin/manage-announcements?page=1");

        ArgumentCaptor<Announcement> saved = ArgumentCaptor.forClass(Announcement.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getTitle()).isEqualTo(title);
        assertThat(saved.getValue().getMessage()).isEqualTo(message);
        assertThat(saved.getValue().getLevel()).isEqualTo(AnnouncementLevel.CRITICAL);
    }

    @Test
    void updateChangesExistingAnnouncement() {
        UUID id = UUID.randomUUID();
        Announcement existing = announcement(id);
        when(repository.findById(id)).thenReturn(Optional.of(existing));

        assertThat(controller.updateAnnouncement(id, VALID_JSON, 2, model, redirectAttributes))
                .isEqualTo("redirect:/admin/manage-announcements?page=2");
        verify(repository).save(existing);
        assertThat(existing.getId()).isEqualTo(id);
        assertThat(existing.getTitle()).isEqualTo("Service update");
        assertThat(existing.getMessage()).isEqualTo("Maintenance");
        assertThat(existing.getLevel()).isEqualTo(AnnouncementLevel.WARNING);
        assertThat(existing.getStartsAt()).isEqualTo(LocalDateTime.parse("2026-12-01T09:00"));
        assertThat(existing.getExpiresAt()).isEqualTo(LocalDateTime.parse("2026-12-02T09:00"));
        assertThat(redirectAttributes.getFlashAttributes().get("successMessage")).isEqualTo("Announcement updated.");
    }

    @ParameterizedTest
    @MethodSource("invalidJson")
    void invalidCreatePreservesInputAndDoesNotSave(String json, String error) {
        stubEmptyPage();

        assertThat(controller.createAnnouncement(json, 1, model, redirectAttributes)).isEqualTo("manage-announcement");
        assertThat(model.getAttribute("jsonError")).isEqualTo(error);
        assertThat(model.getAttribute("announcementJson")).isEqualTo(json);
        assertThat(model.getAttribute("showForm")).isEqualTo(true);
        assertThat(redirectAttributes.getFlashAttributes()).isEmpty();
        verify(repository, never()).save(any());
    }

    static Stream<Arguments> invalidJson() {
        String titleError = "Enter a title as text, using no more than 40 characters.";
        String messageError = "Enter a message as text, using no more than 280 characters.";
        String levelError = "Enter a level of INFO, WARNING or CRITICAL.";
        return Stream.of(
                Arguments.of("x".repeat(10001), "The JSON must be no more than 10,000 characters."),
                Arguments.of("{", "Enter a valid JSON object."),
                Arguments.of("", "Enter a valid JSON object."),
                Arguments.of("null", "Enter a valid JSON object."),
                Arguments.of("[]", "Enter a valid JSON object."),
                Arguments.of("{} {}", "Enter a valid JSON object."),
                Arguments.of("{\"title\":\"a\",\"title\":\"b\"}", "Enter a valid JSON object."),
                Arguments.of("{\"extra\":true}", "Use only the fields shown in the example."),
                Arguments.of("{\"message\":\"m\",\"level\":\"INFO\"}", titleError),
                Arguments.of("{\"title\":null}", titleError),
                Arguments.of("{\"title\":123}", titleError),
                Arguments.of("{\"title\":\"  \"}", titleError),
                Arguments.of("{\"title\":\"" + "x".repeat(41) + "\"}", titleError),
                Arguments.of("{\"title\":\"t\"}", messageError),
                Arguments.of("{\"title\":\"t\",\"message\":false}", messageError),
                Arguments.of("{\"title\":\"t\",\"message\":\"" + "x".repeat(281) + "\"}", messageError),
                Arguments.of("{\"title\":\"t\",\"message\":\"m\"}", levelError),
                Arguments.of("{\"title\":\"t\",\"message\":\"m\",\"level\":\"unknown\"}", levelError),
                Arguments.of("{\"title\":\"t\",\"message\":\"m\",\"level\":\"INFO\",\"startsAt\":123}", DATE_ERROR),
                Arguments.of("{\"title\":\"t\",\"message\":\"m\",\"level\":\"INFO\",\"expiresAt\":\" \"}", DATE_ERROR),
                Arguments.of("{\"title\":\"t\",\"message\":\"m\",\"level\":\"INFO\",\"startsAt\":\"bad\"}", DATE_ERROR),
                Arguments.of("{\"title\":\"t\",\"message\":\"m\",\"level\":\"INFO\",\"expiresAt\":\"bad\"}", DATE_ERROR),
                Arguments.of("""
                        {"title":"t","message":"m","level":"INFO",
                         "startsAt":"2026-12-01T09:00","expiresAt":"2026-12-01T09:00"}
                        """, "The expiry date must be after the start date."),
                Arguments.of("""
                        {"title":"t","message":"m","level":"INFO",
                         "startsAt":"2026-12-02T09:00","expiresAt":"2026-12-01T09:00"}
                        """, "The expiry date must be after the start date."));
    }

    @Test
    void invalidUpdatePreservesSelectionAndDoesNotChangeEntity() {
        UUID id = UUID.randomUUID();
        Announcement existing = announcement(id);
        when(repository.findById(id)).thenReturn(Optional.of(existing));
        stubEmptyPage();
        String invalid = "{\"title\":\"\"}";

        assertThat(controller.updateAnnouncement(id, invalid, 1, model, redirectAttributes))
                .isEqualTo("manage-announcement");
        assertThat(model.getAttribute("selected")).isEqualTo(id);
        assertThat(model.getAttribute("announcementJson")).isEqualTo(invalid);
        assertThat(model.getAttribute("jsonError")).isEqualTo("Enter a title as text, using no more than 40 characters.");
        assertThat(existing.getTitle()).isEqualTo("Original");
        verify(repository, never()).save(any());
    }

    @Test
    void missingAnnouncementReturnsNotFoundForSelectionAndUpdate() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.manageAnnouncements(1, id, false, model))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> controller.updateAnnouncement(id, VALID_JSON, 1, model, redirectAttributes))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(repository, never()).save(any());
    }

    private void stubEmptyPage() {
        when(repository.findAll(any(Pageable.class))).thenAnswer(invocation -> Page.empty(invocation.getArgument(0)));
    }

    private Announcement announcement(UUID id) {
        return Announcement.builder()
                .id(id)
                .title("Original")
                .message("Original message")
                .level(AnnouncementLevel.INFO)
                .startsAt(LocalDateTime.parse("2026-12-01T09:00"))
                .build();
    }
}
