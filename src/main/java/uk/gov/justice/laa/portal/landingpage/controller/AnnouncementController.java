package uk.gov.justice.laa.portal.landingpage.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.transaction.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import uk.gov.justice.laa.portal.landingpage.constants.ModelAttributes;
import uk.gov.justice.laa.portal.landingpage.entity.Announcement;
import uk.gov.justice.laa.portal.landingpage.entity.AnnouncementLevel;
import uk.gov.justice.laa.portal.landingpage.repository.AnnouncementRepository;

@Controller
@RequiredArgsConstructor
@PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).MANAGE_SILAS_ANNOUNCEMENTS)")
public class AnnouncementController {

    private static final int PAGE_SIZE = 10;
    private static final Set<String> JSON_FIELDS = Set.of("title", "message", "level", "startsAt", "expiresAt");

    private final AnnouncementRepository announcementRepository;
    private final ObjectMapper objectMapper;

    @GetMapping("/admin/manage-announcements")
    public String manageAnnouncements(@RequestParam(defaultValue = "1") int page,
                                      @RequestParam(required = false) UUID selected,
                                      @RequestParam(defaultValue = "false") boolean create, Model model) {
        if (selected != null) {
            Announcement announcement = findAnnouncement(selected);
            ObjectNode json = objectMapper.createObjectNode();
            json.put("title", announcement.getTitle());
            json.put("message", announcement.getMessage());
            json.put("level", announcement.getLevel().name());
            json.put("startsAt", announcement.getStartsAt().toString());
            if (announcement.getExpiresAt() != null) {
                json.put("expiresAt", announcement.getExpiresAt().toString());
            } else {
                json.putNull("expiresAt");
            }
            model.addAttribute("announcementJson", json.toPrettyString());
            model.addAttribute("selected", selected);
            model.addAttribute("showForm", true);
        } else if (create) {
            model.addAttribute("showForm", true);
            model.addAttribute("announcementJson", """
                    {
                      "title": "",
                      "message": "",
                      "level": "INFO",
                      "startsAt": null,
                      "expiresAt": null
                    }""");
        }
        return displayManageAnnouncementPage(page, model);
    }

    private String displayManageAnnouncementPage(int page, Model model) {
        int currentPage = Math.max(1, page);
        Page<Announcement> announcements = announcementRepository.findAll(
                PageRequest.of(currentPage - 1, PAGE_SIZE, Sort.by(Sort.Direction.DESC, "startsAt", "id")));
        int lastPage = Math.max(1, announcements.getTotalPages());
        if (currentPage > lastPage) {
            currentPage = lastPage;
            announcements = announcementRepository.findAll(
                    PageRequest.of(currentPage - 1, PAGE_SIZE, Sort.by(Sort.Direction.DESC, "startsAt", "id")));
        }

        model.addAttribute(ModelAttributes.PAGE_TITLE, "Manage announcements");
        model.addAttribute("announcements", announcements.getContent());
        model.addAttribute("page", currentPage);
        model.addAttribute("totalPages", announcements.getTotalPages());
        model.addAttribute("totalAnnouncements", announcements.getTotalElements());
        model.addAttribute("firstAnnouncement", announcements.isEmpty() ? 0 : announcements.getPageable().getOffset() + 1);
        model.addAttribute("lastAnnouncement", announcements.getPageable().getOffset() + announcements.getNumberOfElements());
        return "manage-announcement";
    }

    @PostMapping("/admin/manage-announcements/create")
    public String createAnnouncement(@RequestParam(defaultValue = "") String announcementJson,
                                     @RequestParam(defaultValue = "1") int page,
                                     Model model, RedirectAttributes redirectAttributes) {
        return saveAnnouncement(null, announcementJson, page, model, redirectAttributes);
    }

    @Transactional
    @PostMapping("/admin/manage-announcements/{id}/update")
    public String updateAnnouncement(@PathVariable UUID id, @RequestParam(defaultValue = "") String announcementJson,
                                     @RequestParam(defaultValue = "1") int page,
                                     Model model, RedirectAttributes redirectAttributes) {
        return saveAnnouncement(findAnnouncement(id), announcementJson, page, model, redirectAttributes);
    }

    private String saveAnnouncement(Announcement existing, String announcementJson, int page,
                                    Model model, RedirectAttributes redirectAttributes) {
        model.addAttribute("announcementJson", announcementJson);
        model.addAttribute("showForm", true);
        if (existing != null) {
            model.addAttribute("selected", existing.getId());
        }

        if (announcementJson.length() > 10000) {
            return jsonError(page, model, "The JSON must be no more than 10,000 characters.");
        }

        JsonNode json;
        try {
            json = objectMapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                    .readTree(announcementJson);
        } catch (JsonProcessingException e) {
            return jsonError(page, model, "Enter a valid JSON object.");
        }
        if (json == null || !json.isObject()) {
            return jsonError(page, model, "Enter a valid JSON object.");
        }
        var fieldNames = json.fieldNames();
        while (fieldNames.hasNext()) {
            if (!JSON_FIELDS.contains(fieldNames.next())) {
                return jsonError(page, model, "Use only the fields shown in the example.");
            }
        }
        if (isInvalidText(json, "title", 40)) {
            return jsonError(page, model, "Enter a title as text, using no more than 40 characters.");
        }
        if (isInvalidText(json, "message", 280)) {
            return jsonError(page, model, "Enter a message as text, using no more than 280 characters.");
        }
        if (isInvalidText(json, "level", 255)) {
            return jsonError(page, model, "Enter a level of INFO, WARNING or CRITICAL.");
        }
        AnnouncementLevel level;
        try {
            level = AnnouncementLevel.valueOf(json.get("level").textValue());
        } catch (IllegalArgumentException e) {
            return jsonError(page, model, "Enter a level of INFO, WARNING or CRITICAL.");
        }
        if ((json.hasNonNull("startsAt") && isInvalidText(json, "startsAt", 40))
                || (json.hasNonNull("expiresAt") && isInvalidText(json, "expiresAt", 40))) {
            return jsonError(page, model, "Enter dates in the format 2026-12-01T09:00. Both dates are optional.");
        }
        LocalDateTime startsAt;
        LocalDateTime expiresAt;
        try {
            startsAt = json.hasNonNull("startsAt")
                    ? LocalDateTime.parse(json.get("startsAt").textValue()) : LocalDate.now().atStartOfDay();
            expiresAt = json.hasNonNull("expiresAt") ? LocalDateTime.parse(json.get("expiresAt").textValue()) : null;
        } catch (DateTimeParseException e) {
            return jsonError(page, model, "Enter dates in the format 2026-12-01T09:00. Both dates are optional.");
        }
        if (expiresAt != null && !expiresAt.isAfter(startsAt)) {
            return jsonError(page, model, "The expiry date must be after the start date.");
        }

        Announcement announcement = existing != null ? existing : Announcement.builder().build();
        announcement.setTitle(json.get("title").textValue());
        announcement.setMessage(json.get("message").textValue());
        announcement.setLevel(level);
        announcement.setStartsAt(startsAt);
        announcement.setExpiresAt(expiresAt);
        announcementRepository.save(announcement);
        redirectAttributes.addFlashAttribute("successMessage", existing == null ? "Announcement created." : "Announcement updated.");
        return "redirect:/admin/manage-announcements?page=" + Math.max(1, page);
    }

    private Announcement findAnnouncement(UUID id) {
        return announcementRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Announcement not found"));
    }

    private boolean isInvalidText(JsonNode json, String field, int maxLength) {
        JsonNode value = json.get(field);
        return value == null || !value.isTextual() || value.textValue().isBlank()
                || value.textValue().length() > maxLength;
    }

    private String jsonError(int page, Model model, String error) {
        model.addAttribute("jsonError", error);
        return displayManageAnnouncementPage(page, model);
    }
}
