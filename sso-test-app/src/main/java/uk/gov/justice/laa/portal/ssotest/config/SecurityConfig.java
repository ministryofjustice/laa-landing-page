package uk.gov.justice.laa.portal.ssotest.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

/**
 * Entra login, the OID access gate and the response headers required for a page that displays tokens.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    static final String CONTENT_SECURITY_POLICY = "default-src 'none'; style-src 'self'; img-src 'self'; "
            + "form-action 'self'; frame-ancestors 'none'; base-uri 'none'";

    @Bean
    public OidAllowlistAuthorizationManager oidAllowlistAuthorizationManager(SsoTestProperties properties) {
        return new OidAllowlistAuthorizationManager(properties.allowedOidSet());
    }

    /**
     * Keeps authorized clients (and so the access token) in the user's own session. The default is an
     * application-wide in-memory store keyed by user, so a second sign-in would replace the first session's token.
     */
    @Bean
    public OAuth2AuthorizedClientRepository authorizedClientRepository() {
        return new HttpSessionOAuth2AuthorizedClientRepository();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ClientRegistrationRepository clients,
                                                   OidAllowlistAuthorizationManager allowlist) throws Exception {
        http.authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/css/**", "/signed-out", "/error").permitAll()
                        .anyRequest().access(allowlist))
                .oauth2Login(login -> login
                        .authorizationEndpoint(endpoint -> endpoint
                                .authorizationRequestResolver(new ReauthAuthorizationRequestResolver(clients, "/oauth2/authorization"))))
                .logout(logout -> logout.logoutSuccessUrl("/signed-out").deleteCookies("SSOTESTSESSION"))
                .exceptionHandling(exceptions -> exceptions
                        .accessDeniedHandler((request, response, exception) -> {
                            response.setStatus(HttpStatus.FORBIDDEN.value());
                            // A CSRF failure (for example logout after the session expired) has no signed-in user to show
                            if (!(exception instanceof CsrfException)) {
                                request.getRequestDispatcher("/access-denied").forward(request, response);
                            }
                        }))
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)));
        return http.build();
    }
}
