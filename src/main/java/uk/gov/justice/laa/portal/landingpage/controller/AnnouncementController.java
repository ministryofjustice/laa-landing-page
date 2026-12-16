package uk.gov.justice.laa.portal.landingpage.controller;

import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import uk.gov.justice.laa.portal.landingpage.constants.ModelAttributes;
import uk.gov.justice.laa.portal.landingpage.dto.AnnouncementForm;
import uk.gov.justice.laa.portal.landingpage.entity.Announcement;
import uk.gov.justice.laa.portal.landingpage.service.AnnouncementService;

@Controller
@RequiredArgsConstructor
@PreAuthorize("@accessControlService.authenticatedUserHasPermission(T(uk.gov.justice.laa.portal.landingpage.entity.Permission).MANAGE_SERVICE_ANNOUNCEMENTS)")
public class AnnouncementController {

    private static final int PAGE_SIZE = 10;
    private final AnnouncementService announcementService;

    @GetMapping("/admin/manage-announcements")
    public String manageAnnouncements(@RequestParam(defaultValue = "1") int page,
                                      @RequestParam(required = false) UUID selected,
                                      @RequestParam(defaultValue = "false") boolean create, Model model) {
        if (selected != null) {
            Announcement announcement = announcementService.findById(selected);
            model.addAttribute("announcementForm", AnnouncementForm.from(announcement));
            model.addAttribute("selected", selected);
            model.addAttribute("showForm", true);
        } else if (create) {
            model.addAttribute("showForm", true);
            model.addAttribute("announcementForm", new AnnouncementForm());
        }
        return displayManageAnnouncementPage(page, model);
    }

    private String displayManageAnnouncementPage(int page, Model model) {
        int currentPage = Math.max(1, page);
        Page<Announcement> announcements = announcementService.findAll(
                PageRequest.of(currentPage - 1, PAGE_SIZE, Sort.by(Sort.Direction.DESC, "startsAt", "id")));
        int lastPage = Math.max(1, announcements.getTotalPages());
        if (currentPage > lastPage) {
            currentPage = lastPage;
            announcements = announcementService.findAll(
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
    public String createAnnouncement(@Valid @ModelAttribute("announcementForm") AnnouncementForm form,
                                     BindingResult bindingResult,
                                     @RequestParam(defaultValue = "1") int page,
                                     Model model, RedirectAttributes redirectAttributes) {
        return saveAnnouncement(null, form, bindingResult, page, model, redirectAttributes);
    }

    @Transactional
    @PostMapping("/admin/manage-announcements/{id}/update")
    public String updateAnnouncement(@PathVariable UUID id,
                                     @Valid @ModelAttribute("announcementForm") AnnouncementForm form,
                                     BindingResult bindingResult,
                                     @RequestParam(defaultValue = "1") int page,
                                     Model model, RedirectAttributes redirectAttributes) {
        return saveAnnouncement(announcementService.findById(id), form, bindingResult, page, model, redirectAttributes);
    }

    @Transactional
    @PostMapping("/admin/manage-announcements/{id}/delete")
    public String deleteAnnouncement(@PathVariable UUID id, @RequestParam(defaultValue = "1") int page,
                                     RedirectAttributes redirectAttributes) {
        announcementService.delete(id);
        redirectAttributes.addFlashAttribute("successMessage", "Announcement deleted.");
        return "redirect:/admin/manage-announcements?page=" + Math.max(1, page);
    }

    private String saveAnnouncement(Announcement existing, AnnouncementForm form, BindingResult bindingResult, int page,
                                    Model model, RedirectAttributes redirectAttributes) {
        model.addAttribute("showForm", true);
        if (existing != null) {
            model.addAttribute("selected", existing.getId());
        }

        if (!bindingResult.hasFieldErrors("startsAt") && !bindingResult.hasFieldErrors("expiresAt")
                && announcementService.isInvalidDateRange(form.getStartsAt(), form.getExpiresAt())) {
            bindingResult.rejectValue("expiresAt", "invalidOrder", "The expiry date must be after the start date.");
        }
        if (bindingResult.hasErrors()) {
            return displayManageAnnouncementPage(page, model);
        }

        Announcement announcement = existing != null ? existing : Announcement.builder().build();
        announcement.setTitle(form.getTitle());
        announcement.setMessage(form.getMessage());
        announcement.setLevel(form.getLevel());
        announcement.setStartsAt(form.getStartsAt());
        announcement.setExpiresAt(form.getExpiresAt());
        announcementService.save(announcement);
        redirectAttributes.addFlashAttribute("successMessage", existing == null ? "Announcement created." : "Announcement updated.");
        return "redirect:/admin/manage-announcements?page=" + Math.max(1, page);
    }

}
