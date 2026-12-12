package uk.gov.justice.laa.portal.landingpage.playwright.tests;

import com.microsoft.playwright.Route;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.ClientAuthorizationRequiredException;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uk.gov.justice.laa.portal.landingpage.playwright.common.BaseFrontEndTest;
import uk.gov.justice.laa.portal.landingpage.playwright.common.TestUser;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

@Import(ReauthenticationTest.TestEndpoints.class)
class ReauthenticationTest extends BaseFrontEndTest {

    @TestConfiguration
    @RestController
    static class TestEndpoints {

        @GetMapping(value = "/reauth-test-form", produces = MediaType.TEXT_HTML_VALUE)
        String form(@RequestParam String method, CsrfToken csrf) {
            return "<form action='/reauth-test-expired' method='" + method + "'>"
                    + "<input type='hidden' name='" + csrf.getParameterName() + "' value='" + csrf.getToken() + "'>"
                    + "<button type='submit'>Continue</button></form>";
        }

        @RequestMapping("/reauth-test-expired")
        String expired() {
            throw new ClientAuthorizationRequiredException("azure");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"get", "post"})
    void expiredTokenAfterFormSubmissionAllowsUserToSignIn(String method) {
        loginAs(TestUser.GLOBAL_ADMIN.email);
        page.route("**/oauth2/authorization/azure",
                route -> route.fulfill(new Route.FulfillOptions().setStatus(302)
                        .setHeaders(Map.of("Location", "http://127.0.0.1:" + port + "/help"))));
        var response = page.navigate("http://localhost:" + port + "/reauth-test-form?method=" + method);
        assertTrue(response.headerValue("content-security-policy").contains("form-action 'self'"));
        page.locator("button").click();

        assertTrue(page.url().contains("/reauthenticate/azure"));
        assertThat(page.locator("text=Your last action may not have been completed")).isVisible();
        page.locator("a.govuk-button").click();
        assertTrue(page.url().startsWith("http://127.0.0.1:" + port + "/help"));
    }
}
