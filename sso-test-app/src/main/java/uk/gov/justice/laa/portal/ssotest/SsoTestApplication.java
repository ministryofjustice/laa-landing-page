package uk.gov.justice.laa.portal.ssotest;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Diagnostic Entra OIDC client that shows the tokens issued at sign-in. Intended for DEV and TEST only.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class SsoTestApplication {

    public static void main(String[] args) {
        SpringApplication.run(SsoTestApplication.class, args);
    }
}
