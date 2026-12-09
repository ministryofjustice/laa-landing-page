package uk.gov.justice.laa.portal.landingpage.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;
import uk.gov.justice.laa.portal.landingpage.entity.Announcement;
import uk.gov.justice.laa.portal.landingpage.entity.AnnouncementLevel;

@Getter
@Setter
public class AnnouncementForm {
    @NotBlank(message = "Enter a title")
    @Size(max = 40, message = "Title must be 40 characters or fewer")
    private String title;

    @NotBlank(message = "Enter a message")
    @Size(max = 280, message = "Message must be 280 characters or fewer")
    private String message;

    @NotNull(message = "Select a level")
    private AnnouncementLevel level = AnnouncementLevel.INFO;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime startsAt;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime expiresAt;

    public static AnnouncementForm from(Announcement announcement) {
        AnnouncementForm form = new AnnouncementForm();
        form.setTitle(announcement.getTitle());
        form.setMessage(announcement.getMessage());
        form.setLevel(announcement.getLevel());
        form.setStartsAt(announcement.getStartsAt());
        form.setExpiresAt(announcement.getExpiresAt());
        return form;
    }
}
