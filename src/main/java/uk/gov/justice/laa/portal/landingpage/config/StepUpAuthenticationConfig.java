package uk.gov.justice.laa.portal.landingpage.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;

@Configuration
public class StepUpAuthenticationConfig {

    private final boolean enabled;
    private final String authenticationContext;

    public StepUpAuthenticationConfig(
            @Value("${feature.flag.step-up.authentication.enabled:false}") boolean enabled,
            @Value("${step-up.authentication-context:c1}") String authenticationContext) {
        this.enabled = enabled;
        this.authenticationContext = authenticationContext;
    }

    @Bean
    public AcrsContextChecker acrsContextChecker(
            @Qualifier("stepUpJwtDecoder") JwtDecoder jwtDecoder) {
        return new AcrsContextChecker(jwtDecoder);
    }

    @Bean
    public StepUpRouteMatcher stepUpRouteMatcher() {
        return new StepUpRouteMatcher();
    }

    @Bean
    public StepUpAuthenticationFilter stepUpAuthenticationFilter(
            AcrsContextChecker acrsContextChecker,
            StepUpRouteMatcher stepUpRouteMatcher) {
        return new StepUpAuthenticationFilter(acrsContextChecker, stepUpRouteMatcher,
                enabled, authenticationContext);
    }
}