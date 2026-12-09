package uk.gov.justice.laa.portal.landingpage.repository;

import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import uk.gov.justice.laa.portal.landingpage.config.JpaConfig;
import uk.gov.justice.laa.portal.landingpage.entity.Announcement;
import uk.gov.justice.laa.portal.landingpage.entity.AnnouncementLevel;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(JpaConfig.class)
class AnnouncementRepositoryIntegrationTest extends BaseRepositoryTest {

    @Autowired
    private AnnouncementRepository repository;

    @Test
    void findActiveAnnouncementsFiltersDatesOrdersLevelsAndLimitsResults() {
        LocalDateTime now = LocalDateTime.now().withNano(0);
        Announcement criticalNewest = save("Critical newest", AnnouncementLevel.CRITICAL, now, now.plusHours(1));
        Announcement criticalOlder = save("Critical older", AnnouncementLevel.CRITICAL, now.minusHours(1), null);
        Announcement warning = save("Warning", AnnouncementLevel.WARNING, now.minusHours(2), null);
        Announcement info = save("Info", AnnouncementLevel.INFO, now.minusHours(3), null);
        Announcement future = save("Future", AnnouncementLevel.CRITICAL, now.plusMinutes(1), null);
        Announcement expired = save("Expired", AnnouncementLevel.CRITICAL, now.minusHours(1), now);

        List<Announcement> active = repository.findActiveAnnouncements(
                now, AnnouncementLevel.CRITICAL, AnnouncementLevel.WARNING, PageRequest.of(0, 10));

        assertThat(active)
                .extracting(Announcement::getId)
                .containsExactly(criticalNewest.getId(), criticalOlder.getId(), warning.getId(), info.getId());

        List<Announcement> firstPage = repository.findActiveAnnouncements(
                now, AnnouncementLevel.CRITICAL, AnnouncementLevel.WARNING, PageRequest.of(0, 3));
        assertThat(firstPage)
                .extracting(Announcement::getId)
                .containsExactly(criticalNewest.getId(), criticalOlder.getId(), warning.getId());

        List<Announcement> secondPage = repository.findActiveAnnouncements(
                now, AnnouncementLevel.CRITICAL, AnnouncementLevel.WARNING, PageRequest.of(1, 3));
        assertThat(secondPage)
                .extracting(Announcement::getId)
                .containsExactly(info.getId());

        List<Announcement> activeAndQueued = repository.findActiveAndQueuedAnnouncements(
                now, AnnouncementLevel.CRITICAL, AnnouncementLevel.WARNING);
        assertThat(activeAndQueued)
                .extracting(Announcement::getId)
                .containsExactly(future.getId(), criticalNewest.getId(), criticalOlder.getId(), warning.getId(), info.getId());

        assertThat(repository.findActiveOrQueuedAnnouncementById(criticalNewest.getId(), now)).isPresent();
        assertThat(repository.findActiveOrQueuedAnnouncementById(criticalOlder.getId(), now)).isPresent();
        assertThat(repository.findActiveOrQueuedAnnouncementById(future.getId(), now)).isPresent();
        assertThat(repository.findActiveOrQueuedAnnouncementById(expired.getId(), now)).isEmpty();
    }

    private Announcement save(String title, AnnouncementLevel level, LocalDateTime startsAt, LocalDateTime expiresAt) {
        return repository.saveAndFlush(Announcement.builder()
                .title(title)
                .message(title + " message")
                .level(level)
                .startsAt(startsAt)
                .expiresAt(expiresAt)
                .build());
    }
}
