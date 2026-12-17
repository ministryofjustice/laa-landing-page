package uk.gov.justice.laa.portal.ssotest.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

class OidAllowlistAuthorizationManagerTest {

    private static final String OID = "3F2A0E11-0000-0000-0000-0000000091C4";

    private Authentication userWithOid(String oid) {
        Map<String, Object> claims = oid == null ? Map.of("sub", "s") : Map.of("sub", "s", "oid", oid);
        OidcIdToken idToken = new OidcIdToken("token", Instant.now(), Instant.now().plusSeconds(60), claims);
        DefaultOidcUser user = new DefaultOidcUser(AuthorityUtils.NO_AUTHORITIES, idToken);
        var authentication = new TestingAuthenticationToken(user, "n/a");
        authentication.setAuthenticated(true);
        return authentication;
    }

    private boolean decide(Set<String> allowed, Authentication authentication) {
        return new OidAllowlistAuthorizationManager(allowed).authorize(() -> authentication, null).isGranted();
    }

    @Test
    void grantsAllowedOidIgnoringCase() {
        assertThat(decide(Set.of(OID.toLowerCase()), userWithOid(OID))).isTrue();
    }

    @Test
    void deniesOidNotOnTheList() {
        assertThat(decide(Set.of("someone-else"), userWithOid(OID))).isFalse();
    }

    @Test
    void deniesEveryoneWhenTheListIsEmpty() {
        assertThat(decide(Set.of(), userWithOid(OID))).isFalse();
    }

    @Test
    void wildcardGrantsAnySignedInUser() {
        assertThat(decide(Set.of("*"), userWithOid(OID))).isTrue();
        assertThat(decide(Set.of("*"), userWithOid(null))).isTrue();
    }

    @Test
    void wildcardStillDeniesAnonymousUsers() {
        var anonymous = new AnonymousAuthenticationToken("key", "anonymous", List.of(() -> "ROLE_ANONYMOUS"));
        assertThat(decide(Set.of("*"), anonymous)).isFalse();
    }

    @Test
    void deniesUsersWithoutAnOidClaim() {
        assertThat(decide(Set.of(OID.toLowerCase()), userWithOid(null))).isFalse();
    }

    @Test
    void deniesAnonymousUsers() {
        var anonymous = new AnonymousAuthenticationToken("key", "anonymous", List.of(() -> "ROLE_ANONYMOUS"));
        assertThat(decide(Set.of(OID.toLowerCase()), anonymous)).isFalse();
    }
}
