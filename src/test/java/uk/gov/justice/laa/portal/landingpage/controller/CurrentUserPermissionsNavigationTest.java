package uk.gov.justice.laa.portal.landingpage.controller;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.context.Context;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;
import uk.gov.justice.laa.portal.landingpage.client.RoleAssignmentContract;
import uk.gov.justice.laa.portal.landingpage.dto.AppDto;
import uk.gov.justice.laa.portal.landingpage.entity.AppType;
import uk.gov.justice.laa.datauserapi.contracts.domain.UserType;
import uk.gov.justice.laa.datauserapi.contracts.domain.UserAccountStatus;
import uk.gov.justice.laa.datauserapi.contracts.dto.AppRoleView;
import uk.gov.justice.laa.datauserapi.contracts.dto.OfficeView;
import uk.gov.justice.laa.datauserapi.contracts.response.UserProfileDetailView;
import uk.gov.justice.laa.portal.landingpage.dto.CurrentUserPermissions;
import uk.gov.justice.laa.portal.landingpage.viewmodel.AppRoleViewModel;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CurrentUserPermissionsNavigationTest {

    @Test
    void manageUsersNavigationRequiresMatchingLocalAndApiPermissionsWhenEnabled() {
        var context = new Context();
        context.setVariable("isAdminUser", true);
        context.setVariable("canViewExternalUsers", true);
        context.setVariable("canViewInternalUsers", false);

        var engine = templateEngine();
        assertThat(render(engine, context)).contains("Manage your users");

        context.setVariable("userDataPermissions", new CurrentUserPermissions(List.of()));
        assertThat(render(engine, context)).doesNotContain("Manage your users");

        context.setVariable("userDataPermissions", new CurrentUserPermissions(List.of("VIEW_INTERNAL_USER")));
        assertThat(render(engine, context)).doesNotContain("Manage your users");

        context.setVariable("userDataPermissions", new CurrentUserPermissions(List.of("VIEW_EXTERNAL_USER")));
        assertThat(render(engine, context)).contains("Manage your users");

        context.setVariable("isAdminUser", false);
        assertThat(render(engine, context)).doesNotContain("Manage your users");
    }

    @Test
    void apiBackedProfileRendersFirmAndAssignedRolesWithoutBypassingManageAccessHint() {
        var servletContext = new MockServletContext();
        var webApplication = JakartaServletWebApplication.buildApplication(servletContext);
        var exchange = webApplication.buildExchange(new MockHttpServletRequest(servletContext), new MockHttpServletResponse());
        var context = new WebContext(exchange);
        UUID id = UUID.randomUUID();
        var role = new AppRoleView(null, null, "Billing", null, "Billing Approver", null,
                false, null, false, null, null, List.of());
        var office = new OfficeView("OFF123", "12345", "AB1 2CD", "Main Street", null, null, "London");
        var profile = new UserProfileDetailView(id, true, UserType.EXTERNAL, "bob@example.test", "Bob",
                "Legal Services", "12345", false, UserAccountStatus.ACTIVE, null, true, null, false, true,
                List.of(role), List.of(office));
        context.setVariables(Map.of("profile", profile, "user", Map.of("id", id), "externalUser", true,
                "isAccessGranted", false, "canGrantUserAccess", true, "userDataPermissions", new CurrentUserPermissions(List.of())));

        var engine = templateEngine();
        assertThat(engine.process("manage-user-api", Set.of("#main-content"), context))
                .contains("Bob", "Legal Services", "Billing", "Billing Approver", "SiLAS Account Status",
                        "Multi-firm access", "Main Street", "London", "AB1 2CD", "OFF123")
                .contains("data-module=\"govuk-tabs\"", "href=\"#user-details\"", "href=\"#services\"", "href=\"#offices\"")
                .contains("id=\"user-details\"", "id=\"services\"", "id=\"offices\"", "govuk-summary-card")
                .doesNotContain("Manage access", "Edit access", "Delete user");

        context.setVariable("showApiRoleAssignment", true);
        context.setVariable("canDeleteUser", true);
        context.setVariable("userDataPermissions", new CurrentUserPermissions(List.of("ASSIGN_EXTERNAL_USER_ROLES")));
        assertThat(engine.process("manage-user-api", Set.of("#main-content"), context))
                .contains("Manage access", "Edit access", "Delete user",
                        "/admin/users/manage/" + id + "/assign-roles",
                        "/admin/users/manage/" + id + "/delete");
    }

    @Test
    void apiBackedProfileShowsEmptyRolesAndUnrestrictedOfficeAccessInTabs() {
        var servletContext = new MockServletContext();
        var webApplication = JakartaServletWebApplication.buildApplication(servletContext);
        var exchange = webApplication.buildExchange(new MockHttpServletRequest(servletContext), new MockHttpServletResponse());
        var context = new WebContext(exchange);
        UUID id = UUID.randomUUID();
        var profile = new UserProfileDetailView(id, true, UserType.INTERNAL, "bob@example.test", "Bob",
                null, null, false, null, null, true, null, true, false, List.of(), null);
        context.setVariables(Map.of("profile", profile, "user", Map.of("id", id), "externalUser", false,
                "isAccessGranted", true, "canGrantUserAccess", false));

        assertThat(templateEngine().process("manage-user-api", Set.of("#main-content"), context))
                .contains("href=\"#services\"", "href=\"#offices\"", "No roles assigned.", "Access to all offices.")
                .doesNotContain("No offices assigned.", "Manage access", "Edit access", "Delete user");
    }

    @Test
    void manageAccessRequiresAssignmentPermissionForExternalUsersWhenEnabled() {
        var servletContext = new MockServletContext();
        var webApplication = JakartaServletWebApplication.buildApplication(servletContext);
        var exchange = webApplication.buildExchange(new MockHttpServletRequest(servletContext), new MockHttpServletResponse());
        var context = new WebContext(exchange);
        var engine = templateEngine();
        context.setVariables(Map.of("user", Map.of("id", "target"), "externalUser", true,
                "isAccessGranted", false, "canGrantUserAccess", true));

        assertThat(renderManageAccess(engine, context)).contains("Manage access");

        context.setVariable("userDataPermissions", new CurrentUserPermissions(List.of("EDIT_EXTERNAL_USER", "REMOVE_EXTERNAL_USER_ROLES")));
        assertThat(renderManageAccess(engine, context)).doesNotContain("Manage access");

        context.setVariable("externalUser", false);
        assertThat(renderManageAccess(engine, context)).contains("Manage access");
        context.setVariable("externalUser", true);

        context.setVariable("userDataPermissions", new CurrentUserPermissions(List.of("ASSIGN_EXTERNAL_USER_ROLES")));
        assertThat(renderManageAccess(engine, context)).contains("Manage access", "/admin/users/manage/target/grant-access");

        context.setVariable("canGrantUserAccess", false);
        assertThat(renderManageAccess(engine, context)).doesNotContain("Manage access");
        context.setVariable("canGrantUserAccess", true);
        context.setVariable("isAccessGranted", true);
        assertThat(renderManageAccess(engine, context)).doesNotContain("Manage access");
    }

    @Test
    void servicesChangeActionAllowsRoleAssignmentOrRemovalPermission() {
        var servletContext = new MockServletContext();
        var webApplication = JakartaServletWebApplication.buildApplication(servletContext);
        var exchange = webApplication.buildExchange(new MockHttpServletRequest(servletContext), new MockHttpServletResponse());
        var context = new WebContext(exchange);
        context.setVariables(Map.of("user", Map.of("id", "target"), "externalUser", true,
                "isAccessGranted", true, "userHasRoles", true, "canEditUserRoleAssignments", true,
                "userDataPermissions", new CurrentUserPermissions(List.of("REMOVE_EXTERNAL_USER_ROLES"))));

        assertThat(renderServiceChangeAction(templateEngine(), context))
                .contains("Change", "/admin/users/edit/target/apps");

        context.setVariable("userDataPermissions", new CurrentUserPermissions(List.of("EDIT_EXTERNAL_USER")));
        assertThat(renderServiceChangeAction(templateEngine(), context)).doesNotContain("Change");

        context.setVariable("userDataPermissions", new CurrentUserPermissions(List.of("ASSIGN_EXTERNAL_USER_ROLES")));
        assertThat(renderServiceChangeAction(templateEngine(), context)).contains("Change");
    }

    @Test
    void apiRoleAssignmentAppsRendersGroupedAppsForSelection() {
        var servletContext = new MockServletContext();
        var webApplication = JakartaServletWebApplication.buildApplication(servletContext);
        var exchange = webApplication.buildExchange(new MockHttpServletRequest(servletContext), new MockHttpServletResponse());
        var context = new WebContext(exchange);
        UUID id = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        var profile = new UserProfileDetailView(id, true, UserType.EXTERNAL, "bob@example.test", "Bob",
                "Legal Services", "12345", false, null, null, true, null, false, true, List.of(), List.of());
        var app = AppDto.builder().id(UUID.randomUUID().toString()).name("Billing").ordinal(0)
                .appType(AppType.LAA).selected(true).build();
        context.setVariables(Map.of("profile", profile,
                "assignableRoles", List.of(new RoleAssignmentContract.Role(roleId, "Billing Approver", false)),
                "apps", List.of(app),
                "groupedApps", Map.of(AppType.LAA, List.of(app))));

        String rendered = templateEngine().process("assign-user-roles-api-apps", Set.of("#main-content"), context);

        assertThat(rendered)
                .contains("Which services will Bob be granted access to?", "Legal Aid Services", "Billing",
                        "name=\"apps\"", "value=\"" + app.getId() + "\"", "checked",
                        "action=\"/admin/users/manage/" + id + "/assign-roles\"", "Continue");
        assertThat(templateEngine().process("assign-user-roles-api-apps", Set.of("#breadcrumbs"), context))
                .contains("govuk-back-link", "/admin/users/manage/" + id);
    }

    @Test
    void apiRoleAssignmentErrorSummaryIsInitializedAndLinkedToItsHeading() {
        var servletContext = new MockServletContext();
        var webApplication = JakartaServletWebApplication.buildApplication(servletContext);
        var exchange = webApplication.buildExchange(new MockHttpServletRequest(servletContext), new MockHttpServletResponse());
        var context = new WebContext(exchange);
        UUID id = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        var profile = new UserProfileDetailView(id, true, UserType.EXTERNAL, "bob@example.test", "Bob",
                "Legal Services", "12345", false, null, null, true, null, false, true, List.of(), List.of());
        var app = AppDto.builder().id(UUID.randomUUID().toString()).name("Billing").ordinal(0).build();
        var roleViewModel = AppRoleViewModel.builder().id(roleId.toString()).name("Billing Approver")
                .appOrdinal(0).ordinal(0).build();
        context.setVariables(Map.of("profile", profile,
                "assignableRoles", List.of(new RoleAssignmentContract.Role(roleId, "Billing Approver", false)),
                "roles", List.of(roleViewModel),
                "currentApp", app,
                "selectedAppIndex", 0,
                "errorMessage", "Select at least one role."));

        String rendered = templateEngine().process("assign-user-roles-api", Set.of("#main-content"), context);

        assertThat(rendered)
                .contains("data-module=\"govuk-error-summary\"")
                .contains("aria-labelledby=\"assign-role-error-summary-title\"")
                .contains("id=\"assign-role-error-summary-title\"")
                .contains("aria-describedby=\"assign-role-error-summary-description\"")
                .contains("id=\"assign-role-error-summary-description\"")
                .contains("href=\"#role-input-" + roleId + "\"", "Select at least one role.")
                .contains("govuk-form-group--error", "aria-describedby=\"roles-hint roles-error\"")
                .contains("Which roles will Bob be granted for Billing?",
                        "Unselecting a role they", "already have will remove it.",
                        "name=\"appRoleIds\"", "value=\"" + roleId + "\"",
                        "action=\"/admin/users/manage/" + id + "/assign-roles/roles\"", "Cancel");
        assertThat(templateEngine().process("assign-user-roles-api", Set.of("#breadcrumbs"), context))
                .contains("govuk-back-link", "/admin/users/manage/" + id);
    }

    @Test
    void apiRoleAssignmentCheckAnswerRendersGroupedRolesWithChangeLinks() {
        var servletContext = new MockServletContext();
        var webApplication = JakartaServletWebApplication.buildApplication(servletContext);
        var exchange = webApplication.buildExchange(new MockHttpServletRequest(servletContext), new MockHttpServletResponse());
        var context = new WebContext(exchange);
        UUID id = UUID.randomUUID();
        var profile = new UserProfileDetailView(id, true, UserType.EXTERNAL, "bob@example.test", "Bob",
                "Legal Services", "12345", false, null, null, true, null, false, true, List.of(), List.of());
        var userRole = uk.gov.justice.laa.portal.landingpage.model.UserRole.builder()
                .appName("Billing").roleName("Billing Approver")
                .url("/admin/users/manage/" + id + "/assign-roles?selectedAppIndex=0")
                .totalAppRoles(2)
                .build();
        context.setVariables(Map.of("profile", profile,
                "selectedAppRolesGrouped", Map.of("Billing", List.of(userRole)),
                "selectedApps", List.of("Billing"),
                "appsChangeUrl", "/admin/users/manage/" + id + "/assign-roles",
                "backUrl", "/admin/users/manage/" + id + "/assign-roles?selectedAppIndex=0"));

        String rendered = templateEngine().process("assign-user-roles-api-check-answer", Set.of("#main-content"), context);

        assertThat(rendered)
                .contains("Check your answers and confirm", "Services", "Billing", "Billing Approver",
                        "action=\"/admin/users/manage/" + id + "/assign-roles/check-answer\"",
                        "Change", "selectedAppIndex=0", "Confirm");
    }

    @Test
    void apiRoleAssignmentEmptyOptionsProvideNavigationWithoutForm() {
        var servletContext = new MockServletContext();
        var webApplication = JakartaServletWebApplication.buildApplication(servletContext);
        var exchange = webApplication.buildExchange(new MockHttpServletRequest(servletContext), new MockHttpServletResponse());
        var context = new WebContext(exchange);
        UUID id = UUID.randomUUID();
        var profile = new UserProfileDetailView(id, true, UserType.EXTERNAL, "bob@example.test", "Bob",
                "Legal Services", "12345", false, null, null, true, null, false, true, List.of(), List.of());
        context.setVariables(Map.of("profile", profile, "assignableRoles", List.of(),
                "errorMessage", "Select at least one role."));

        assertThat(templateEngine().process("assign-user-roles-api-apps", Set.of("#main-content"), context))
                .contains("Which services will Bob be granted access to?", "There are no services available to assign.",
                        "/admin/users/manage/" + id)
                .doesNotContain("name=\"apps\"", "type=\"submit\"");
    }

    private SpringTemplateEngine templateEngine() {
        var resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine;
    }

    private String render(SpringTemplateEngine engine, Context context) {
        return engine.process("home", Set.of("manageUsersNavigation"), context);
    }

    private String renderManageAccess(SpringTemplateEngine engine, WebContext context) {
        return engine.process("manage-user", Set.of("manageAccessAction"), context);
    }

    private String renderServiceChangeAction(SpringTemplateEngine engine, WebContext context) {
        return engine.process("manage-user", Set.of("serviceChangeAction"), context);
    }
}
