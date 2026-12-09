package uk.gov.justice.laa.portal.landingpage.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import uk.gov.justice.laa.portal.landingpage.entity.Announcement;
import uk.gov.justice.laa.portal.landingpage.entity.AnnouncementLevel;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AnnouncementRepository extends JpaRepository<Announcement, UUID> {

    @Query("""
            SELECT a FROM Announcement a
            WHERE a.startsAt <= :now
              AND (a.expiresAt IS NULL OR a.expiresAt > :now)
            ORDER BY CASE a.level
                WHEN :critical THEN 0
                WHEN :warning THEN 1
                ELSE 2
            END, a.startsAt DESC, a.updatedAt DESC, a.id DESC
            """)
    List<Announcement> findActiveAnnouncements(@Param("now") LocalDateTime now,
                                               @Param("critical") AnnouncementLevel critical,
                                               @Param("warning") AnnouncementLevel warning,
                                               Pageable pageable);

    @Query("""
            SELECT a FROM Announcement a
            WHERE a.expiresAt IS NULL OR a.expiresAt > :now
            ORDER BY CASE a.level
                WHEN :critical THEN 0
                WHEN :warning THEN 1
                ELSE 2
            END, a.startsAt DESC, a.updatedAt DESC, a.id DESC
            """)
    List<Announcement> findActiveAndQueuedAnnouncements(@Param("now") LocalDateTime now,
                                                        @Param("critical") AnnouncementLevel critical,
                                                        @Param("warning") AnnouncementLevel warning);

    @Query("""
            SELECT a FROM Announcement a
            WHERE a.id = :id
              AND (a.expiresAt IS NULL OR a.expiresAt > :now)
            """)
    Optional<Announcement> findActiveOrQueuedAnnouncementById(@Param("id") UUID id, @Param("now") LocalDateTime now);
}
