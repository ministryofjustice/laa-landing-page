package uk.gov.justice.laa.portal.landingpage.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

@Controller
public class ReauthenticationController {

    private final ClientRegistrationRepository registrations;

    public ReauthenticationController(ClientRegistrationRepository registrations) {
        this.registrations = registrations;
    }

    @GetMapping("/reauthenticate/{registrationId}")
    public String reauthenticate(@PathVariable String registrationId, Model model) {
        if (registrations.findByRegistrationId(registrationId) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("registrationId", registrationId);
        model.addAttribute("pageTitle", "Sign in");
        return "reauthenticate";
    }
}
