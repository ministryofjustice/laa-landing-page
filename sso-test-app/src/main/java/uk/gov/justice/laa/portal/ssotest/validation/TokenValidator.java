package uk.gov.justice.laa.portal.ssotest.validation;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import uk.gov.justice.laa.portal.ssotest.config.SsoTestProperties;
import uk.gov.justice.laa.portal.ssotest.token.DecodedToken;

/**
 * Runs the checks for a token. An access token for another audience, typically Microsoft Graph, is not
 * validated because this app cannot verify it and it will not carry SiLAS claims.
 */
@Service
public class TokenValidator {

    private final SsoTestProperties properties;
    private final Clock clock;
    private final SignatureCheck signatureCheck;
    private final List<TokenCheck> claimChecks = List.of(new IssuerCheck(), new AudienceCheck(), new TimeCheck());
    private final TokenCheck nonceCheck = new NonceCheck();
    private final TokenCheck tenantCheck = new TenantCheck();
    private final TokenCheck enrichmentCheck = new EnrichmentCheck();

    public TokenValidator(SsoTestProperties properties, Clock clock, SignatureVerifier verifier) {
        this.properties = properties;
        this.clock = clock;
        this.signatureCheck = new SignatureCheck(verifier);
    }

    public ValidationOutcome validate(TokenKind kind, DecodedToken token) {
        TokenContext context = new TokenContext(kind, token, properties.clientId(), properties.tenantId(),
                properties.clockSkew(), clock.instant());
        if (kind == TokenKind.ACCESS_TOKEN && !AudienceCheck.isForThisApp(token, properties.clientId())) {
            return notForThisApp(token);
        }
        List<CheckResult> results = new ArrayList<>();
        results.add(signatureCheck.check(context));
        claimChecks.forEach(check -> results.add(check.check(context)));
        if (kind == TokenKind.ID_TOKEN) {
            results.add(nonceCheck.check(context));
        }
        results.add(tenantCheck.check(context));
        CheckResult enrichment = enrichmentCheck.check(context);
        results.add(enrichment);
        return new ValidationOutcome(results, enrichment.status() == Status.MISSING);
    }

    private ValidationOutcome notForThisApp(DecodedToken token) {
        String detail = "aud is " + token.claimAsString("aud") + ", not this app. This is usually a Microsoft Graph token, "
                + "which this app cannot verify. To get a token for this app, add a scope for its API to AZURE_CLIENT_SCOPES.";
        return new ValidationOutcome(List.of(
                new CheckResult("Validation", Status.NOT_VALIDATED, detail),
                new CheckResult(EnrichmentCheck.NAME, Status.INFO, "SiLAS adds claims only to tokens issued for this app")), false);
    }
}
