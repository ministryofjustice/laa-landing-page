package uk.gov.justice.laa.portal.landingpage.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import uk.gov.justice.laa.portal.landingpage.entity.Announcement;
import uk.gov.justice.laa.portal.landingpage.entity.AnnouncementLevel;
import uk.gov.justice.laa.portal.landingpage.repository.AnnouncementRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AnnouncementServiceTest {
    private final AnnouncementRepository repository = mock(AnnouncementRepository.class);
    private final AnnouncementService service = new AnnouncementService(repository);

    @Test
    void saveDefaultsStartAndRejectsInvalidExpiry() {
        Announcement announcement = Announcement.builder().build();
        LocalDate before = LocalDate.now();
        service.save(announcement);
        assertThat(announcement.getStartsAt()).isBetween(before.atStartOfDay(), LocalDate.now().atStartOfDay());
        verify(repository).save(announcement);

        Announcement invalid = Announcement.builder().startsAt(LocalDateTime.parse("2027-01-02T00:00"))
                .expiresAt(LocalDateTime.parse("2027-01-02T00:00")).build();
        assertThatThrownBy(() -> service.save(invalid))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(repository, never()).save(invalid);
    }

    @Test
    void listsKeepPublicAndApiFiltersSeparate() {
        PageRequest page = PageRequest.of(0, 3);
        service.findActive(page);
        service.findActiveAndQueued();
        verify(repository).findActiveAnnouncements(any(LocalDateTime.class),
                eq(AnnouncementLevel.CRITICAL), eq(AnnouncementLevel.WARNING), eq(page));
        verify(repository).findActiveAndQueuedAnnouncements(any(LocalDateTime.class),
                eq(AnnouncementLevel.CRITICAL), eq(AnnouncementLevel.WARNING));
    }

    @Test
    void deleteUsesSharedLookupAndMissingIdReturnsNotFound() {
        UUID id = UUID.randomUUID();
        Announcement announcement = Announcement.builder().id(id).build();
        when(repository.findById(id)).thenReturn(Optional.of(announcement));
        service.delete(id);
        verify(repository).delete(announcement);
        UUID missing = UUID.randomUUID();
        assertThatThrownBy(() -> service.delete(missing))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }
}
