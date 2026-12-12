package uk.gov.justice.laa.portal.landingpage.service;

import jakarta.transaction.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import uk.gov.justice.laa.portal.landingpage.entity.Announcement;
import uk.gov.justice.laa.portal.landingpage.entity.AnnouncementLevel;
import uk.gov.justice.laa.portal.landingpage.repository.AnnouncementRepository;

@Service
@RequiredArgsConstructor
public class AnnouncementService {
    private final AnnouncementRepository repository;

    public Page<Announcement> findAll(Pageable pageable) {
        return repository.findAll(pageable);
    }

    public List<Announcement> findActive(Pageable pageable) {
        return repository.findActiveAnnouncements(LocalDateTime.now(), AnnouncementLevel.CRITICAL, AnnouncementLevel.WARNING, pageable);
    }

    public List<Announcement> findActiveAndQueued() {
        return repository.findActiveAndQueuedAnnouncements(LocalDateTime.now(), AnnouncementLevel.CRITICAL, AnnouncementLevel.WARNING);
    }

    public Announcement findActiveOrQueued(UUID id) {
        return repository.findActiveOrQueuedAnnouncementById(id, LocalDateTime.now())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Announcement not found"));
    }

    public Announcement findById(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Announcement not found"));
    }

    public LocalDateTime effectiveStart(LocalDateTime startsAt) {
        return startsAt != null ? startsAt : LocalDate.now().atStartOfDay();
    }

    public boolean isInvalidDateRange(LocalDateTime startsAt, LocalDateTime expiresAt) {
        return expiresAt != null && !expiresAt.isAfter(effectiveStart(startsAt));
    }

    @Transactional
    public Announcement save(Announcement announcement) {
        if (isInvalidDateRange(announcement.getStartsAt(), announcement.getExpiresAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Expiry date must be after the start date.");
        }
        announcement.setStartsAt(effectiveStart(announcement.getStartsAt()));
        return repository.save(announcement);
    }

    @Transactional
    public void delete(UUID id) {
        repository.delete(findById(id));
    }
}
