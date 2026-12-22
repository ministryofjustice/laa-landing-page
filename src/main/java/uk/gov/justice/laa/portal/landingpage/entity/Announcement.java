package uk.gov.justice.laa.portal.landingpage.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.SuperBuilder;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "announcement")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@ToString(callSuper = true, doNotUseGetters = true)
public class Announcement extends BaseEntity {

    @Column(name = "title", nullable = false, length = 40)
    @NotNull
    @Size(max = 40)
    private String title;

    @Column(name = "message", nullable = false, length = 280)
    @NotNull
    @Size(max = 280)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(name = "level", nullable = false, length = 255)
    @NotNull
    private AnnouncementLevel level;

    @Column(name = "created_at", nullable = false, updatable = false)
    @CreatedDate
    @NotNull
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    @LastModifiedDate
    @NotNull
    private LocalDateTime updatedAt;

    @Column(name = "starts_at", nullable = false)
    @NotNull
    private LocalDateTime startsAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;
}
