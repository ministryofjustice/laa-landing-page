package uk.gov.justice.laa.portal.landingpage.controller;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import uk.gov.justice.laa.portal.landingpage.entity.Announcement;
import uk.gov.justice.laa.portal.landingpage.exception.AnnouncementApiExceptionHandler;
import uk.gov.justice.laa.portal.landingpage.repository.AnnouncementRepository;
import uk.gov.justice.laa.portal.landingpage.service.AnnouncementService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AnnouncementApiErrorTest {
    @Test
    void creationFailureReturnsSafeServerError() throws Exception {
        AnnouncementRepository repository = mock(AnnouncementRepository.class);
        when(repository.save(any(Announcement.class))).thenThrow(new IllegalStateException("private database detail"));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new AnnouncementApiController(new AnnouncementService(repository)))
                .setControllerAdvice(new AnnouncementApiExceptionHandler())
                .build();

        mvc.perform(post("/laa/announcements").contentType("application/json")
                        .content("{\"title\":\"Title\",\"message\":\"Message\",\"level\":\"warning\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().json("""
                        {"success":false,"code":"INTERNAL_SERVER_ERROR","message":"Failed to create announcement"}
                        """, true));
    }

    @Test
    void itemFailuresReturnActionSpecificServerErrors() throws Exception {
        UUID id = UUID.randomUUID();
        Announcement existing = Announcement.builder().title("Title").message("Message")
                .startsAt(LocalDateTime.now()).build();
        AnnouncementRepository repository = mock(AnnouncementRepository.class);
        when(repository.findActiveOrQueuedAnnouncementById(any(), any()))
                .thenThrow(new IllegalStateException("private database detail"));
        when(repository.findById(id)).thenReturn(Optional.of(existing));
        when(repository.save(any(Announcement.class))).thenThrow(new IllegalStateException("private database detail"));
        doThrow(new IllegalStateException("private database detail")).when(repository).delete(existing);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new AnnouncementApiController(new AnnouncementService(repository)))
                .setControllerAdvice(new AnnouncementApiExceptionHandler())
                .build();

        mvc.perform(get("/laa/announcements/{id}", id))
                .andExpect(status().isInternalServerError())
                .andExpect(content().json("""
                        {"success":false,"code":"INTERNAL_SERVER_ERROR","message":"Error retrieving announcement"}
                        """, true));
        mvc.perform(patch("/laa/announcements/{id}", id).contentType("application/json")
                        .content("{\"title\":\"Updated\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().json("""
                        {"success":false,"code":"INTERNAL_SERVER_ERROR","message":"Error updating announcement"}
                        """, true));
        mvc.perform(delete("/laa/announcements/{id}", id))
                .andExpect(status().isInternalServerError())
                .andExpect(content().json("""
                        {"success":false,"code":"INTERNAL_SERVER_ERROR","message":"Error deleting announcement"}
                        """, true));
        mvc.perform(get("/laa/announcements/not-a-uuid"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/laa/announcements/{id}", id).contentType("text/plain").content("invalid"))
                .andExpect(status().isUnsupportedMediaType());
    }
}
