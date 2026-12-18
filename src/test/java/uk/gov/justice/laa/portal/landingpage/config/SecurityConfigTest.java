package uk.gov.justice.laa.portal.landingpage.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.mockito.ArgumentMatchers.any;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import uk.gov.justice.laa.portal.landingpage.config.jwt.DevJwtDecoderConfig;
import uk.gov.justice.laa.portal.landingpage.service.AuthzOidcUserDetailsService;
import uk.gov.justice.laa.portal.landingpage.service.CustomLogoutHandler;
import uk.gov.justice.laa.portal.landingpage.service.LoginService;

@SpringBootTest(classes = TestController.class)
@Import({SecurityConfig.class, SecurityConfigTest.TestJwtDecoderConfig.class,
    SecurityConfigTest.OauthClientTestConfig.class, SecurityConfigTest.PublicPagesTestController.class})
@ActiveProfiles("test")
class SecurityConfigTest {

    @TestConfiguration
    static class TestJwtDecoderConfig {
        @Bean
        JwtDecoder jwtDecoder() {
            return new DevJwtDecoderConfig().jwtDecoder();
        }
    }

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @MockitoBean
    private AuthzOidcUserDetailsService authzOidcUserDetailsService;

    @MockitoBean
    private CustomLogoutHandler logoutHandler;

    @MockitoBean
    private UserDisabledFilter userDisabledFilter;

    @MockitoBean
    private FirmDisabledFilter firmDisabledFilter;

    @MockitoBean
    private CustomAuthenticationSuccessHandler customAuthenticationSuccessHandler;

    @MockitoBean
    private JdbcOperations jdbcOperations;

    @MockitoBean
    private LoginService loginService;

    @RestController
    @TestConfiguration
    static class PublicPagesTestController {
        @GetMapping("/start")
        public String start() {
            return "start";
        }

        @GetMapping("/help")
        public String help() {
            return "help";
        }

        @GetMapping("/laa/announcements")
        public String announcements() {
            return "announcements";
        }

        @PostMapping("/laa/announcements")
        public String createAnnouncement() {
            return "announcement-created";
        }
    }

    @TestConfiguration
    static class OauthClientTestConfig {
        @Bean
        public ClientRegistrationRepository clientRegistrationRepository() {
            return new CustomRepository();
        }

        public static class CustomRepository implements ClientRegistrationRepository {
            public CustomRepository() {
                // Empty repository for testing
            }

            @Override
            public ClientRegistration findByRegistrationId(String registrationId) {
                return null;
            }
        }
    }

    @BeforeEach
    void configureFilters() throws Exception {
        // Force the custom filters to pass the execution token onward down the chain
        Mockito.doAnswer(invocation -> {
            jakarta.servlet.FilterChain chain = invocation.getArgument(2);
            chain.doFilter(invocation.getArgument(0), invocation.getArgument(1));
            return null;
        }).when(userDisabledFilter).doFilter(any(), any(), any());

        Mockito.doAnswer(invocation -> {
            jakarta.servlet.FilterChain chain = invocation.getArgument(2);
            chain.doFilter(invocation.getArgument(0), invocation.getArgument(1));
            return null;
        }).when(firmDisabledFilter).doFilter(any(), any(), any());

        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @WithMockUser(username = "test-user", roles = "USER")
    void securityHeaders() throws Exception {
        MvcResult mvcResult = mockMvc.perform(get("/")).andReturn();
        assertThat(mvcResult.getResponse().getCookie("XSRF-TOKEN")).isNotNull();
        String sts = mvcResult.getResponse().getHeader("Strict-Transport-Security");
        String csp = mvcResult.getResponse().getHeader("Content-Security-Policy");
        String coep = mvcResult.getResponse().getHeader("Cross-Origin-Embedder-Policy");
        String permissionsPolicy = mvcResult.getResponse().getHeader("Permissions-Policy");
        assertThat(sts).isEqualTo("max-age=63072000 ; includeSubDomains ; preload");
        assertThat(csp).isEqualTo("default-src 'self';"
                + " script-src 'self' 'unsafe-inline' https://code.jquery.com https://www.googletagmanager.com;"
                + " style-src 'self' 'unsafe-inline';"
                + " img-src 'self' data: https://www.googletagmanager.com;"
                + " connect-src 'self' https://*.google-analytics.com;"
                + " font-src 'self';"
                + " object-src 'none';"
                + " frame-src 'none';"
                + " frame-ancestors 'none';");
        assertThat(coep).isEqualTo("require-corp");
        assertThat(permissionsPolicy).isEqualTo("geolocation=(), camera=(), microphone=(), payment=(), usb=(), interest-cohort=()");
    }

    @Test
    void startPageIsAccessibleWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/start"))
                .andExpect(status().isOk())
                .andExpect(content().string("start"));
    }

    @Test
    void helpPageIsAccessibleWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/help"))
                .andExpect(status().isOk())
                .andExpect(content().string("help"));
    }

    @Test
    void announcementApiRequiresBearerToken() throws Exception {
        mockMvc.perform(get("/laa/announcements"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
    }

    @Test
    void announcementApiRejectsTokenWithoutAnnouncementsManageScope() throws Exception {
        mockMvc.perform(get("/laa/announcements")
                        .with(jwt().authorities(new SimpleGrantedAuthority("SCOPE_user_data.read"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void announcementApiAcceptsBearerTokenCarryingAnnouncementsManageScope() throws Exception {
        mockMvc.perform(get("/laa/announcements")
                        .header("Authorization", "Bearer oid__00000000-0000-0000-0000-000000000001_scope__Announcements.Manage"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/laa/announcements")
                        .header("Authorization", "Bearer oid__00000000-0000-0000-0000-000000000001_scope__user_data.read"))
                .andExpect(status().isForbidden());
    }

    @Test
    void announcementApiAllowsAnnouncementsManageScopeWithoutCsrf() throws Exception {
        mockMvc.perform(get("/laa/announcements")
                        .with(jwt().authorities(new SimpleGrantedAuthority("SCOPE_Announcements.Manage"))))
                .andExpect(status().isOk())
                .andExpect(content().string("announcements"));
        mockMvc.perform(post("/laa/announcements")
                        .with(jwt().authorities(new SimpleGrantedAuthority("SCOPE_Announcements.Manage")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(content().string("announcement-created"));
    }

    /*
    @Test
    void adminEndpointsRequireAdminRole() throws Exception {
        // Without admin role - should be redirected
        mockMvc.perform(get("/admin/dashboard"))
                .andDo(MockMvcResultHandlers.print())
                .andExpect(status().is3xxRedirection());

        // With create external user permission - should be allowed to create users
        mockMvc.perform(get("/admin/user/create")
                        .with(jwt().authorities(Arrays.stream(new String[]{Permission.CREATE_EXTERNAL_USER.name()})
                                .map(SimpleGrantedAuthority::new)
                                .collect(Collectors.toList()))))
                .andDo(MockMvcResultHandlers.print())
                .andExpect(status().isOk())
                .andExpect(content().string("create-user"));

        // With external admin roles - manage users allowed
        mockMvc.perform(get("/admin/users/manage")
                        .with(jwt().authorities(Arrays.stream(new String[]{Permission.EDIT_EXTERNAL_USER.name()})
                                .map(SimpleGrantedAuthority::new)
                                .collect(Collectors.toList()))))
                .andDo(MockMvcResultHandlers.print())
                .andExpect(status().isOk())
                .andExpect(content().string("manage-user"));

        // With internal roles - manage users allowed
        mockMvc.perform(get("/admin/users/manage")
                        .with(jwt().authorities(Arrays.stream(new String[]{Permission.EDIT_INTERNAL_USER.name()})
                                .map(SimpleGrantedAuthority::new)
                                .collect(Collectors.toList()))))
                .andDo(MockMvcResultHandlers.print())
                .andExpect(status().isOk())
                .andExpect(content().string("manage-user"));

        // With admin role - should be allowed
        mockMvc.perform(get("/admin/dashboard")
                        .with(jwt().authorities(Arrays.stream(Permission.ADMIN_PERMISSIONS)
                                .map(SimpleGrantedAuthority::new)
                                .collect(Collectors.toList()))))
                .andDo(MockMvcResultHandlers.print())
                .andExpect(status().isOk())
                .andExpect(content().string("admin"));
    }

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SecurityConfig securityConfig;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private AuthzOidcUserDetailsService authzOidcUserDetailsService;
    @MockitoBean
    private CustomLogoutHandler logoutHandler;

    @Test
    void passwordEncoderBeanCreation() {
        SecurityConfig securityConfig = new SecurityConfig(authzOidcUserDetailsService, logoutHandler);
        PasswordEncoder passwordEncoder = securityConfig.passwordEncoder();

        assertThat(passwordEncoder).isInstanceOf(BCryptPasswordEncoder.class);
    }

    @Test
    void jwtAuthenticationConverterBeanCreation() {
        SecurityConfig securityConfig = new SecurityConfig(authzOidcUserDetailsService, logoutHandler);
        JwtAuthenticationConverter converter = securityConfig.jwtAuthenticationConverter();

        assertThat(converter).isNotNull();
    }

    @Test
    void publicEndpointsAreAccessibleWithoutAuthentication() throws Exception {
        // Test public endpoints
        mockMvc.perform(get("/start"))
                .andDo(MockMvcResultHandlers.print())
                .andExpect(status().isOk())
                .andExpect(content().string("start"));

        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string("public"));

        mockMvc.perform(get("/css/style.css"))
                .andExpect(status().isOk())
                .andExpect(content().string("public"));

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(content().string("public"));
    }

    @Test
    void securedEndpointsRedirectToLogin() throws Exception {
        mockMvc.perform(get("/secure"))
                .andDo(MockMvcResultHandlers.print())
                .andExpect(status().is3xxRedirection());
    }

    @TestConfiguration
    static class OauthClientTestConfig {
        @Bean
        public ClientRegistrationRepository clientRegistrationRepository() {
            return new CustomRepository();
        }

        public static class CustomRepository implements ClientRegistrationRepository {
            public CustomRepository() {
                // Empty repository for testing
            }

            @Override
            public ClientRegistration findByRegistrationId(String registrationId) {
                return null;
            }
        }
    }

    @Test
    @WithMockUser
    void postRequestsRequireCsrfToken() throws Exception {
        // Create a separate MockMvc instance specifically for CSRF testing
        MockMvc csrfMockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        csrfMockMvc.perform(post("/secure")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED))
                .andDo(MockMvcResultHandlers.print())
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/?message=session-expired"));

        csrfMockMvc.perform(post("/secure")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED))
                .andDo(MockMvcResultHandlers.print())
                .andExpect(status().isOk())
                .andExpect(content().string("secure-post"));
    }

    @Test
    void claimsEnrichEndpointBypassesCsrfProtection() throws Exception {
        mockMvc.perform(post("/api/v1/claims/enrich")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andDo(MockMvcResultHandlers.print())
                .andExpect(status().isOk())
                .andExpect(content().string("claims-enrich"));
    }

    @Test
    void claimsEnrichEndpointRequiresJwtAuthentication() throws Exception {
        // Without JWT - should be unauthorized (401)
        mockMvc.perform(post("/api/v1/claims/enrich")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andDo(MockMvcResultHandlers.print())
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRedirectsToLogoutSuccessPagePost() throws Exception {
        mockMvc.perform(post("/logout").with(jwt()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/logout-success"));
    }

    @Test
    void logoutRedirectsToLogoutSuccessPageGet() throws Exception {
        mockMvc.perform(get("/logout").with(jwt()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/logout-success"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"127.0.0.1", "192.168.0.2", "10.0.0.1", "172.16.0.1", "::1", "192.168.0.1"})
    void publicEndpointsAreAccessibleWhiteList(String input) throws Exception {
        mockMvc.perform(get("/actuator/health")
                        .with(request -> {
                            request.setRemoteAddr(input);
                            return request;
                        }))
                .andExpect(status().isOk())
                .andExpect(content().string("public"));
    }

    @Test
    void publicEndpointsAreAccessibleRemote() throws Exception {
        mockMvc.perform(get("/actuator/health")
                        .with(request -> {
                            request.setRemoteAddr("1.1.1.1");
                            return request;
                        }))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void securityHeaders() throws Exception {
        MvcResult mvcResult = mockMvc.perform(get("/start")).andReturn();
        String sts = mvcResult.getResponse().getHeader("Strict-Transport-Security");
        String csp = mvcResult.getResponse().getHeader("Content-Security-Policy");
        assertThat(sts).isEqualTo("max-age=63072000 ; includeSubDomains ; preload");
        assertThat(csp).isEqualTo("default-src 'self';"
                + " script-src 'self' 'unsafe-inline' https://code.jquery.com https://www.googletagmanager.com;"
                + " style-src 'self' 'unsafe-inline';"
                + " img-src 'self' data: https://www.googletagmanager.com;"
                + " connect-src 'self' https://*.google-analytics.com;"
                + " font-src 'self';"
                + " object-src 'none';"
                + " frame-src 'none';"
                + " frame-ancestors 'none';");
    }

    @Test
    void authorizationRequestResolverBeanCreation() {
        SecurityConfig securityConfig = new SecurityConfig(authzOidcUserDetailsService, logoutHandler);
        ClientRegistrationRepository clientRegistrationRepository = createMockClientRegistrationRepository();

        OAuth2AuthorizationRequestResolver resolver = securityConfig.authorizationRequestResolver(clientRegistrationRepository);

        assertThat(resolver).isNotNull();
    }

    @Test
    void authorizationRequestResolverAddsPromptSelectAccountParameter() {
        SecurityConfig securityConfig = new SecurityConfig(authzOidcUserDetailsService, logoutHandler);
        ClientRegistrationRepository clientRegistrationRepository = createMockClientRegistrationRepository();

        OAuth2AuthorizationRequestResolver resolver = securityConfig.authorizationRequestResolver(clientRegistrationRepository);

        // Create a mock HTTP request for testing
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServletPath("/oauth2/authorization/azure");

        // Test that the resolver creates an authorization request with prompt=select_account
        OAuth2AuthorizationRequest authorizationRequest = resolver.resolve(request);

        if (authorizationRequest != null) {
            assertThat(authorizationRequest.getAdditionalParameters())
                    .containsEntry("prompt", "select_account");
        }
    }

    private ClientRegistrationRepository createMockClientRegistrationRepository() {
        ClientRegistrationRepository repository = mock(ClientRegistrationRepository.class);

        ClientRegistration clientRegistration = ClientRegistration.withRegistrationId("azure")
                .clientId("test-client-id")
                .clientSecret("test-client-secret")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                .authorizationUri("https://login.microsoftonline.com/common/oauth2/v2.0/authorize")
                .tokenUri("https://login.microsoftonline.com/common/oauth2/v2.0/token")
                .userInfoUri("https://graph.microsoft.com/oidc/userinfo")
                .userNameAttributeName("sub")
                .clientName("Azure AD")
                .build();

        when(repository.findByRegistrationId("azure")).thenReturn(clientRegistration);
        return repository;
    }

    @Test
    void authorizationRequestResolver_shouldBeConfiguredCorrectly() {
        // Arrange
        ClientRegistrationRepository clientRegistrationRepository = mock(ClientRegistrationRepository.class);

        // Act
        OAuth2AuthorizationRequestResolver resolver = securityConfig.authorizationRequestResolver(clientRegistrationRepository);

        // Assert
        assertThat(resolver).isNotNull();
        // The resolver is configured to add prompt=login parameter in the SecurityConfig
        // This test verifies that the bean is properly created
    }

    @Test
    void securityConfig_shouldBeAutowired() {
        // This test verifies that the SecurityConfig is properly configured and can be autowired
        assertThat(securityConfig).isNotNull();
    }

    @Test
    void whenSessionExpires_thenRedirectsToHomeWithSessionExpiredMessage() throws Exception {

        // Create a session
        MvcResult result = mockMvc.perform(get("/secure").with(oauth2Login()))
                .andExpect(status().isOk())
                .andReturn();

        // Simulate session expiration by removing the session attribute
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        session.invalidate();

        // Try to access a secured page with expired session
        mockMvc.perform(get("/secure").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost/oauth2/authorization/azure"));
    }*/
}
