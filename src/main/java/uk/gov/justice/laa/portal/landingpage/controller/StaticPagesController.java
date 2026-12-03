package uk.gov.justice.laa.portal.landingpage.controller;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import uk.gov.justice.laa.portal.landingpage.constants.ModelAttributes;
import uk.gov.justice.laa.portal.landingpage.entity.AnnouncementLevel;
import uk.gov.justice.laa.portal.landingpage.repository.AnnouncementRepository;

/**
 * Controller for handling static page requests like cookies, privacy policy, etc.
 */
@Controller
public class StaticPagesController {

    @Value("${app.external-identity-service-link}")
    private String externalIdentityServiceLink;

    @Value("${feature.flag.unauthenticated-landing-page:false}")
    private boolean unauthenticatedStartPageEnabled;

    private final AnnouncementRepository announcementRepository;

    public StaticPagesController(AnnouncementRepository announcementRepository) {
        this.announcementRepository = announcementRepository;
    }

    @GetMapping("/cookies")
    public String cookies(Model model) {
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Cookies");
        return "footer/cookies";
    }

    @GetMapping("/accessibility")
    public String accessibility(Model model) {
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Accessibility");
        return "footer/accessibility";
    }

    @GetMapping("/start")
    public String start(Model model) {
        if (!unauthenticatedStartPageEnabled) {
            return "redirect:/home";
        }
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Start");
        model.addAttribute("externalIdentityServiceLink", externalIdentityServiceLink);
        model.addAttribute("announcements", announcementRepository.findActiveAnnouncements(
                LocalDateTime.now(), AnnouncementLevel.CRITICAL, AnnouncementLevel.WARNING, PageRequest.of(0, 3)));
        return "start";
    }

    @GetMapping("/help")
    public String help(Model model) {
        model.addAttribute(ModelAttributes.PAGE_TITLE, "Help");
        return "help";
    }
}
