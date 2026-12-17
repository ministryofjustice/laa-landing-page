package uk.gov.justice.laa.portal.ssotest.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.annotation.RegisteredOAuth2AuthorizedClient;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import uk.gov.justice.laa.portal.ssotest.config.EntraClientConfig;
import uk.gov.justice.laa.portal.ssotest.config.SsoTestProperties;

/**
 * The token page and its supporting pages.
 */
@Controller
public class TokenController {

    private final TokenPageService pageService;
    private final SsoTestProperties properties;

    public TokenController(TokenPageService pageService, SsoTestProperties properties) {
        this.pageService = pageService;
        this.properties = properties;
    }

    @GetMapping("/")
    public String index(@AuthenticationPrincipal OidcUser user,
                        @RegisteredOAuth2AuthorizedClient(EntraClientConfig.REGISTRATION_ID) OAuth2AuthorizedClient client,
                        Model model) {
        model.addAttribute("page", pageService.build(user, client));
        return "index";
    }

    /**
     * Target of the access-denied forward. It shows the user's own OID so they can ask to be added to the allowlist.
     */
    @RequestMapping("/access-denied")
    public String accessDenied(@AuthenticationPrincipal OidcUser user, Model model) {
        model.addAttribute("email", TokenPageService.email(user));
        model.addAttribute("oid", user.getClaimAsString("oid"));
        model.addAttribute("environmentName", properties.environmentName());
        return "access-denied";
    }

    @GetMapping("/signed-out")
    public String signedOut(Model model) {
        model.addAttribute("environmentName", properties.environmentName());
        return "signed-out";
    }
}
