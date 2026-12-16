package uk.gov.justice.laa.portal.landingpage.controller;

import jakarta.transaction.Transactional;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import uk.gov.justice.laa.portal.landingpage.dto.AnnouncementBadRequestResponse;
import uk.gov.justice.laa.portal.landingpage.dto.AnnouncementCreatedResponse;
import uk.gov.justice.laa.portal.landingpage.dto.AnnouncementNotFoundResponse;
import uk.gov.justice.laa.portal.landingpage.dto.AnnouncementPatchDeleteResponse;
import uk.gov.justice.laa.portal.landingpage.dto.AnnouncementPatchRequest;
import uk.gov.justice.laa.portal.landingpage.dto.AnnouncementRequest;
import uk.gov.justice.laa.portal.landingpage.dto.AnnouncementResponse;
import uk.gov.justice.laa.portal.landingpage.dto.AnnouncementValidationErrorResponse;
import uk.gov.justice.laa.portal.landingpage.entity.Announcement;
import uk.gov.justice.laa.portal.landingpage.service.AnnouncementService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/laa/announcements")
public class AnnouncementApiController {

    private static final String MANAGE_ANNOUNCEMENTS = "@accessControlService.authenticatedUserHasPermission("
            + "T(uk.gov.justice.laa.portal.landingpage.entity.Permission).MANAGE_SERVICE_ANNOUNCEMENTS)";

    private final AnnouncementService announcementService;

    @GetMapping
    public List<AnnouncementResponse> getAnnouncements() {
        return announcementService.findActiveAndQueued()
                .stream()
                .map(AnnouncementResponse::from)
                .toList();
    }

    @PostMapping
    @PreAuthorize(MANAGE_ANNOUNCEMENTS)
    public ResponseEntity<AnnouncementCreatedResponse> createAnnouncement(@Valid @RequestBody AnnouncementRequest request) {
        Announcement announcement = Announcement.builder()
                .title(request.getTitle())
                .message(request.getMessage())
                .level(request.getLevel())
                .startsAt(request.getStartsAt())
                .expiresAt(request.getExpiresAt())
                .build();
        Announcement saved = announcementService.save(announcement);
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(saved.getId())
                .toUri();
        return ResponseEntity.created(location)
                .body(new AnnouncementCreatedResponse(true, "Announcement created successfully.", saved.getId()));
    }

    @GetMapping("/{id}")
    public AnnouncementResponse getAnnouncement(@PathVariable UUID id) {
        return AnnouncementResponse.from(announcementService.findActiveOrQueued(id));
    }

    @Transactional
    @PatchMapping("/{id}")
    @PreAuthorize(MANAGE_ANNOUNCEMENTS)
    public AnnouncementPatchDeleteResponse updateAnnouncement(@PathVariable UUID id,
                                                              @RequestBody AnnouncementPatchRequest patch) {
        if (!patch.hasFields()) {
            throw badRequest();
        }
        Announcement announcement = announcementService.findById(id);
        if (patch.titlePresent()) {
            announcement.setTitle(patch.getTitle());
        }
        if (patch.messagePresent()) {
            announcement.setMessage(patch.getMessage());
        }
        if (patch.levelPresent()) {
            announcement.setLevel(patch.getLevel());
        }
        if (patch.startsAtPresent()) {
            announcement.setStartsAt(patch.getStartsAt());
        }
        if (patch.expiresAtPresent()) {
            announcement.setExpiresAt(patch.getExpiresAt());
        }

        announcementService.save(announcement);
        return new AnnouncementPatchDeleteResponse(true, "Announcement updated successfully.");
    }

    @Transactional
    @DeleteMapping("/{id}")
    @PreAuthorize(MANAGE_ANNOUNCEMENTS)
    public AnnouncementPatchDeleteResponse deleteAnnouncement(@PathVariable UUID id) {
        announcementService.delete(id);
        return new AnnouncementPatchDeleteResponse(true, "Announcement deleted successfully.");
    }

    @RequestMapping(value = {"", "/"}, method = {RequestMethod.PATCH, RequestMethod.DELETE})
    @PreAuthorize(MANAGE_ANNOUNCEMENTS)
    public ResponseEntity<AnnouncementBadRequestResponse> missingAnnouncementId() {
        return ResponseEntity.badRequest().body(AnnouncementBadRequestResponse.of("Announcement ID is required"));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<?> handleResponseStatus(ResponseStatusException exception, HttpServletRequest request) {
        if (("POST".equals(request.getMethod()) || "PATCH".equals(request.getMethod()))
                && exception.getStatusCode().value() == HttpStatus.BAD_REQUEST.value()) {
            assert exception.getReason() != null;
            return ResponseEntity.badRequest().body(AnnouncementValidationErrorResponse.of(List.of(exception.getReason())));
        }
        if (exception.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(AnnouncementNotFoundResponse.announcementNotFound());
        }
        assert exception.getReason() != null;
        return ResponseEntity.status(exception.getStatusCode()).body(Map.of("error", exception.getReason()));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<?> handleTypeMismatch(MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        if (("PATCH".equals(request.getMethod()) || "DELETE".equals(request.getMethod()))
                && "id".equals(exception.getName())) {
            return ResponseEntity.badRequest().body(AnnouncementBadRequestResponse.of("Announcement ID must be a valid UUID"));
        }
        return ResponseEntity.badRequest().body(Map.of("error", "Invalid request"));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, String>> handleAccessDenied(AccessDeniedException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Access denied"));
    }

    private ResponseStatusException badRequest() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one field must be provided for update");
    }
}
