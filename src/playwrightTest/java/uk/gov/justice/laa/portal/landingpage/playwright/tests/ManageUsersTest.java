package uk.gov.justice.laa.portal.landingpage.playwright.tests;


import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.ArgumentsSource;

import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import uk.gov.justice.laa.portal.landingpage.playwright.common.ReactivationMatrixArgumentsProvider;
import uk.gov.justice.laa.portal.landingpage.playwright.common.ReactivationMatrixArgumentsProvider.ReactivationMatrixCase;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.WaitForSelectorState;

import uk.gov.justice.laa.portal.landingpage.playwright.common.BaseFrontEndTest;
import uk.gov.justice.laa.portal.landingpage.playwright.common.TestRole;
import uk.gov.justice.laa.portal.landingpage.playwright.common.TestUser;
import uk.gov.justice.laa.portal.landingpage.playwright.pages.AuditPage;
import uk.gov.justice.laa.portal.landingpage.playwright.pages.ManageUsersPage;

public class ManageUsersTest extends BaseFrontEndTest {

    @Test
    @DisplayName("User with no roles cannot access Manage Users page")
    void userWithNoRolesCannotAccessManageUsers() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.NO_ROLES);
        manageUsersPage.verifyNotAuthorisedPage();
    }

    @Test
    @DisplayName("Verify user search is functional")
    void searchForUser() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);
        manageUsersPage.searchForCurrentUser(TestUser.GLOBAL_ADMIN);
    }

    @Test
    @DisplayName("Create a new provider admin user with non multi-firm access")
    void createUserAndVerifyItAppears() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);
        manageUsersPage.clickCreateUser();
        final String email = manageUsersPage.fillInUserDetails(true);
        manageUsersPage.selectMultiFirmAccess(false);
        manageUsersPage.searchAndSelectFirmByCode("90001");
        manageUsersPage.clickContinueFirmSelectPage();
        manageUsersPage.clickConfirmNewUserButton();
        manageUsersPage.clickGoBackToManageUsers();
        assertTrue(manageUsersPage.searchAndVerifyUser(email));
    }

    @Test
    @DisplayName("Create a new provider admin user with multi-firm access")
    void createMultiFirmUserAndVerifyItAppears() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        manageUsersPage.clickCreateUser();
        final String email = manageUsersPage.fillInUserDetails(true);
        manageUsersPage.selectMultiFirmAccess(true);
        manageUsersPage.clickConfirmNewUserButton();
        manageUsersPage.clickGoBackToManageUsers();
        AuditPage auditPage = manageUsersPage.goToAuditPage();
        auditPage.assertUserIsPresent(email);

    }

    @Test
    @DisplayName("Create a new provider admin user with non multi-firm access")
    void createUserAndVerify() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);
        manageUsersPage.clickCreateUser();
        final String email = manageUsersPage.fillInUserDetails(true);
        manageUsersPage.selectMultiFirmAccess(false);
        manageUsersPage.searchAndSelectFirmByCode("90001");
        manageUsersPage.clickContinueFirmSelectPage();
        manageUsersPage.clickConfirmNewUserButton();
        manageUsersPage.clickGoBackToManageUsers();
        assertTrue(manageUsersPage.searchAndVerifyUser(email));
    }

    @Test
    @DisplayName("Create user and login created user")
    void createAndLoginUser() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);
        manageUsersPage.clickCreateUser();
        final String email = manageUsersPage.fillInUserDetails(true);
        manageUsersPage.selectMultiFirmAccess(false);
        manageUsersPage.searchAndSelectFirmByCode("90001");
        manageUsersPage.clickContinueFirmSelectPage();
        manageUsersPage.clickConfirmNewUserButton();
        manageUsersPage.clickGoBackToManageUsers();
        assertTrue(manageUsersPage.searchAndVerifyUser(email));
        manageUsersPage.clickAndConfirmSignOut();

        //Login with created user
        ManageUsersPage manageUsersPageCreatedUser = loginAndGetManageUsersPage(email);
        assertTrue(manageUsersPageCreatedUser.searchAndVerifyUser(email));

    }

    @Test
    @DisplayName("Delete user and login deleted again")
    void deleteAndLoginUser() {

        //Create new user
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);
        manageUsersPage.clickCreateUser();
        final String email = manageUsersPage.fillInUserDetails(true);
        manageUsersPage.selectMultiFirmAccess(false);
        manageUsersPage.searchAndSelectFirmByCode("90001");
        manageUsersPage.clickContinueFirmSelectPage();
        manageUsersPage.clickConfirmNewUserButton();
        manageUsersPage.clickGoBackToManageUsers();
        assertTrue(manageUsersPage.searchAndVerifyUser(email));
        manageUsersPage.clickAndConfirmSignOut();

        //Login with created user
        ManageUsersPage manageUsersPageCreatedUser = loginAndGetManageUsersPage(email);
        assertTrue(manageUsersPageCreatedUser.searchAndVerifyUser(email));
        manageUsersPageCreatedUser.clickAndConfirmSignOut();

        // Delete and confirm newly created user
        ManageUsersPage manageUsersPageReLogin = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);
        assertTrue(manageUsersPageReLogin.searchAndVerifyUser(email));
        manageUsersPageReLogin.clickManageUser();
        manageUsersPageReLogin.confirmAndDeleteUser();
        manageUsersPageReLogin.clickAndConfirmSignOut();

        //Failed Login with deleted user
        loginAs(email);
        assertThat(page.getByText("Sorry, but we're having trouble signing you in.")).isVisible();
    }

    @Test
    @DisplayName("Create a new provider admin user with non multi-firm access")
    void verifyUserDetails() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);
        manageUsersPage.clickCreateUser();
        final String email = manageUsersPage.fillInUserDetails(true);
        manageUsersPage.selectMultiFirmAccess(false);
        manageUsersPage.searchAndSelectFirmByCode("90001");
        manageUsersPage.clickContinueFirmSelectPage();
        manageUsersPage.clickConfirmNewUserButton();
        manageUsersPage.clickGoBackToManageUsers();
        assertTrue(manageUsersPage.searchAndVerifyUser(email));
        manageUsersPage.clickManageUser();
        manageUsersPage.verifyUserDetailsPopulated();
    }

    @Test
    @DisplayName("Navigate from users list into manage-user page")
    void verifyNavigateToUserDetailsPage() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);
        manageUsersPage.clickFirstUserLink();
        manageUsersPage.verifyIsUserDetailsPage();
    }

    @Test
    @DisplayName("Navigate to user details and check if it is populated")
    void verifyUserDetailsIsPopulated() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);
        manageUsersPage.clickFirstUserLink();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);
        manageUsersPage.verifyUserDetailsPopulated();
    }

    @Test
    @DisplayName("Verify Reactivate User link is accessible for EUM")
    void verifyUserDetailsPageShowsDisableUserLink() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_MANAGER);
        manageUsersPage.searchForUser("playwright-firmtwouserviewer@playwrighttest.com");
        manageUsersPage.clickFirstUserLink();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);
        manageUsersPage.verifyUserDetailsPopulated();
        // Disable link visible
        assertTrue(page.locator("#user-details .govuk-summary-list__actions a.govuk-link:has-text(\"Deactivate "
                + "user\")").isVisible());
    }

    @Test
    @DisplayName("Verify Reactivate User link is not visible for unverified users")
    void verifyUserDetailsPageDonotShowsDisableUserLinkForUnVerifiedUsers() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_MANAGER);
        manageUsersPage.searchForUser("externaluser-incomplete3@playwrighttest.com");
        manageUsersPage.clickFirstUserLink();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);
        manageUsersPage.verifyUserDetailsPopulated();
        // Disable link visible
        assertFalse(page.locator("#user-details .govuk-summary-list__actions a.govuk-link:has-text(\"Reactivate user\")").isVisible());
    }

    @Test
    @DisplayName("Navigate from users list into manage-user page")
    void editUserAndVerify() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);
        // Click the first user link in the list and assert we navigated to the manage-user page
        manageUsersPage.searchForUser("playwright-informationassurance@playwrighttest.com");
        manageUsersPage.clickFirstUserLink();
        assertTrue(page.url().contains("/admin/users/manage/"));
        manageUsersPage.clickServicesTab();
        manageUsersPage.clickChangeLink();
        manageUsersPage.clickContinueFirmSelectPage();
        List<String> roles = List.of(
                TestRole.INTERNAL_USER_MANAGER.roleName,
                TestRole.EXTERNAL_USER_MANAGER.roleName,
                TestRole.EXTERNAL_USER_VIEWER.roleName
        );
        manageUsersPage.checkSelectedRoles(roles);
        manageUsersPage.clickContinueUserDetails();
        manageUsersPage.clickConfirmButton();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);
        assertTrue(page.locator(".govuk-panel__title:has-text('Access and permissions updated')").isVisible());
        manageUsersPage.clickGoBackToManageUsers();
        manageUsersPage.searchForUser("playwright-informationassurance@playwrighttest.com");
        manageUsersPage.clickFirstUserLink();
        manageUsersPage.clickServicesTab();
        assertTrue(page.locator("#services .govuk-summary-card__title:has-text('Services')").isVisible());
        manageUsersPage.verifySelectedUserServices(roles);
    }

    @Test
    @DisplayName("Remove services from a user and verify they are removed")
    void removeServicesAndVerify() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        String userEmail = "playwright-informationassurance@playwrighttest.com";

        // First, add services to ensure they exist
        manageUsersPage.searchForUser(userEmail);
        manageUsersPage.clickFirstUserLink();

        assertTrue(
                page.url().contains("/admin/users/manage/"),
                "User details page should be displayed"
        );

        manageUsersPage.clickServicesTab();
        manageUsersPage.clickChangeLink();
        manageUsersPage.clickContinueFirmSelectPage();

        List<String> allRoles = List.of(
                TestRole.INTERNAL_USER_MANAGER.roleName,
                TestRole.EXTERNAL_USER_MANAGER.roleName,
                TestRole.EXTERNAL_USER_VIEWER.roleName
        );

        manageUsersPage.checkSelectedRoles(allRoles);
        manageUsersPage.clickContinueUserDetails();
        manageUsersPage.clickConfirmButton();

        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        assertTrue(
                page.locator(".govuk-panel__title:has-text('Access and permissions updated')").isVisible(),
                "Access and permissions updated confirmation should be displayed after adding roles"
        );

        // Now remove some services
        manageUsersPage.clickGoBackToManageUsers();
        manageUsersPage.searchForUser(userEmail);
        manageUsersPage.clickFirstUserLink();

        manageUsersPage.clickServicesTab();
        manageUsersPage.clickChangeLink();
        manageUsersPage.clickContinueFirmSelectPage();

        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        List<String> rolesToRemove = List.of(
                TestRole.INTERNAL_USER_MANAGER.roleName,
                TestRole.EXTERNAL_USER_VIEWER.roleName
        );

        // Verify the roles exist, are selected, and are enabled before removing them
        for (String role : rolesToRemove) {
            Locator roleCheckbox = page.locator(
                    "//div[contains(@class, 'govuk-checkboxes__item')]"
                            + "[.//label//span[normalize-space()='" + role + "']]"
                            + "//input[@type='checkbox' and @name='roles']"
            );

            roleCheckbox.waitFor(new Locator.WaitForOptions()
                    .setState(WaitForSelectorState.ATTACHED)
                    .setTimeout(10000));

            assertTrue(
                    roleCheckbox.count() > 0,
                    role + " checkbox should exist on the page"
            );

            assertTrue(
                    roleCheckbox.isChecked(),
                    role + " checkbox should be selected before removal"
            );

            assertTrue(
                    roleCheckbox.isEnabled(),
                    role + " checkbox should be enabled so it can be removed"
            );

            roleCheckbox.uncheck();

            assertFalse(
                    roleCheckbox.isChecked(),
                    role + " checkbox should be unchecked after removal"
            );
        }

        manageUsersPage.clickContinueUserDetails();
        manageUsersPage.clickConfirmButton();

        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        assertTrue(
                page.locator(".govuk-panel__title:has-text('Access and permissions updated')").isVisible(),
                "Access and permissions updated confirmation should be displayed after removing roles"
        );

        // Verify the services were removed
        manageUsersPage.clickGoBackToManageUsers();
        manageUsersPage.searchForUser(userEmail);
        manageUsersPage.clickFirstUserLink();
        manageUsersPage.clickServicesTab();

        manageUsersPage.verifyServicesNotPresent(rolesToRemove);

        // Verify remaining service is still present
        List<String> remainingRoles = List.of(
                TestRole.EXTERNAL_USER_MANAGER.roleName
        );

        manageUsersPage.verifySelectedUserServices(remainingRoles);
    }

    @Test
    @DisplayName("Verify offices tab is populated and exists for an external user")
    void editUserOfficesAndVerify() {

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        manageUsersPage.searchForUser(
                "playwright-firmusermanager2@playwrighttest.com"
        );

        manageUsersPage.clickFirstUserLink();
        manageUsersPage.clickOfficesTab();
        manageUsersPage.clickOfficeChange();

        assertTrue(
                page.url().contains("/admin/users/edit/"),
                "User office edit page should be displayed"
        );

        final List<String> officeAccountNumbers = List.of(
                "THREE",
                "FOUR"
        );

        manageUsersPage.checkSelectedOffices(officeAccountNumbers);
        manageUsersPage.clickContinueUserDetails();
        manageUsersPage.clickConfirmButton();

        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        assertTrue(
                page.locator(
                        ".govuk-panel__title:has-text('Access and permissions updated')"
                ).isVisible(),
                "Access and permissions updated confirmation should be displayed"
        );

        manageUsersPage.clickGoBackToManageUsers();

        manageUsersPage.searchForUser(
                "playwright-firmusermanager2@playwrighttest.com"
        );

        manageUsersPage.clickFirstUserLink();
        manageUsersPage.clickOfficesTab();


        assertThat(
                page.locator("#offices .govuk-table__header")
                        .filter(new Locator.FilterOptions().setHasText("Office address"))
                        .first()
        )
                .isVisible();

        assertTrue(
                page.locator(".govuk-table__header")
                        .filter(new Locator.FilterOptions()
                                .setHasText("Office account number"))
                        .isVisible(),
                "Office account number heading should be displayed"
        );

        assertTrue(
                page.locator(".govuk-summary-card")
                        .filter(new Locator.FilterOptions()
                                .setHasText("Automation Office 1, City1, 12345"))
                        .isVisible(),
                "Automation Office 1 should be displayed"
        );

        assertTrue(
                page.locator(".govuk-summary-card")
                        .filter(new Locator.FilterOptions()
                                .setHasText("Automation Office 2, City2, 23456"))
                        .isVisible(),
                "Automation Office 2 should be displayed"
        );
    }

    @Test
    @DisplayName("Deleted provider admin user is recorded in the audit screen")
    void deleteUserAndVerifyInAudit() {

        // Create new user
        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        manageUsersPage.clickCreateUser();

        final String email =
                manageUsersPage.fillInUserDetails(true);

        manageUsersPage.selectMultiFirmAccess(false);
        manageUsersPage.searchAndSelectFirmByCode("90001");
        manageUsersPage.clickContinueFirmSelectPage();
        manageUsersPage.clickConfirmNewUserButton();
        manageUsersPage.clickGoBackToManageUsers();

        assertTrue(manageUsersPage.searchAndVerifyUser(email));

        // Delete and confirm newly created user
        manageUsersPage.clickManageUser();
        manageUsersPage.confirmAndDeleteUser();

        // Verify user no longer exists in Manage Users
        manageUsersPage.clickGoBackToManageUsers();
        manageUsersPage.searchAndVerifyUserNotExists(email);

        // Open the audit page
        Page page = manageUsersPage.getPage();
        AuditPage auditPage = new AuditPage(page, port);

        // Open deleted users
        auditPage.clickViewAllDeletedUsers();
        auditPage.assertDeletedUsersPageDisplayed();

        // Search for deleted user
        auditPage.searchForDeletedUser(email);

        // Verify deleted user appears in the audit table
        auditPage.assertDeletedUserDisplayed(email);
    }

    @Test
    @DisplayName("Only admin users should able to create new user")
    void testUserPrivilegesToCreateUser() {
        var usersWithCreateUserPrivilege = List.of(TestUser.GLOBAL_ADMIN, TestUser.EXTERNAL_USER_ADMIN);

        Arrays.stream(TestUser.values()).toList().forEach(user -> {
            ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(user);

            if (usersWithCreateUserPrivilege.contains(user)) {
                assertTrue(manageUsersPage.isCreateUserVisible(), user + " create user is not visible");
            } else {
                assertFalse(manageUsersPage.isCreateUserVisible(), user + " create user is visible");
            }

            manageUsersPage.clickAndConfirmSignOut();
        });
    }


    @Test
    @DisplayName("Show validation error for incorrectly formatted email address")
    void testEmailFormatError() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);
        manageUsersPage.clickCreateUser();
        manageUsersPage.triggerAndAssertEmailFormatError();
    }

    @Test
    @DisplayName("Show validation error for email address with invalid domain")
    void testEmailDomainError() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);
        manageUsersPage.clickCreateUser();
        manageUsersPage.triggerAndAssertEmailDomainError();
    }

    @Test
    @DisplayName("Verify invalid name shows correct error message")
    void shouldShowErrorForInvalidName() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);
        manageUsersPage.clickCreateUser();
        manageUsersPage.enterInvalidNameAndVerifyError();
    }

    @Test
    @DisplayName("Verify external user admin can create new user")
    void verifyExternalUserAdminCreateNewUser() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_ADMIN);
        manageUsersPage.clickCreateUser();
        final String email = manageUsersPage.fillInUserDetails(true);
        manageUsersPage.selectMultiFirmAccess(false);
        manageUsersPage.searchAndSelectFirmByCode("90001");
        manageUsersPage.clickContinueFirmSelectPage();
        manageUsersPage.clickConfirmNewUserButton();
        manageUsersPage.clickGoBackToManageUsers();
        assertTrue(manageUsersPage.searchAndVerifyUser(email));
    }

    @Test
    @DisplayName("Verify External User Manager cannot create new users")
    void verifyExternalUserManagerCreateUserHidden() {

        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_MANAGER);
        assertFalse(manageUsersPage.isCreateUserVisible());

    }

    @Test
    @DisplayName("Verify external user admin/manager can see external users only")
    void verifyExternalUserView() {
        List<TestUser> users = List.of(TestUser.EXTERNAL_USER_ADMIN, TestUser.EXTERNAL_USER_MANAGER);
        for (TestUser user : users) {
            ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(user);
            assertTrue(page.locator(".govuk-table__body:has-text('External')").isVisible());
            assertTrue(page.locator(".govuk-table__body:has-text('Internal')").isHidden());
            manageUsersPage.clickAndConfirmSignOut();
        }
    }

    @Test
    @DisplayName("Verify external user admin/manager can view and edit external user roles")
    void verifyExternalUserEditRoles() {
        List<TestUser> users = List.of(TestUser.EXTERNAL_USER_ADMIN, TestUser.EXTERNAL_USER_MANAGER);
        for (TestUser user : users) {
            ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(user);
            manageUsersPage.clickExternalUserLink("Playwright FirmUserManager");
            manageUsersPage.clickServicesTab();
            manageUsersPage.clickChangeLink();
            manageUsersPage.clickContinueLink();
            manageUsersPage.clickConfirmButton();
            page.waitForLoadState(LoadState.DOMCONTENTLOADED);
            assertTrue(page.url().contains("/confirmation"));
            assertTrue(page.locator(".govuk-panel__title:has-text('Access and permissions updated')").isVisible());
            manageUsersPage.clickGoBackToManageUsers();
            manageUsersPage.clickAndConfirmSignOut();
        }
    }

    @Test
    @DisplayName("Verify external user admin can view and edit/remove external user offices")
    void verifyExternalUserEditOffices() {
        final List<TestUser> users = List.of(
                TestUser.EXTERNAL_USER_ADMIN,
                TestUser.EXTERNAL_USER_MANAGER
        );

        final List<String> officeAccountNumbers = List.of(
                "THREE",
                "FOUR"
        );

        final List<String> officeAccountNumbersToRemove = List.of(
                "THREE"
        );

        for (TestUser user : users) {
            ManageUsersPage manageUsersPage =
                    loginAndGetManageUsersPage(user);

            // Add both offices
            final String officeManagementUserEmail =
                    "playwright-office-management-test@playwrighttest.com";

            assertTrue(
                    manageUsersPage.searchAndVerifyUser(officeManagementUserEmail),
                    "Dedicated office-management user should be visible"
            );

            manageUsersPage.clickUserLink(officeManagementUserEmail);
            page.waitForLoadState(LoadState.DOMCONTENTLOADED);
            manageUsersPage.clickOfficesTab();
            manageUsersPage.clickOfficeChange();

            manageUsersPage.checkSelectedOffices(officeAccountNumbers);
            manageUsersPage.clickContinueLink();
            manageUsersPage.clickConfirmButton();

            manageUsersPage.clickGoBackToManageUsers();
            page.waitForLoadState(LoadState.DOMCONTENTLOADED);

            // Verify both offices were added
            assertTrue(
                    manageUsersPage.searchAndVerifyUser(officeManagementUserEmail),
                    "Dedicated office-management user should still be visible"
            );

            manageUsersPage.clickUserLink(officeManagementUserEmail);
            page.waitForLoadState(LoadState.DOMCONTENTLOADED);

            manageUsersPage.clickOfficesTab();

            assertTrue(
                    page.locator(".govuk-summary-card")
                            .filter(new Locator.FilterOptions()
                                    .setHasText("Automation Office 1, City1, 12345"))
                            .isVisible(),
                    "Automation Office 1 should be displayed"
            );

            assertTrue(
                    page.locator(".govuk-summary-card")
                            .filter(new Locator.FilterOptions()
                                    .setHasText("Automation Office 2, City2, 23456"))
                            .isVisible(),
                    "Automation Office 2 should be displayed"
            );

            // Return and remove Office 1
            manageUsersPage.clickGoBackToManageUsers();
            page.waitForLoadState(LoadState.DOMCONTENTLOADED);

            manageUsersPage.clickExternalUserLink("Playwright OfficeManagementTest");
            manageUsersPage.clickOfficesTab();
            manageUsersPage.clickOfficeChange();

            manageUsersPage.uncheckSelectedOffices(
                    officeAccountNumbersToRemove
            );

            manageUsersPage.clickContinueLink();
            manageUsersPage.clickConfirmButton();

            manageUsersPage.clickGoBackToManageUsers();
            page.waitForLoadState(LoadState.DOMCONTENTLOADED);

            assertTrue(
                    manageUsersPage.searchAndVerifyUser(officeManagementUserEmail),
                    "Dedicated office-management user should still be visible"
            );

            manageUsersPage.clickUserLink(officeManagementUserEmail);
            page.waitForLoadState(LoadState.DOMCONTENTLOADED);

            assertTrue(
                    page.locator(".govuk-summary-card")
                            .filter(new Locator.FilterOptions()
                                    .setHasText("Automation Office 1, City1, 12345"))
                            .isHidden(),
                    "Automation Office 1 should no longer be displayed"
            );

            // Verify Office 1 was removed and Office 2 remains
            manageUsersPage.verifyOfficesNotPresent(
                    List.of("THREE")
            );

            manageUsersPage.verifySelectedUserOffices(
                    List.of("FOUR")
            );
            manageUsersPage.clickAndConfirmSignOut();
        }
    }

    @Test
    @DisplayName("Verify External User Manager can Manage Access for incomplete users")
    public void verifyExternalUserManagerIncompleteUsers() {
        final String firmCode = "90001";
        final String service = "Test LAA App Four";
        final String role = "Test LAA App Four Role One Access";
        final String officeAccountNumber = "THREE";

        ManageUsersPage globalAdminManageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        final String email =
                globalAdminManageUsersPage.createProviderAdminUserWithNonMultiFirmAccess(firmCode);

        page.context().clearCookies();
        page.evaluate("() => window.localStorage.clear()");
        page.evaluate("() => window.sessionStorage.clear()");

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_MANAGER);

        assertTrue(
                manageUsersPage.searchAndVerifyUser(email),
                "Created incomplete user should be visible to External User Manager"
        );

        manageUsersPage.assertStatusVisible("Activation Required");

        manageUsersPage.clickUserLink(email);
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        assertTrue(
                page.locator(".govuk-button:has-text('Manage Access')").isVisible(),
                "Manage Access button should be visible for incomplete user"
        );

        manageUsersPage.clickManageAccess();

        // Select service
        manageUsersPage.checkSelectedServices(List.of(service));
        manageUsersPage.clickContinueLink();

        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Select role
        manageUsersPage.checkSelectedRoles(List.of(role));
        manageUsersPage.clickContinueLink();

        // Continue through firm selection
        manageUsersPage.clickContinueLink();
        manageUsersPage.checkSelectedOffices(List.of("Automation Office 1, City1, 12345 (Office account number: THREE)"));
        manageUsersPage.clickContinueLink();

        manageUsersPage.clickConfirmButton();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        assertTrue(
                page.locator(
                        ".govuk-panel__title:has-text('Access and permissions updated')"
                ).isVisible(),
                "Access and permissions updated confirmation should be visible"
        );

        manageUsersPage.clickGoBackToManageUsers();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        manageUsersPage.refreshUntilStatusVisible(
                email,
                "Activation Required"
        );
    }

    private void openExternalUser(ManageUsersPage manageUsersPage, String userName) {
        manageUsersPage.clickExternalUserLink(userName);
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);
    }

    private void assertAccessUpdated() {
        assertTrue(page.locator(".govuk-panel__title:has-text('Access and permissions updated')").isVisible());
    }

    @Test
    @DisplayName("Verify External User Manager can Manage Access for incomplete users (Single Role App)")
    public void verifyExternalUserManagerIncompleteUsersSkipRoleSelectionForSingleRoleApp() {
        String userName = "Playwright ExternalUserIncompleteTwo";
        String userEmail = "externaluser-incomplete2@playwrighttest.com";
        final List<String> services = List.of("Test LAA App One");

        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_MANAGER);

        manageUsersPage.searchForUser(userEmail);
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);
        openExternalUser(manageUsersPage, userName);
        assertTrue(page.locator(".govuk-button:has-text('Manage Access')").isVisible());

        Locator tags = page.locator(".govuk-tag")
                .filter(new Locator.FilterOptions().setHasText("Activation Required"));

        assertThat(tags).hasCount(2);

        manageUsersPage.clickManageAccess();
        manageUsersPage.checkSelectedServices(services);
        manageUsersPage.clickContinueLink();
        manageUsersPage.clickContinueLink();
        manageUsersPage.clickConfirmButton();

        page.waitForLoadState(LoadState.DOMCONTENTLOADED);
        assertAccessUpdated();

        manageUsersPage = loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_MANAGER);
        manageUsersPage.searchForUser(userEmail);
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);
        openExternalUser(manageUsersPage, userName);

        tags = page.locator(".govuk-tag")
                .filter(new Locator.FilterOptions().setHasText("Activation Required"));

        assertThat(tags).hasCount(2);
    }

    @Test
    @DisplayName("Global Admin can use Manage Access for user without roles")
    void globalAdminCanUseManageAccessForUserWithoutRoles() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);
        manageUsersPage.clickCreateUser();
        final String email = manageUsersPage.fillInUserDetails(false);
        manageUsersPage.selectMultiFirmAccess(false);
        manageUsersPage.searchAndSelectFirmByCode("90001");
        manageUsersPage.clickContinueFirmSelectPage();
        manageUsersPage.clickConfirmNewUserButton();
        manageUsersPage.clickGoBackToManageUsers();

        assertTrue(manageUsersPage.searchAndVerifyUser(email));
        manageUsersPage.clickFirstUserLink();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        assertTrue(
                page.locator(".govuk-button:has-text('Manage Access')").isVisible(),
                "Manage Access button should be visible for user without roles"
        );

        manageUsersPage.clickServicesTab();
        assertTrue(
                page.locator("#services p:has-text('No services are currently assigned to this user')").isVisible(),
                "Should show that no services are assigned"
        );

        assertFalse(
                page.locator("#services .govuk-link:has-text('Change')").isVisible(),
                "Change link should NOT be visible for user without roles"
        );
    }

    @Test
    @DisplayName("Provider Admin with default roles shows Change link not Manage Access button")
    void providerAdminWithDefaultRolesShowsChangeLink() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);
        manageUsersPage.clickCreateUser();
        final String email = manageUsersPage.fillInUserDetails(true);
        manageUsersPage.selectMultiFirmAccess(false);
        manageUsersPage.searchAndSelectFirmByCode("90001");
        manageUsersPage.clickContinueFirmSelectPage();
        manageUsersPage.clickConfirmNewUserButton();
        manageUsersPage.clickGoBackToManageUsers();

        assertTrue(manageUsersPage.searchAndVerifyUser(email));
        manageUsersPage.clickFirstUserLink();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        //Verify Manage Access button is not visible
        manageUsersPage.clickServicesTab();
        assertTrue(
                page.locator("#services .govuk-link:has-text('Change')").isVisible(),
                "Change link should be visible in Services tab for Provider Admin with default roles"
        );

        assertTrue(
                page.locator("#services dd:has-text('Firm User Manager')").isVisible(),
                "Provider Admin should have Firm User Manager role assigned by default"
        );
    }

    @Test
    @DisplayName("Non-Provider Admin without roles shows Manage Access button not Change link")
    void nonProviderAdminWithoutRolesShowsManageAccessButton() {
        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        manageUsersPage.clickCreateUser();
        final String email = manageUsersPage.fillInUserDetails(false);
        manageUsersPage.selectMultiFirmAccess(false);
        manageUsersPage.searchAndSelectFirmByCode("90001");
        manageUsersPage.clickContinueFirmSelectPage();
        manageUsersPage.clickConfirmNewUserButton();
        manageUsersPage.clickGoBackToManageUsers();

        assertTrue(manageUsersPage.searchAndVerifyUser(email));

        manageUsersPage.clickFirstUserLink();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        assertTrue(page.locator(".govuk-button:has-text('Manage Access')").isVisible(),
                "Manage Access button should be visible for user without roles");

        manageUsersPage.clickServicesTab();

        assertFalse(page.locator("#services .govuk-link:has-text('Change')").isVisible(),
                "Change link should not be visible in Services tab for user without roles");

        assertTrue(page.locator("#services p:has-text('No services are currently assigned to this user')").isVisible(),
                "No assigned services message should be displayed");
    }

    @Test
    @DisplayName("Verify status updates once roles are removed from complete user")
    public void verifyStatusUpdatesOnceRolesRemovedFromCompleteUser() {
        final String userName = "Playwright FirmTwoUserViewer";
        final String service = "Manage your users";

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_MANAGER);

        // Search for and open the complete user
        manageUsersPage.searchForUser(userName);

        assertTrue(
                manageUsersPage.searchAndVerifyUser(userName),
                userName + " should appear in the search results"
        );

        manageUsersPage.clickExternalUserLink(userName);
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        manageUsersPage.assertStatusVisible("COMPLETE");

        // Remove the user's Manage your users service
        manageUsersPage.clickServicesTab();
        manageUsersPage.clickChangeLink();

        Locator serviceCheckbox = page.getByLabel(service);

        assertTrue(
                serviceCheckbox.isChecked(),
                service + " should be selected before removal"
        );

        serviceCheckbox.uncheck();

        assertFalse(
                serviceCheckbox.isChecked(),
                service + " checkbox should be unchecked after removal"
        );

        manageUsersPage.clickContinueUserDetails();
        manageUsersPage.clickConfirmButton();

        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        assertThat(
                page.locator(".govuk-panel__title")
                        .filter(new Locator.FilterOptions()
                                .setHasText("Access and permissions updated"))
        ).isVisible();

        // Return to Manage Users as the External User Manager
        manageUsersPage =
                loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_MANAGER);

        // Search again because the results page is not guaranteed
        // to display the user without a search
        manageUsersPage.searchForUser(userName);

        assertTrue(
                manageUsersPage.searchAndVerifyUser(userName),
                userName + " should still appear after all roles are removed"
        );

        manageUsersPage.clickExternalUserLink(userName);
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Verify the status has changed
        manageUsersPage.assertStatusVisible("No Access Assigned");
    }

    @Test
    @DisplayName("Convert an existing user to multi-firm access")
    void convertExistingUserToMultiFirmAccess() throws InterruptedException {
        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        final String email = "externaluser-incomplete2@playwrighttest.com";

        manageUsersPage.searchForUser(email);
        manageUsersPage.clickUserLink(email);
        manageUsersPage.assertUserNotConvertedToMultiFirm();
        manageUsersPage.clickConvertToMultiFirm();
        manageUsersPage.assertConvertToMultiFirmPageVisible();
        manageUsersPage.assertConvertToMultiFirmDefaultsToNo();
        manageUsersPage.selectConvertToMultiFirm(true);
        manageUsersPage.clickConfirmButton();
        manageUsersPage.assertMultiFirmConversionSuccessful();
    }

    @Test
    @DisplayName("Do not convert an existing user to multi-firm access when No is selected")
    void doNotConvertExistingUserToMultiFirmAccess() {
        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        final String email = "externaluser-incomplete3@playwrighttest.com";

        manageUsersPage.searchForUser(email);
        manageUsersPage.clickUserLink(email);
        manageUsersPage.assertUserNotConvertedToMultiFirm();
        manageUsersPage.clickConvertToMultiFirm();
        manageUsersPage.assertConvertToMultiFirmPageVisible();
        manageUsersPage.selectConvertToMultiFirm(false);
        manageUsersPage.clickConfirmButton();
        manageUsersPage.assertUserNotConvertedToMultiFirm();
    }

    @Test
    @DisplayName("Create a non-multi-firm user and assign roles and offices using Manage Access")
    void createNonMultiFirmUserAndAssignRolesAndOffices() {
        final String firmCode = "90001";
        final String service = "Test LAA App Four";
        final String role = "Test LAA App Four Role One Access";

        final List<String> officeAccountNumbers = List.of(
                "THREE",
                "FOUR"
        );

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        // Create a standard provider user without default admin roles
        manageUsersPage.clickCreateUser();
        final String email = manageUsersPage.fillInUserDetails(false);

        // Create as non-multi-firm and associate the user with a firm
        manageUsersPage.selectMultiFirmAccess(false);
        manageUsersPage.searchAndSelectFirmByCode(firmCode);
        manageUsersPage.clickContinueFirmSelectPage();

        manageUsersPage.clickConfirmNewUserButton();
        manageUsersPage.clickGoBackToManageUsers();

        // Verify the newly created user appears
        assertTrue(
                manageUsersPage.searchAndVerifyUser(email),
                "New non-multi-firm user should appear in Manage Users"
        );

        // Open the newly created user
        manageUsersPage.clickUserLink(email);
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        manageUsersPage.assertMultiFirmAccess("No");
        manageUsersPage.verifyManageAccessButtonVisible();
        manageUsersPage.clickManageAccess();

        // Select service
        manageUsersPage.checkSelectedServices(List.of(service));
        manageUsersPage.clickContinueLink();

        // Select role
        manageUsersPage.checkSelectedRoles(List.of(role));
        manageUsersPage.clickContinueLink();

        // Select offices using the new office account number locator
        manageUsersPage.checkSelectedOffices(officeAccountNumbers);
        manageUsersPage.clickContinueLink();

        // Confirm the access assignment
        manageUsersPage.clickConfirmButton();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        assertTrue(
                page.locator(
                        ".govuk-panel__title:has-text('Access and permissions updated')"
                ).isVisible(),
                "Access and permissions updated confirmation should be displayed"
        );

        // Reopen the updated user
        manageUsersPage.clickGoBackToManageUsers();

        assertTrue(
                manageUsersPage.searchAndVerifyUser(email),
                "Updated user should still appear in Manage Users"
        );

        manageUsersPage.clickUserLink(email);
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Verify assigned role
        manageUsersPage.clickServicesTab();
        manageUsersPage.verifySelectedUserServices(List.of(role));

        // Verify assigned offices
        manageUsersPage.clickOfficesTab();

        assertTrue(
                page.locator(".govuk-summary-card")
                        .filter(new Locator.FilterOptions()
                                .setHasText("Automation Office 1, City1, 12345"))
                        .isVisible(),
                "Automation Office 1 should be assigned"
        );

        assertTrue(
                page.locator(".govuk-summary-card")
                        .filter(new Locator.FilterOptions()
                                .setHasText("Automation Office 2, City2, 23456"))
                        .isVisible(),
                "Automation Office 2 should be assigned"
        );
    }

    @Test
    @DisplayName("Delegate firm access to a newly created multi-firm user")
    void delegateFirmAccessToNewMultiFirmUser() {
        final String firmCode = "90001";

        final List<String> services = List.of(
                "Test LAA App Four"
        );

        final List<String> roles = List.of(
                "Test LAA App Four Role One Access"
        );

        final List<String> offices = List.of(
                "THREE"
        );

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        final String email =
                manageUsersPage.createMultiFirmUserAndDelegateAccess(
                        firmCode,
                        services,
                        roles,
                        offices
                );

        assertTrue(
                page.locator(".govuk-panel__title")
                        .filter(new Locator.FilterOptions()
                                .setHasText("Setup complete"))
                        .isVisible(),
                "Setup complete confirmation should be displayed"
        );

        assertTrue(
                page.locator(".govuk-panel__body")
                        .filter(new Locator.FilterOptions()
                                .setHasText("access and permissions have been added"))
                        .isVisible(),
                "Access and permissions confirmation message should be displayed"
        );

        manageUsersPage.clickGoBackToManageUsers();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        assertTrue(
                manageUsersPage.searchAndVerifyUser(email),
                "Multi-firm user should appear after firm access has been delegated"
        );

        manageUsersPage.clickUserLink(email);
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        manageUsersPage.assertMultiFirmAccess("Yes");

        manageUsersPage.clickServicesTab();
        manageUsersPage.verifySelectedUserServices(roles);

        manageUsersPage.clickOfficesTab();

        assertTrue(
                page.locator(".govuk-summary-card")
                        .filter(new Locator.FilterOptions()
                                .setHasText("Automation Office 1, City1, 12345"))
                        .isVisible(),
                "Delegated office should be displayed against the user"
        );
    }

    @Test
    @DisplayName("Firm User Manager can delegate firm access to a newly created multi-firm user")
    void delegateFirmAccessToNewMultiFirmUserAsFirmAdmin() {
        final List<String> services = List.of(
                "Test LAA App Four"
        );

        final List<String> roles = List.of(
                "Test LAA App Four Role One Access"
        );

        final List<String> offices = List.of(
                "THREE"
        );

        // Global Admin creates the multi-firm user
        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        final String email =
                manageUsersPage.createMultiFirmProviderUserWithoutFirm();

        manageUsersPage.clickAndConfirmSignOut();

        // Firm User Manager delegates access
        manageUsersPage =
                loginAndGetManageUsersPage(TestUser.FIRM_USER_MANAGER);

        manageUsersPage.delegateFirmAccessAsFirmUserManager(
                email,
                services,
                roles,
                offices
        );

        assertThat(
                page.locator(".govuk-panel__title")
                        .filter(new Locator.FilterOptions()
                                .setHasText("Setup complete"))
        ).isVisible();

        assertThat(
                page.locator(".govuk-panel__body")
                        .filter(new Locator.FilterOptions()
                                .setHasText("access and permissions have been added"))
        ).isVisible();

        manageUsersPage.clickGoBackToManageUsers();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        assertTrue(
                manageUsersPage.searchAndVerifyUser(email),
                "Multi-firm user should appear after firm access has been delegated"
        );

        manageUsersPage.clickUserLink(email);
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        manageUsersPage.assertMultiFirmAccess("Yes");

        manageUsersPage.clickServicesTab();
        manageUsersPage.verifySelectedUserServices(roles);

        manageUsersPage.clickOfficesTab();

        assertThat(
                page.locator(".govuk-summary-card")
                        .filter(new Locator.FilterOptions()
                                .setHasText("Automation Office 1, City1, 12345"))
        ).isVisible();
    }

    @Test
    @DisplayName("Revoked multi-firm user can log in but has no delegated service access")
    void revokeDelegatedFirmAccessFromMultiFirmUser() {
        final String firmCode = "90001";

        final List<String> services = List.of(
                "Test LAA App Four"
        );

        final List<String> roles = List.of(
                "Test LAA App Four Role One Access"
        );

        final List<String> offices = List.of(
                "THREE"
        );

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        // Create the multi-firm user and delegate access to the firm
        final String email =
                manageUsersPage.createMultiFirmUserAndDelegateAccess(
                        firmCode,
                        services,
                        roles,
                        offices
                );

        // Verify delegated access was set up successfully
        assertTrue(
                page.locator(".govuk-panel__title")
                        .filter(new Locator.FilterOptions()
                                .setHasText("Setup complete"))
                        .isVisible(),
                "Setup complete confirmation should be displayed"
        );

        assertTrue(
                page.locator(".govuk-panel__body")
                        .filter(new Locator.FilterOptions()
                                .setHasText("access and permissions have been added"))
                        .isVisible(),
                "Access and permissions confirmation message should be displayed"
        );

        // Return to Manage Your Users
        manageUsersPage.clickGoBackToManageUsers();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Verify the delegated profile exists
        assertTrue(
                manageUsersPage.searchAndVerifyUser(email),
                "The delegated multi-firm user should appear in Manage Users"
        );

        // Open the delegated profile
        manageUsersPage.clickUserLink(email);
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Verify the account remains a multi-firm user
        manageUsersPage.assertMultiFirmAccess("Yes");

        // Open the revoke access journey
        manageUsersPage.verifyRevokeAccessLinkVisible();
        manageUsersPage.clickRevokeAccess();

        // Verify the revoke confirmation page
        manageUsersPage.verifyRevokeAccessConfirmationPageVisible();

        // Confirm access should be revoked
        manageUsersPage.selectRevokeAccessYes();
        manageUsersPage.confirmRevokeAccess();

        // Verify revocation completed successfully
        manageUsersPage.verifyAccessRevokedSuccessfully();

        // Verify the revoked firm profile is no longer listed
        manageUsersPage.searchAndVerifyUserNotExists(email);

        // Sign out as Global Admin
        manageUsersPage.clickAndConfirmSignOut();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Log in as the revoked multi-firm user
        loginAs(email);
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Verify the account can still log in but has no active firm access
        manageUsersPage.verifyAwaitingFirmAccessMessage();
    }

    @Test
    @DisplayName("Filter Manage Users to display multi-firm users only")
    void filterManageUsersByThirdPartyUsers() {
        final String firmCode = "90001";

        final List<String> services = List.of(
                "Test LAA App Four"
        );

        final List<String> roles = List.of(
                "Test LAA App Four Role One Access"
        );

        final List<String> offices = List.of(
                "THREE"
        );

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        // Create a standard provider user without multi-firm access
        final String nonMultiFirmUserEmail =
                manageUsersPage.createProviderAdminUserWithNonMultiFirmAccess(
                        firmCode
                );

        // Create a multi-firm user and delegate firm access
        final String multiFirmUserEmail =
                manageUsersPage.createMultiFirmUserAndDelegateAccess(
                        firmCode,
                        services,
                        roles,
                        offices
                );

        // Return to Manage Your Users after delegation
        manageUsersPage.clickGoBackToManageUsers();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Apply the new 3rd Party filter
        manageUsersPage.filterByThirdPartyUsers();

        // Search for the multi-firm user
        assertTrue(
                manageUsersPage.searchAndVerifyUser(multiFirmUserEmail),
                "The multi-firm user should be displayed when the 3rd Party filter is applied"
        );

        // Verify the displayed user is identified as a 3rd Party user
        Locator multiFirmUserRow = page.locator("tr")
                .filter(new Locator.FilterOptions()
                        .setHasText(multiFirmUserEmail));

        assertThat(multiFirmUserRow).isVisible();
        assertThat(multiFirmUserRow).containsText("3rd Party");

        // Search for the standard provider user while the filter remains applied
        manageUsersPage.searchAndVerifyUserNotExists(nonMultiFirmUserEmail);
    }


    @Test
    @DisplayName("Change the assigned role for a multi-firm user")
    void changeAssignedRoleForMultiFirmUser() {
        final String firmCode = "90001";

        final List<String> services = List.of(
                "Test LAA App Four"
        );

        final List<String> initialRoles = List.of(
                "Test LAA App Four Role One Access"
        );

        final List<String> updatedRoles = List.of(
                "Test LAA App Four Role Two Access"
        );

        final List<String> offices = List.of(
                "THREE"
        );

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        // Create a multi-firm user with initial access
        final String email =
                manageUsersPage.createMultiFirmUserAndDelegateAccess(
                        firmCode,
                        services,
                        initialRoles,
                        offices
                );

        // Return to Manage Your Users
        manageUsersPage.clickGoBackToManageUsers();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Find and open the created user
        assertTrue(
                manageUsersPage.searchAndVerifyUser(email),
                "The created multi-firm user should appear in Manage Users"
        );

        manageUsersPage.clickUserLink(email);
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Confirm the user is multi-firm
        manageUsersPage.assertMultiFirmAccess("Yes");

        // Open services and begin editing
        manageUsersPage.clickServicesTab();
        manageUsersPage.clickChangeLink();

        // Services screen
        manageUsersPage.clickContinueUserDetails();

        // Roles screen
        manageUsersPage.uncheckSelectedRoles(initialRoles);
        manageUsersPage.checkSelectedRoles(updatedRoles);
        manageUsersPage.clickContinueUserDetails();

        // Now on Check your answers
        manageUsersPage.clickConfirmButton();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Return to Manage Your Users
        manageUsersPage.clickGoBackToManageUsers();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Reopen the updated user
        assertTrue(
                manageUsersPage.searchAndVerifyUser(email),
                "The updated multi-firm user should still appear in Manage Users"
        );

        manageUsersPage.clickUserLink(email);
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Verify the new role is present
        manageUsersPage.clickServicesTab();
        manageUsersPage.verifySelectedUserServices(updatedRoles);

        // Verify the old role is gone
        manageUsersPage.verifyServicesNotPresent(initialRoles);
    }

    @Test
    @DisplayName("Change the assigned office for a multi-firm user")
    void changeAssignedOfficeForMultiFirmUser() {
        final String firmCode = "90001";

        final List<String> services = List.of(
                "Test LAA App Four"
        );

        final List<String> roles = List.of(
                "Test LAA App Four Role One Access"
        );

        final List<String> initialOffices = List.of(
                "THREE"
        );

        final List<String> updatedOffices = List.of(
                "FOUR"
        );

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        // Create a multi-firm user with initial office access
        final String email =
                manageUsersPage.createMultiFirmUserAndDelegateAccess(
                        firmCode,
                        services,
                        roles,
                        initialOffices
                );

        // Return to Manage Your Users
        manageUsersPage.clickGoBackToManageUsers();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Find and open the created user
        assertTrue(
                manageUsersPage.searchAndVerifyUser(email),
                "The created multi-firm user should appear in Manage Users"
        );

        manageUsersPage.clickUserLink(email);
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Confirm the user is multi-firm
        manageUsersPage.assertMultiFirmAccess("Yes");

        // Open the Offices tab and begin editing
        manageUsersPage.clickOfficesTab();
        manageUsersPage.clickOfficeChange();

        // Replace the existing office
        manageUsersPage.uncheckSelectedOffices(initialOffices);
        manageUsersPage.checkSelectedOffices(updatedOffices);
        manageUsersPage.clickContinueUserDetails();

        // Now on Check your answers
        manageUsersPage.clickConfirmButton();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Return to Manage Your Users
        manageUsersPage.clickGoBackToManageUsers();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Reopen the updated user
        assertTrue(
                manageUsersPage.searchAndVerifyUser(email),
                "The updated multi-firm user should still appear in Manage Users"
        );

        manageUsersPage.clickUserLink(email);
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Verify the updated office
        manageUsersPage.clickOfficesTab();

        manageUsersPage.verifySelectedUserOffices(updatedOffices);
        manageUsersPage.verifyOfficesNotPresent(initialOffices);
    }

    @Test
    @DisplayName("Multi-firm user can log in after access is delegated")
    void multiFirmUserCanLogInAfterAccessIsDelegated() {
        final String firmCode = "90001";

        final List<String> services = List.of(
                "Test LAA App Four"
        );

        final List<String> roles = List.of(
                "Test LAA App Four Role One Access"
        );

        final List<String> offices = List.of(
                "THREE"
        );

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        // Create the multi-firm user and delegate access
        final String email =
                manageUsersPage.createMultiFirmUserAndDelegateAccess(
                        firmCode,
                        services,
                        roles,
                        offices
                );

        // Sign out as Global Admin
        manageUsersPage.clickGoBackToManageUsers();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        manageUsersPage.clickAndConfirmSignOut();

        // Log in using the newly created multi-firm user's email
        loginAs(email);
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Verify the user lands on the home page
        assertTrue(
                page.url().endsWith("/home"),
                "The multi-firm user should land on the home page"
        );

        // Verify the allocated LAA service is visible
        assertThat(
                page.getByRole(
                        AriaRole.LINK,
                        new Page.GetByRoleOptions()
                                .setName("Test LAA App Four")
                )
        ).isVisible();

        // Verify Manage Your Users is not displayed
        assertThat(
                page.getByText(
                        "Manage your users",
                        new Page.GetByTextOptions().setExact(true)
                )
        ).not().isVisible();
    }

    @Test
    @DisplayName("Multi-firm user can switch between delegated firms")
    void multiFirmUserCanSwitchBetweenDelegatedFirms() {
        final String firstFirmCode = "90001";
        final String secondFirmCode = "90002";

        final String firstFirmName = "Automation Firm One";
        final String secondFirmName = "Automation Firm Two";

        final List<String> services = List.of(
                "Test LAA App Four"
        );

        final List<String> roles = List.of(
                "Test LAA App Four Role One Access"
        );

        final List<String> firstFirmOffices = List.of(
                "THREE"
        );

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        // Create the multi-firm user and delegate access to the first firm
        final String email =
                manageUsersPage.createMultiFirmUserAndDelegateAccess(
                        firstFirmCode,
                        services,
                        roles,
                        firstFirmOffices
                );

        // Delegate access to the second firm
        manageUsersPage.delegateAdditionalFirmAccess(
                email,
                secondFirmCode,
                services,
                roles
        );

        // Return to Manage Your Users after the second delegation
        manageUsersPage.clickGoBackToManageUsers();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Sign out as Global Admin
        manageUsersPage.clickAndConfirmSignOut();

        // Sign in as the newly created multi-firm user
        loginAs(email);
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Verify the user lands on the home page
        assertTrue(
                page.url().endsWith("/home"),
                "The multi-firm user should land on the home page"
        );

        // Verify Switch firm is available
        Locator switchFirmLink = page.getByRole(
                AriaRole.LINK,
                new Page.GetByRoleOptions()
                        .setName("Switch firm")
                        .setExact(true)
        );

        assertThat(switchFirmLink).isVisible();

        // Open Switch firm page
        switchFirmLink.click();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Verify the user is on the Switch firm page
        assertTrue(
                page.url().contains("/switch-firm"),
                "The multi-firm user should be taken to the Switch firm page"
        );

        // Verify both delegated firms are selectable
        Locator firstFirmButton = page.getByRole(
                AriaRole.BUTTON,
                new Page.GetByRoleOptions()
                        .setName(firstFirmName)
                        .setExact(true)
        );

        Locator secondFirmButton = page.getByRole(
                AriaRole.BUTTON,
                new Page.GetByRoleOptions()
                        .setName(secondFirmName)
                        .setExact(true)
        );

        assertThat(firstFirmButton).isVisible();
        assertThat(secondFirmButton).isVisible();

        // Switch to the second firm
        secondFirmButton.click();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Verify the user returns to the home page
        assertTrue(
                page.url().endsWith("/home"),
                "The user should return to the home page after switching firm"
        );

        // Verify successful firm switch banner
        Locator successBanner =
                page.locator("#firm-switch-success-banner");

        assertThat(successBanner).isVisible();

        assertThat(
                successBanner.getByText(
                        "You are now working on behalf of " + secondFirmName,
                        new Locator.GetByTextOptions()
                                .setExact(true)
                )
        ).isVisible();

        // Verify the active firm shown on the home page has changed
        assertThat(
                page.getByText(
                        secondFirmName + " - " + secondFirmCode,
                        new Page.GetByTextOptions()
                                .setExact(true)
                )
        ).isVisible();

        // Verify delegated service is available under the second firm
        assertThat(
                page.getByRole(
                        AriaRole.LINK,
                        new Page.GetByRoleOptions()
                                .setName("Test LAA App Four")
                )
        ).isVisible();
    }




    private void restoreExternalUserIfDeactivated(String email) {

        // Reopen Manage Users as Global Admin.
        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        manageUsersPage.searchAndVerifyUser(email);
        manageUsersPage.clickUserLink(email);

        // Check whether the user is already Active.
        try {

            manageUsersPage.verifySilasAccountStatus("Active");

            System.out.println(
                    "CLEANUP: User is already Active. " + "No action required."
            );

            return;

        } catch (AssertionError notActive) {

            // Only restore accounts confirmed as Deactivated.
            // Any other status or unexpected error must fail cleanup.
            manageUsersPage.verifySilasAccountStatus("Deactivated");
        }

        System.out.println(
                "CLEANUP: User is Deactivated. " + "Attempting reactivation."
        );

        // Reactivate the user.
        manageUsersPage.clickActivateUser();

        manageUsersPage.clickContinueLink();

        manageUsersPage.populateEnableReason();

        manageUsersPage.clickContinueLink();

        manageUsersPage.confirmReactivateUser();

        manageUsersPage.verifyReactivationSuccessful();

        // Reopen the user and confirm final status.
        manageUsersPage.navigateToManageUsers();

        manageUsersPage.searchAndVerifyUser(email);
        manageUsersPage.clickUserLink(email);

        manageUsersPage.verifySilasAccountStatus("Active");

        System.out.println(
                "CLEANUP SUCCESS: User restored to Active."
        );
    }

    @ParameterizedTest(name = "[{index}] Deactivation reason: {0}")
    @ValueSource(strings = {
        "Absence",
        "Compliance Breach",
        "Contract Ended",
        "Cyber Risk",
        "Duplicate Account",
        "Firm Closure / Merger",
        "Investigation Pending",
        "Role Change / No Longer Required",
        "User Request",
        "Provider Discretion"
    })
    @Execution(ExecutionMode.SAME_THREAD)
    @DisplayName("Global Admin can deactivate and reactivate an external user and verify audit history")
    void globalAdminCanDeactivateAndReactivateExternalUser(
            String deactivationReason
    ) {

        final String externalUserEmail =
                "playwright-firmtwouserviewer@playwrighttest.com";

        boolean deactivationAttempted = false;
        Throwable originalFailure = null;

        try {

            // Login as Global Admin.
            ManageUsersPage manageUsersPage =
                    loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

            // Capture existing account status audit history.
            AuditPage auditPage = new AuditPage(page, port);

            auditPage.openAuditUser(externalUserEmail);

            final int previousDeactivations =
                    auditPage.countAccountStatusHistoryEntries(
                            "Deactivated",
                            deactivationReason
                    );

            final int previousActivations =
                    auditPage.countAccountStatusHistoryEntries(
                            "Activated",
                            ""
                    );

            // Navigate to Manage Users.
            manageUsersPage.navigateToManageUsers();

            manageUsersPage.searchAndVerifyUser(externalUserEmail);
            manageUsersPage.clickUserLink(externalUserEmail);

            // Verify the user starts Active.
            manageUsersPage.verifySilasAccountStatus("Active");
            manageUsersPage.verifyDeactivateUserVisible();

            // Deactivate the external user.
            manageUsersPage.clickDeactivateUser();

            manageUsersPage.verifyDeactivateUserReasonPageVisible();

            // Select the parameterized deactivation reason.
            manageUsersPage.selectDeactivateUserReason(
                    deactivationReason
            );

            // Mark before submission so cleanup runs even if
            // the request succeeds but the click times out.
            deactivationAttempted = true;

            manageUsersPage.clickDeactivateUserContinue();

            manageUsersPage.verifyUserDeactivatedSuccessfully();

            // Verify the user is now Deactivated.
            manageUsersPage.clickGoBackToManageUsers();

            manageUsersPage.searchAndVerifyUser(externalUserEmail);
            manageUsersPage.clickUserLink(externalUserEmail);

            manageUsersPage.verifySilasAccountStatus("Deactivated");
            manageUsersPage.verifyActivateUserVisible();

            // Reactivate the external user.
            manageUsersPage.clickActivateUser();

            manageUsersPage.clickContinueLink();

            manageUsersPage.populateEnableReason();

            manageUsersPage.clickContinueLink();

            manageUsersPage.confirmReactivateUser();

            manageUsersPage.verifyReactivationSuccessful();

            // Reopen Audit in its current state.
            auditPage = new AuditPage(page, port);

            auditPage.openAuditUser(externalUserEmail);

            // Verify the correct deactivation reason was recorded.
            auditPage.verifyNewAccountStatusHistoryEntry(
                    "Deactivated",
                    deactivationReason,
                    previousDeactivations
            );

            // Verify the subsequent activation audit entry.
            auditPage.verifyNewAccountStatusHistoryEntry(
                    "Activated",
                    "",
                    previousActivations
            );

            System.out.println(
                    "PASS: Deactivation and reactivation completed " + "with reason: " + deactivationReason
            );

        } catch (RuntimeException | Error failure) {

            originalFailure = failure;

            System.err.println(
                    "TEST FAILED for deactivation reason: " + deactivationReason
            );

            throw failure;

        } finally {

            // Always verify final account state after a
            // deactivation attempt, including successful tests.
            if (deactivationAttempted) {

                System.out.println(
                        "CLEANUP: Checking account status for " + externalUserEmail
                );

                try {

                    restoreExternalUserIfDeactivated(
                            externalUserEmail
                    );

                } catch (RuntimeException | Error cleanupFailure) {

                    System.err.println(
                            "CLEANUP FAILED for user: " + externalUserEmail
                    );

                    // Preserve the original test failure.
                    if (originalFailure != null) {

                        originalFailure.addSuppressed(
                                cleanupFailure
                        );

                    } else {

                        throw cleanupFailure;
                    }
                }
            }
        }
    }



    @Test
    @DisplayName("External User Manager can submit a reactivation request and External User Admin can approve it")
    void externalUserManagerCanSubmitReactivationRequestAndExternalUserAdminCanApproveIt() {
        submitReactivationRequestAndApprove(TestUser.EXTERNAL_USER_ADMIN);
    }

    @Test
    @DisplayName("External User Manager can submit a reactivation request and Global Admin can approve it")
    void externalUserManagerCanSubmitReactivationRequestAndGlobalAdminCanApproveIt() {
        submitReactivationRequestAndApprove(TestUser.GLOBAL_ADMIN);
    }

    private void submitReactivationRequestAndApprove(TestUser approver) {

        final String externalUserEmail =
                "playwright-reactivation-eum@playwrighttest.com";

        final String reactivationReason =
                "User requires regular access to SiLAS to perform their role.";

        // Login as External User Admin to deactivate the target user
        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_ADMIN);

        // Find user
        manageUsersPage.searchAndVerifyUser(externalUserEmail);
        manageUsersPage.clickUserLink(externalUserEmail);

        // Deactivate user
        manageUsersPage.verifyDeactivateUserVisible();
        manageUsersPage.clickDeactivateUser();

        manageUsersPage.verifyDeactivateUserReasonPageVisible();
        manageUsersPage.selectDeactivateUserReason("Provider Discretion");
        manageUsersPage.clickDeactivateUserContinue();

        manageUsersPage.verifyUserDeactivatedSuccessfully();

        // Sign out as External User Admin
        manageUsersPage.clickAndConfirmSignOut();

        // Login as External User Manager
        manageUsersPage =
                loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_MANAGER);

        // Find same user
        manageUsersPage.searchAndVerifyUser(externalUserEmail);
        manageUsersPage.clickUserLink(externalUserEmail);

        // Start delegated reactivation request journey
        manageUsersPage.verifyActivateUserVisible();
        manageUsersPage.clickActivateUser();

        // Reactivation information page
        manageUsersPage.verifyExternalUserManagerReactivationRequestPageVisible();
        manageUsersPage.clickContinueButton();

        // Provide reason
        manageUsersPage.verifyProvideReactivationReasonPageVisible();
        manageUsersPage.populateReactivationRequestReason(
                reactivationReason
        );
        manageUsersPage.clickContinueButton();

        // Check answers
        manageUsersPage.verifyReactivationRequestCheckAnswersPageVisible(
                externalUserEmail,
                reactivationReason
        );

        // Submit request
        manageUsersPage.clickSubmitReactivationRequest();

        // Verify request submitted
        manageUsersPage.verifyReactivationRequestSubmittedSuccessfully();

        // View submitted requests
        manageUsersPage.clickViewMyRequests();

        // Verify request is listed and is In review
        manageUsersPage.verifyReactivationRequestVisibleAndInReview(
                externalUserEmail
        );

        // Sign out as External User Manager
        manageUsersPage.clickAndConfirmSignOut();

        // Login as the user who will approve the request
        manageUsersPage =
                loginAndGetManageUsersPage(approver);

        // Open reactivation requests
        manageUsersPage.clickReactivationRequestsButton();

        // Open the request raised for the same user
        manageUsersPage.clickReactivationRequestForUser(
                externalUserEmail
        );

        // Verify request is ready for a decision
        manageUsersPage.verifyReactivationRequestReviewPageVisible();

        // Approve request
        manageUsersPage.clickApproveReactivationRequest();

        manageUsersPage.verifyReactivationRequestApprovedSuccessfully();

        manageUsersPage.clickReturnToManageReactivationRequests();

        manageUsersPage.removeReactivationRequestStatusFilter(
                "In review"
        );

        manageUsersPage.verifyReactivationRequestStatus(
                externalUserEmail,
                "Approved"
        );

        manageUsersPage.clickAndConfirmSignOut();

        /*
         * Closed request should no longer display the
         * Reactivation Request Status row on User Details
         */
        manageUsersPage =
                loginAndGetManageUsersPage(approver);

        manageUsersPage.searchAndVerifyUser(externalUserEmail);
        manageUsersPage.clickUserLink(externalUserEmail);

        manageUsersPage.verifyReactivationRequestStatusRowNotVisible();
    }

    @Test
    @DisplayName("External User Admin can deactivate and Firm User Manager can submit a reactivation request")
    void externalUserAdminCanDeactivateAndFirmUserManagerCanSubmitReactivationRequest() {

        final String externalUserEmail =
                "playwright-reactivation-fum@playwrighttest.com";

        final String reactivationReason =
                "User requires regular access to SiLAS to perform their role.";

        // Login as External User Admin
        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_ADMIN);

        // Find user
        manageUsersPage.searchAndVerifyUser(externalUserEmail);
        manageUsersPage.clickUserLink(externalUserEmail);

        // Deactivate user
        manageUsersPage.verifyDeactivateUserVisible();
        manageUsersPage.clickDeactivateUser();

        manageUsersPage.verifyDeactivateUserReasonPageVisible();
        manageUsersPage.selectDeactivateUserReason("Provider Discretion");
        manageUsersPage.clickDeactivateUserContinue();

        manageUsersPage.verifyUserDeactivatedSuccessfully();

        // Sign out as External User Admin
        manageUsersPage.clickAndConfirmSignOut();

        // Login as Firm User Manager
        manageUsersPage =
                loginAndGetManageUsersPage(TestUser.FIRM_USER_MANAGER);

        // Find same user
        manageUsersPage.searchAndVerifyUser(externalUserEmail);
        manageUsersPage.clickUserLink(externalUserEmail);

        // Firm User Manager starts delegated reactivation request
        manageUsersPage.verifyFirmUserManagerReactivateUserVisible();
        manageUsersPage.clickFirmUserManagerReactivateUser();

        // Reactivation information page
        manageUsersPage.verifyDelegateReactivationRequestPageVisible();
        manageUsersPage.clickContinueButton();

        // Provide reason
        manageUsersPage.verifyProvideReactivationReasonPageVisible();
        manageUsersPage.populateReactivationRequestReason(
                reactivationReason
        );
        manageUsersPage.clickContinueButton();

        // Check answers
        manageUsersPage.verifyReactivationRequestCheckAnswersPageVisible(
                externalUserEmail,
                reactivationReason
        );

        // Submit request
        manageUsersPage.clickSubmitReactivationRequest();

        // Verify request submitted
        manageUsersPage.verifyReactivationRequestSubmittedSuccessfully();

        // View submitted requests
        manageUsersPage.clickViewMyRequests();

        // Verify request is listed and In review
        manageUsersPage.verifyReactivationRequestVisibleAndInReview(
                externalUserEmail
        );
    }

    @Test
    @DisplayName("Reactivation request changes to Information required after LAA comment and back to In review after Provider response")
    void reactivationRequestStatusChangesWhenCommentsAreAdded() {

        final String externalUserEmail =
                "playwright-reactivation-comments@playwrighttest.com";

        final String reactivationReason =
                "User requires regular access to SiLAS to perform their role.";

        final String laaComment =
                "Please provide further information before this request can be reviewed.";

        final String providerComment =
                "Further information has now been provided.";

        /*
         * STEP 1
         * EUA deactivates target user
         */
        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_ADMIN);

        manageUsersPage.searchAndVerifyUser(externalUserEmail);
        manageUsersPage.clickUserLink(externalUserEmail);

        manageUsersPage.verifyDeactivateUserVisible();
        manageUsersPage.clickDeactivateUser();

        manageUsersPage.verifyDeactivateUserReasonPageVisible();
        manageUsersPage.selectDeactivateUserReason("Provider Discretion");
        manageUsersPage.clickDeactivateUserContinue();

        manageUsersPage.verifyUserDeactivatedSuccessfully();

        manageUsersPage.clickAndConfirmSignOut();


        /*
         * STEP 2
         * FUM submits reactivation request
         */
        manageUsersPage =
                loginAndGetManageUsersPage(TestUser.FIRM_USER_MANAGER);

        manageUsersPage.searchAndVerifyUser(externalUserEmail);
        manageUsersPage.clickUserLink(externalUserEmail);

        manageUsersPage.verifyFirmUserManagerReactivateUserVisible();
        manageUsersPage.clickFirmUserManagerReactivateUser();

        manageUsersPage.verifyDelegateReactivationRequestPageVisible();
        manageUsersPage.clickContinueButton();

        manageUsersPage.verifyProvideReactivationReasonPageVisible();

        manageUsersPage.populateReactivationRequestReason(
                reactivationReason
        );

        manageUsersPage.clickContinueButton();

        manageUsersPage.verifyReactivationRequestCheckAnswersPageVisible(
                externalUserEmail,
                reactivationReason
        );

        manageUsersPage.clickSubmitReactivationRequest();

        manageUsersPage.verifyReactivationRequestSubmittedSuccessfully();

        manageUsersPage.clickViewMyRequests();

        // Track Requests = In review
        manageUsersPage.verifyReactivationRequestStatus(
                externalUserEmail,
                "In review"
        );

        manageUsersPage.clickAndConfirmSignOut();


        /*
         * STEP 3
         * LAA verifies initial status
         */
        manageUsersPage =
                loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_ADMIN);

        manageUsersPage.clickReactivationRequestsButton();

        // Manage Requests = In review
        manageUsersPage.verifyReactivationRequestStatus(
                externalUserEmail,
                "In review"
        );

        manageUsersPage.clickReactivationRequestForUser(
                externalUserEmail
        );

        // Review Evidence = In review
        manageUsersPage.verifyReviewEvidenceStatus(
                "In review"
        );


        /*
         * STEP 4
         * LAA adds comment
         * Status becomes Information required
         */
        manageUsersPage.addReactivationRequestComment(
                laaComment
        );

        // Review Evidence = Information required
        manageUsersPage.verifyReviewEvidenceStatus(
                "Information required"
        );

        manageUsersPage.clickBackToReactivationRequests();

        // Default filter hides Information required requests
        manageUsersPage.removeReactivationRequestStatusFilter(
                "In review"
        );

        // Manage Requests = Information required
        manageUsersPage.verifyReactivationRequestStatus(
                externalUserEmail,
                "Information required"
        );

        manageUsersPage.clickAndConfirmSignOut();


        /*
         * STEP 5
         * FUM verifies Track Requests = Information required
         */
        manageUsersPage =
                loginAndGetManageUsersPage(TestUser.FIRM_USER_MANAGER);

        manageUsersPage.clickReactivationRequestsButton();

        manageUsersPage.verifyReactivationRequestStatus(
                externalUserEmail,
                "Information required"
        );


        /*
         * STEP 6
         * FUM opens individual user and tracks request
         */
        manageUsersPage.navigateToManageUsers();

        manageUsersPage.searchAndVerifyUser(externalUserEmail);
        manageUsersPage.clickUserLink(externalUserEmail);

        manageUsersPage.verifyReactivationRequestStatusOnUserDetails(
                "Information required"
        );

        manageUsersPage.verifyTrackRequestLinkVisible();

        manageUsersPage.clickTrackRequestLink();

        manageUsersPage.verifyReviewEvidenceStatus(
                "Information required"
        );


        /*
         * STEP 7
         * Provider responds
         * Status returns to In review
         */
        manageUsersPage.addReactivationRequestComment(
                providerComment
        );

        // Review Evidence = In review
        manageUsersPage.verifyReviewEvidenceStatus(
                "In review"
        );

        // Back returns FUM to User Details
        manageUsersPage.clickBackToReactivationRequests();

        // User Details = In review
        manageUsersPage.verifyReactivationRequestStatusOnUserDetails(
                "In review"
        );

        manageUsersPage.verifyTrackRequestLinkVisible();

        manageUsersPage.clickAndConfirmSignOut();


        /*
         * STEP 8
         * FUM verifies Track Requests returned to In review
         */
        manageUsersPage =
                loginAndGetManageUsersPage(TestUser.FIRM_USER_MANAGER);

        manageUsersPage.clickReactivationRequestsButton();

        manageUsersPage.verifyReactivationRequestStatus(
                externalUserEmail,
                "In review"
        );

        manageUsersPage.clickAndConfirmSignOut();
        /*
         * STEP 9
         * LAA verifies Manage Requests and Review Evidence
         * have returned to In review
         */
        manageUsersPage =
                loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_ADMIN);

        manageUsersPage.clickReactivationRequestsButton();

        manageUsersPage.verifyReactivationRequestStatus(
                externalUserEmail,
                "In review"
        );

        manageUsersPage.clickReactivationRequestForUser(
                externalUserEmail
        );

        manageUsersPage.verifyReviewEvidenceStatus(
                "In review"
        );
    }

    @Test
    @DisplayName("External User Admin can reject a reactivation request")
    void externalUserAdminCanRejectReactivationRequest() {

        final String externalUserEmail =
                "playwright-reactivation-reject@playwrighttest.com";

        final String reactivationReason =
                "User requires regular access to SiLAS to perform their role.";

        final String rejectionReason =
                "The evidence provided does not support reactivating this user.";

        /*
         * STEP 1
         * External User Admin deactivates the provider user
         */
        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_ADMIN);

        manageUsersPage.searchAndVerifyUser(externalUserEmail);
        manageUsersPage.clickUserLink(externalUserEmail);

        manageUsersPage.verifyDeactivateUserVisible();
        manageUsersPage.clickDeactivateUser();

        manageUsersPage.verifyDeactivateUserReasonPageVisible();
        manageUsersPage.selectDeactivateUserReason(
                "Provider Discretion"
        );

        manageUsersPage.clickDeactivateUserContinue();

        manageUsersPage.verifyUserDeactivatedSuccessfully();

        manageUsersPage.clickAndConfirmSignOut();


        /*
         * STEP 2
         * Firm User Manager submits reactivation request
         */
        manageUsersPage =
                loginAndGetManageUsersPage(TestUser.FIRM_USER_MANAGER);

        manageUsersPage.searchAndVerifyUser(externalUserEmail);
        manageUsersPage.clickUserLink(externalUserEmail);

        manageUsersPage.verifyFirmUserManagerReactivateUserVisible();
        manageUsersPage.clickFirmUserManagerReactivateUser();

        manageUsersPage.verifyDelegateReactivationRequestPageVisible();

        manageUsersPage.clickContinueButton();

        manageUsersPage.verifyProvideReactivationReasonPageVisible();

        manageUsersPage.populateReactivationRequestReason(
                reactivationReason
        );

        manageUsersPage.clickContinueButton();

        manageUsersPage.verifyReactivationRequestCheckAnswersPageVisible(
                externalUserEmail,
                reactivationReason
        );

        manageUsersPage.clickSubmitReactivationRequest();

        manageUsersPage.verifyReactivationRequestSubmittedSuccessfully();

        manageUsersPage.clickViewMyRequests();


        /*
         * STEP 3
         * Provider Track Requests shows In review
         */
        manageUsersPage.verifyReactivationRequestStatus(
                externalUserEmail,
                "In review"
        );

        manageUsersPage.clickAndConfirmSignOut();


        /*
         * STEP 4
         * External User Admin opens request
         */
        manageUsersPage =
                loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_ADMIN);

        manageUsersPage.clickReactivationRequestsButton();

        manageUsersPage.verifyReactivationRequestStatus(
                externalUserEmail,
                "In review"
        );

        manageUsersPage.clickReactivationRequestForUser(
                externalUserEmail
        );

        manageUsersPage.verifyReviewEvidenceStatus(
                "In review"
        );


        /*
         * STEP 5
         * Reject the request
         */
        manageUsersPage.clickRejectReactivationRequest();

        manageUsersPage.verifyReactivationRejectionReasonPageVisible();

        manageUsersPage.populateReactivationRejectionReason(
                rejectionReason
        );

        manageUsersPage.clickRejectReactivationRequestConfirm();

        manageUsersPage.verifyReactivationRequestRejectedSuccessfully();


        /*
         * STEP 6
         * LAA Manage Requests shows Rejected
         */
        manageUsersPage.clickReturnToManageReactivationRequests();

        // Rejected requests are hidden by the default In review filter
        manageUsersPage.removeReactivationRequestStatusFilter(
                "In review"
        );

        manageUsersPage.verifyReactivationRequestStatus(
                externalUserEmail,
                "Rejected"
        );


        /*
         * STEP 7
         * Review Evidence shows Rejected
         */
        manageUsersPage.clickReactivationRequestForUser(
                externalUserEmail
        );

        manageUsersPage.verifyReviewEvidenceStatus(
                "Rejected"
        );

        manageUsersPage.clickAndConfirmSignOut();


        /*
         * STEP 8
         * Provider Track Requests shows Rejected
         */
        manageUsersPage =
                loginAndGetManageUsersPage(TestUser.FIRM_USER_MANAGER);

        manageUsersPage.clickReactivationRequestsButton();

        manageUsersPage.verifyReactivationRequestStatus(
                externalUserEmail,
                "Rejected"
        );


        /*
         * STEP 9
         * Closed request no longer displays
         * Reactivation Request Status on User Details
         */
        manageUsersPage.navigateToManageUsers();

        manageUsersPage.searchAndVerifyUser(externalUserEmail);
        manageUsersPage.clickUserLink(externalUserEmail);

        manageUsersPage.verifyReactivationRequestStatusRowNotVisible();
    }

    @Test
    @DisplayName("Firm User Manager can submit a reactivation request and LAA user can manage the active request")
    void firmUserManagerCanSubmitReactivationRequestAndLaaUserCanManageIt() {

        final String externalUserEmail =
                "playwright-reactivation-fum3@playwrighttest.com";

        final String reactivationReason =
                "User requires regular access to SiLAS to perform their role.";

        /*
         * STEP 1
         * External User Admin deactivates the provider user
         */
        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_ADMIN);

        manageUsersPage.searchAndVerifyUser(externalUserEmail);
        manageUsersPage.clickUserLink(externalUserEmail);

        manageUsersPage.verifyDeactivateUserVisible();

        manageUsersPage.clickDeactivateUser();

        manageUsersPage.verifyDeactivateUserReasonPageVisible();

        manageUsersPage.selectDeactivateUserReason(
                "Provider Discretion"
        );

        manageUsersPage.clickDeactivateUserContinue();

        manageUsersPage.verifyUserDeactivatedSuccessfully();

        manageUsersPage.clickAndConfirmSignOut();


        /*
         * STEP 2
         * Firm User Manager submits the reactivation request
         */
        manageUsersPage =
                loginAndGetManageUsersPage(TestUser.FIRM_USER_MANAGER);

        manageUsersPage.searchAndVerifyUser(externalUserEmail);
        manageUsersPage.clickUserLink(externalUserEmail);

        manageUsersPage.verifyFirmUserManagerReactivateUserVisible();

        manageUsersPage.clickFirmUserManagerReactivateUser();

        manageUsersPage.verifyDelegateReactivationRequestPageVisible();

        manageUsersPage.clickContinueButton();

        manageUsersPage.verifyProvideReactivationReasonPageVisible();

        manageUsersPage.populateReactivationRequestReason(
                reactivationReason
        );

        manageUsersPage.clickContinueButton();

        manageUsersPage.verifyReactivationRequestCheckAnswersPageVisible(
                externalUserEmail,
                reactivationReason
        );

        manageUsersPage.clickSubmitReactivationRequest();

        manageUsersPage.verifyReactivationRequestSubmittedSuccessfully();

        manageUsersPage.clickViewMyRequests();


        /*
         * STEP 3
         * Provider Track Requests page shows In review
         */
        manageUsersPage.verifyReactivationRequestStatus(
                externalUserEmail,
                "In review"
        );

        manageUsersPage.clickAndConfirmSignOut();


        /*
         * STEP 4
         * LAA user verifies the active request on User Details
         */
        manageUsersPage =
                loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_ADMIN);

        manageUsersPage.searchAndVerifyUser(externalUserEmail);
        manageUsersPage.clickUserLink(externalUserEmail);

        manageUsersPage.verifyReactivationRequestStatusOnUserDetails(
                "In review"
        );

        manageUsersPage.verifyManageRequestLinkVisible();


        /*
         * STEP 5
         * Manage request takes the LAA user to Review Evidence
         */
        manageUsersPage.clickManageRequestLink();

        manageUsersPage.verifyReviewEvidenceStatus(
                "In review"
        );
    }

    @Test
    @DisplayName("Firm User Manager can submit a reactivation request and External User Admin can approve it")
    void firmUserManagerCanSubmitReactivationRequestAndExternalUserAdminCanApproveIt() {

        final String externalUserEmail =
                "playwright-reactivation-fum2@playwrighttest.com";

        final String reactivationReason =
                "User requires regular access to SiLAS to perform their role.";

        /*
         * STEP 1
         * External User Admin deactivates the provider user
         */
        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_ADMIN);

        manageUsersPage.searchAndVerifyUser(externalUserEmail);
        manageUsersPage.clickUserLink(externalUserEmail);

        manageUsersPage.verifyDeactivateUserVisible();
        manageUsersPage.clickDeactivateUser();

        manageUsersPage.verifyDeactivateUserReasonPageVisible();
        manageUsersPage.selectDeactivateUserReason(
                "Provider Discretion"
        );

        manageUsersPage.clickDeactivateUserContinue();

        manageUsersPage.verifyUserDeactivatedSuccessfully();

        manageUsersPage.clickAndConfirmSignOut();


        /*
         * STEP 2
         * Firm User Manager submits reactivation request
         */
        manageUsersPage =
                loginAndGetManageUsersPage(TestUser.FIRM_USER_MANAGER);

        manageUsersPage.searchAndVerifyUser(externalUserEmail);
        manageUsersPage.clickUserLink(externalUserEmail);

        manageUsersPage.verifyFirmUserManagerReactivateUserVisible();
        manageUsersPage.clickFirmUserManagerReactivateUser();

        manageUsersPage.verifyDelegateReactivationRequestPageVisible();

        manageUsersPage.clickContinueButton();

        manageUsersPage.verifyProvideReactivationReasonPageVisible();

        manageUsersPage.populateReactivationRequestReason(
                reactivationReason
        );

        manageUsersPage.clickContinueButton();

        manageUsersPage.verifyReactivationRequestCheckAnswersPageVisible(
                externalUserEmail,
                reactivationReason
        );

        manageUsersPage.clickSubmitReactivationRequest();

        manageUsersPage.verifyReactivationRequestSubmittedSuccessfully();

        manageUsersPage.clickViewMyRequests();


        /*
         * STEP 3
         * Provider Track Requests shows In review
         */
        manageUsersPage.verifyReactivationRequestStatus(
                externalUserEmail,
                "In review"
        );

        manageUsersPage.clickAndConfirmSignOut();


        /*
         * STEP 4
         * External User Admin opens the request
         */
        manageUsersPage =
                loginAndGetManageUsersPage(TestUser.EXTERNAL_USER_ADMIN);

        manageUsersPage.clickReactivationRequestsButton();

        manageUsersPage.verifyReactivationRequestStatus(
                externalUserEmail,
                "In review"
        );

        manageUsersPage.clickReactivationRequestForUser(
                externalUserEmail
        );

        manageUsersPage.verifyReviewEvidenceStatus(
                "In review"
        );


        /*
         * STEP 5
         * Approve the request
         */
        manageUsersPage.clickApproveReactivationRequest();

        manageUsersPage.verifyReactivationRequestApprovedSuccessfully();


        /*
         * STEP 6
         * Manage Requests shows Approved
         */
        manageUsersPage.clickReturnToManageReactivationRequests();

        // Closed requests are hidden by the default In review filter
        manageUsersPage.removeReactivationRequestStatusFilter(
                "In review"
        );

        manageUsersPage.verifyReactivationRequestStatus(
                externalUserEmail,
                "Approved"
        );


        /*
         * STEP 7
         * Review Evidence shows Approved
         */
        manageUsersPage.clickReactivationRequestForUser(
                externalUserEmail
        );

        manageUsersPage.verifyReviewEvidenceStatus(
                "Approved"
        );

        manageUsersPage.clickAndConfirmSignOut();


        /*
         * STEP 8
         * Provider Track Requests shows Approved
         */
        manageUsersPage =
                loginAndGetManageUsersPage(TestUser.FIRM_USER_MANAGER);

        manageUsersPage.clickReactivationRequestsButton();

        manageUsersPage.verifyReactivationRequestStatus(
                externalUserEmail,
                "Approved"
        );


        /*
         * STEP 9
         * Closed request no longer displays
         * Reactivation Request Status on User Details
         */
        manageUsersPage.navigateToManageUsers();

        manageUsersPage.searchAndVerifyUser(externalUserEmail);
        manageUsersPage.clickUserLink(externalUserEmail);

        manageUsersPage.verifyReactivationRequestStatusRowNotVisible();
    }

    @ParameterizedTest(name = "{index} => {0}")
    @ArgumentsSource(ReactivationMatrixArgumentsProvider.class)
    void reactivationPermissionsMatchMatrix(
            ReactivationMatrixCase testCase
    ) {

        /*
         * STEP 1
         * Login as the actor responsible for deactivating the user
         */
        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(
                        testCase.deactivatedByActor()
                );


        /*
         * STEP 2
         * Find and open the active target user
         */
        manageUsersPage.searchAndVerifyUser(
                testCase.externalUserEmail()
        );

        manageUsersPage.clickUserLink(
                testCase.externalUserEmail()
        );

        manageUsersPage.verifySilasAccountStatus(
                "Active"
        );


        /*
         * STEP 3
         * Deactivate the target user
         */
        manageUsersPage.verifyDeactivateUserVisible();

        manageUsersPage.clickDeactivateUser();

        manageUsersPage.verifyDeactivateUserReasonPageVisible();

        manageUsersPage.selectDeactivateUserReason(
                "Provider Discretion"
        );

        manageUsersPage.clickDeactivateUserContinue();

        manageUsersPage.verifyUserDeactivatedSuccessfully();


        /*
         * STEP 4
         * Sign out as the actor who performed the deactivation
         */
        manageUsersPage.clickAndConfirmSignOut();


        /*
         * STEP 5
         * Login as the actor whose reactivation permission
         * is being tested
         */
        manageUsersPage =
                loginAndGetManageUsersPage(
                        testCase.actor()
                );


        /*
         * STEP 6
         * Find and open the same target user
         */
        manageUsersPage.searchAndVerifyUser(
                testCase.externalUserEmail()
        );

        manageUsersPage.clickUserLink(
                testCase.externalUserEmail()
        );

        manageUsersPage.verifySilasAccountStatus(
                "Deactivated"
        );


        /*
         * STEP 7
         * Verify reactivation behaviour against the matrix
         */
        switch (testCase.expectedOutcome()) {

            case DIRECT_REACTIVATION -> {

                // Actor can directly reactivate the user
                manageUsersPage.verifyActivateUserVisible();

                manageUsersPage.clickActivateUser();

                manageUsersPage.verifyDirectReactivationJourneyVisible();
            }

            case RAISE_REQUEST -> {

                // Actor cannot directly reactivate,
                // but can raise a reactivation request
                manageUsersPage.verifyActivateUserVisible();

                manageUsersPage.clickActivateUser();

                manageUsersPage.verifyDelegatedReactivationJourneyVisible();
            }

            case NOT_ALLOWED -> {

                // Actor cannot reactivate or raise a request
                manageUsersPage.verifyReactivateUserNotVisible();
            }
            default -> throw new IllegalStateException(
                    "Unexpected reactivation outcome: "
                            + testCase.expectedOutcome()
            );
        }
    }

    static Stream<Arguments> nonDeactivatedUsersMustNotShowReactivateLink() {
        return Stream.of(
                Arguments.of(
                        TestUser.GLOBAL_ADMIN,
                        "playwright-reactivation-incomplete@playwrighttest.com"
                ),
                Arguments.of(
                        TestUser.GLOBAL_ADMIN,
                        "playwright-reactivation-awaiting@playwrighttest.com"
                ),
                Arguments.of(
                        TestUser.FIRM_USER_MANAGER,
                        "playwright-reactivation-incomplete@playwrighttest.com"
                ),
                Arguments.of(
                        TestUser.FIRM_USER_MANAGER,
                        "playwright-reactivation-awaiting@playwrighttest.com"
                )
        );

    }

    @ParameterizedTest(
            name = "{index} => {0} must not see Reactivate user for {1}"
    )
    @MethodSource("nonDeactivatedUsersMustNotShowReactivateLink")
    void reactivateUserLinkIsHiddenWhenSilasAccountIsNotDeactivated(
            TestUser actor,
            String email
    ) {

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(actor);

        // Find the target user
        manageUsersPage.searchAndVerifyUser(email);

        // Open User Details
        manageUsersPage.clickUserLink(email);

        // User is disabled in Entra but has NOT reached SiLAS Deactivated
        manageUsersPage.verifySilasAccountStatus("Activation Required");

        // Regression assertion - Reactivate must not be available
        manageUsersPage.verifyReactivateUserNotVisible();
    }

    @Test
    @DisplayName("Name search returns matching users across different firms")
    void nameSearchReturnsMatchingUsersAcrossDifferentFirms() {

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        manageUsersPage.searchByNameOrEmail("Alex FilterShared");

        // Same-name external user in Firm One
        manageUsersPage.verifyUserVisible(
                "playwright-filter-f1-standard@playwrighttest.com"
        );

        // Same-name external user in Firm Two
        manageUsersPage.verifyUserVisible(
                "playwright-filter-f2-standard@playwrighttest.com"
        );

        // Same-name internal decoy should also be found when no type filter is applied
        manageUsersPage.verifyUserVisible(
                "playwright-filter-internal@playwrighttest.com"
        );
    }

    @Test
    @DisplayName("Firm and name search only returns matching user from selected firm")
    void firmAndNameSearchOnlyReturnsMatchingUserFromSelectedFirm() {

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        manageUsersPage.selectFirmWithoutSubmitting("90001");
        manageUsersPage.enterNameOrEmailWithoutSubmitting("Alex FilterShared");
        manageUsersPage.clickSearch();

        manageUsersPage.verifyUserVisible(
                "playwright-filter-f1-standard@playwrighttest.com"
        );

        manageUsersPage.verifyUserNotVisible(
                "playwright-filter-f2-standard@playwrighttest.com"
        );

        manageUsersPage.verifyUserNotVisible(
                "playwright-filter-internal@playwrighttest.com"
        );
    }

    @Test
    @DisplayName("Firm Two and name search only returns matching user from Firm Two")
    void firmTwoAndNameSearchOnlyReturnsMatchingUserFromSelectedFirm() {

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        manageUsersPage.selectFirmWithoutSubmitting("90002");
        manageUsersPage.enterNameOrEmailWithoutSubmitting("Alex FilterShared");
        manageUsersPage.clickSearch();

        manageUsersPage.verifyUserVisible(
                "playwright-filter-f2-standard@playwrighttest.com"
        );

        manageUsersPage.verifyUserNotVisible(
                "playwright-filter-f1-standard@playwrighttest.com"
        );

        manageUsersPage.verifyUserNotVisible(
                "playwright-filter-internal@playwrighttest.com"
        );
    }

    @Test
    @DisplayName("Provider Admin filter preserves selected firm and only returns admins from that firm")
    void providerAdminFilterPreservesSelectedFirm() {

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        manageUsersPage.searchAndSelectFirmByCode("90001");

        // Narrow to our hostile fixture pair so pagination/data from
        // other tests cannot affect the assertion.
        manageUsersPage.enterNameOrEmailWithoutSubmitting(
                "Jamie FilterShared"
        );

        manageUsersPage.clickSearch();

        manageUsersPage.filterByProviderAdmin();

        manageUsersPage.verifyFirmSearchValue(
                "Automation Firm One"
        );

        manageUsersPage.verifyNameOrEmailSearchValue(
                "Jamie FilterShared"
        );

        manageUsersPage.verifyProviderAdminFilterSelected();

        manageUsersPage.verifyUserVisible(
                "playwright-filter-f1-admin@playwrighttest.com"
        );

        manageUsersPage.verifyUserNotVisible(
                "playwright-filter-f2-admin@playwrighttest.com"
        );

        manageUsersPage.verifyUserNotVisible(
                "playwright-filter-f1-standard@playwrighttest.com"
        );
    }

    @Test
    @DisplayName("3rd Party filter preserves selected firm and only returns matching 3rd Party user from that firm")
    void thirdPartyFilterPreservesSelectedFirm() {

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        manageUsersPage.searchByFirmCode("90001");

        manageUsersPage.filterByThirdPartyUsers();

        manageUsersPage.verifyThirdPartyFilterSelected();

        manageUsersPage.enterNameOrEmailWithoutSubmitting("Taylor FilterShared");
        manageUsersPage.clickSearch();

        manageUsersPage.verifyThirdPartyFilterSelected();

        manageUsersPage.verifyUserVisible(
                "playwright-filter-f1-thirdparty@playwrighttest.com"
        );

        manageUsersPage.verifyUserNotVisible(
                "playwright-filter-f2-thirdparty@playwrighttest.com"
        );
    }

    @Test
    @DisplayName("Firm, name and Provider Admin filters work together")
    void firmNameAndProviderAdminFiltersWorkTogether() {

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        manageUsersPage.selectFirmWithoutSubmitting("90001");
        manageUsersPage.enterNameOrEmailWithoutSubmitting("Jamie FilterShared");
        manageUsersPage.clickSearch();

        manageUsersPage.filterByProviderAdmin();

        manageUsersPage.verifyProviderAdminFilterSelected();

        manageUsersPage.verifyUserVisible(
                "playwright-filter-f1-admin@playwrighttest.com"
        );

        manageUsersPage.verifyUserNotVisible(
                "playwright-filter-f2-admin@playwrighttest.com"
        );

        manageUsersPage.verifyUserNotVisible(
                "playwright-filter-f1-standard@playwrighttest.com"
        );
    }

    @Test
    @DisplayName("Firm, name, Provider Admin and 3rd Party filters work together")
    void allManageUserFiltersWorkTogether() {

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        manageUsersPage.selectFirmWithoutSubmitting("90001");
        manageUsersPage.enterNameOrEmailWithoutSubmitting("Morgan FilterShared");
        manageUsersPage.clickSearch();

        manageUsersPage.filterByProviderAdmin();
        manageUsersPage.filterByThirdPartyUsers();

        manageUsersPage.verifyProviderAdminFilterSelected();
        manageUsersPage.verifyThirdPartyFilterSelected();

        manageUsersPage.verifyUserVisible(
                "playwright-filter-f1-both@playwrighttest.com"
        );

        manageUsersPage.verifyUserNotVisible(
                "playwright-filter-f2-both@playwrighttest.com"
        );

        manageUsersPage.verifyUserNotVisible(
                "playwright-filter-f1-admin@playwrighttest.com"
        );

        manageUsersPage.verifyUserNotVisible(
                "playwright-filter-f1-thirdparty@playwrighttest.com"
        );
    }

    @Test
    @DisplayName("Changing firm preserves name and user type filters")
    void changingFirmPreservesExistingFilters() {

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        // Start in Firm One with every filter applied
        manageUsersPage.selectFirmWithoutSubmitting("90001");
        manageUsersPage.enterNameOrEmailWithoutSubmitting("Morgan FilterShared");
        manageUsersPage.clickSearch();

        manageUsersPage.filterByProviderAdmin();
        manageUsersPage.filterByThirdPartyUsers();

        manageUsersPage.verifyUserVisible(
                "playwright-filter-f1-both@playwrighttest.com"
        );

        manageUsersPage.verifyUserNotVisible(
                "playwright-filter-f2-both@playwrighttest.com"
        );

        // Now change ONLY the firm
        manageUsersPage.selectFirmWithoutSubmitting("90002");
        manageUsersPage.clickSearch();

        // Existing filters must survive
        manageUsersPage.verifyNameOrEmailSearchValue("Morgan FilterShared");
        manageUsersPage.verifyProviderAdminFilterSelected();
        manageUsersPage.verifyThirdPartyFilterSelected();

        // Results must now switch firms
        manageUsersPage.verifyUserVisible(
                "playwright-filter-f2-both@playwrighttest.com"
        );

        manageUsersPage.verifyUserNotVisible(
                "playwright-filter-f1-both@playwrighttest.com"
        );
    }

    @Test
    @DisplayName("Removing Provider Admin filter preserves firm, name and 3rd Party filters")
    void removingProviderAdminFilterPreservesOtherFilters() {

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        // Start with all filters applied
        manageUsersPage.selectFirmWithoutSubmitting("90001");
        manageUsersPage.enterNameOrEmailWithoutSubmitting("Morgan FilterShared");
        manageUsersPage.clickSearch();

        manageUsersPage.filterByProviderAdmin();
        manageUsersPage.filterByThirdPartyUsers();

        manageUsersPage.verifyProviderAdminFilterSelected();
        manageUsersPage.verifyThirdPartyFilterSelected();

        manageUsersPage.verifyUserVisible(
                "playwright-filter-f1-both@playwrighttest.com"
        );

        // Remove only Provider Admin
        manageUsersPage.removeProviderAdminFilter();

        // Remaining filters must still be preserved
        manageUsersPage.verifyNameOrEmailSearchValue("Morgan FilterShared");
        manageUsersPage.verifyThirdPartyFilterSelected();

        manageUsersPage.verifyUserVisible(
                "playwright-filter-f1-both@playwrighttest.com"
        );

        manageUsersPage.verifyUserNotVisible(
                "playwright-filter-f2-both@playwrighttest.com"
        );
    }

    @Test
    @DisplayName("Clearing firm filter clears selected firm ID and widens results")
    void clearingFirmFilterClearsSelectedFirmIdAndWidensResults() {

        ManageUsersPage manageUsersPage =
                loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        // Start narrowed to Firm One + shared name
        manageUsersPage.selectFirmWithoutSubmitting("90001");
        manageUsersPage.enterNameOrEmailWithoutSubmitting("Alex FilterShared");
        manageUsersPage.clickSearch();

        manageUsersPage.verifyUserVisible(
                "playwright-filter-f1-standard@playwrighttest.com"
        );

        manageUsersPage.verifyUserNotVisible(
                "playwright-filter-f2-standard@playwrighttest.com"
        );

        // Clear ONLY the firm filter
        manageUsersPage.clearFirmFilterWithoutSubmitting();

        // The hidden firm ID must also be cleared
        manageUsersPage.verifySelectedFirmIdIsEmpty();

        manageUsersPage.clickSearch();

        // Name search must remain
        manageUsersPage.verifyNameOrEmailSearchValue("Alex FilterShared");

        // With no firm restriction, both matching external users should return
        manageUsersPage.verifyUserVisible(
                "playwright-filter-f1-standard@playwrighttest.com"
        );

        manageUsersPage.verifyUserVisible(
                "playwright-filter-f2-standard@playwrighttest.com"
        );

        // Internal Alex should also return again
        manageUsersPage.verifyUserVisible(
                "playwright-filter-internal@playwrighttest.com"
        );
    }

    @Test
    @DisplayName("User can still create a new user after editing an existing user's details")
    void createUserAfterEditingExistingUser() {
        final String userToEdit = "playwright-informationassurance@playwrighttest.com";

        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        // Precondition: Create User is available before any edit
        manageUsersPage.assertCreateUserVisible();

        // Edit an existing user (same journey as editUserAndVerify)
        manageUsersPage.searchForUser(userToEdit);
        manageUsersPage.clickFirstUserLink();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);
        assertTrue(page.url().contains("/admin/users/manage/"));

        manageUsersPage.clickServicesTab();
        manageUsersPage.clickChangeLink();
        manageUsersPage.clickContinueFirmSelectPage();

        List<String> roles = List.of(
                TestRole.INTERNAL_USER_MANAGER.roleName,
                TestRole.EXTERNAL_USER_MANAGER.roleName,
                TestRole.EXTERNAL_USER_VIEWER.roleName
        );
        manageUsersPage.checkSelectedRoles(roles);
        manageUsersPage.clickContinueUserDetails();
        manageUsersPage.clickConfirmButton();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        assertThat(page.locator(".govuk-panel__title")
                .filter(new Locator.FilterOptions().setHasText("Access and permissions updated")))
                .isVisible();

        manageUsersPage.clickGoBackToManageUsers();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Same session: Create User must still work after the edit
        manageUsersPage.assertCreateUserVisible();

        manageUsersPage.clickCreateUser();
        page.waitForURL("**/admin/user/create/details**");

        final String email = manageUsersPage.fillInUserDetails(true);
        manageUsersPage.selectMultiFirmAccess(false);
        manageUsersPage.searchAndSelectFirmByCode("90001");
        manageUsersPage.clickContinueFirmSelectPage();
        manageUsersPage.clickConfirmNewUserButton();
        manageUsersPage.clickGoBackToManageUsers();

        assertTrue(manageUsersPage.searchAndVerifyUser(email),
                "New user should be created after editing an existing user");
    }

    @Test
    @DisplayName("User can still create a new user after editing an existing user's first name")
    void createUserAfterEditingExistingUserFirstName() {
        final String userToEdit = "automationchrismarrontest1122334455@outlook.com";

        ManageUsersPage manageUsersPage = loginAndGetManageUsersPage(TestUser.GLOBAL_ADMIN);

        // Precondition: Create User is available before any edit
        manageUsersPage.assertCreateUserVisible();

        // Open the existing user
        manageUsersPage.searchForUser(userToEdit);
        manageUsersPage.clickFirstUserLink();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);
        assertTrue(page.url().contains("/admin/users/manage/"));

        // Edit the user's first name by appending EDITED
        manageUsersPage.clickEditUserLink();
        manageUsersPage.verifyEditUserDetailsPageVisible();

        final String originalFirstName = page.locator("#firstName").inputValue();
        final String updatedFirstName = originalFirstName + "EDITED";

        manageUsersPage.enterFirstName(updatedFirstName);
        manageUsersPage.clickUpdateUser();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Verify the success banner
        assertThat(page.locator(".moj-alert--success")
                .filter(new Locator.FilterOptions().setHasText("user details have been updated")))
                .isVisible();
        assertThat(page.locator(".moj-alert--success .moj-alert__content p"))
                .containsText(updatedFirstName);

        manageUsersPage.clickGoBackToManageUsers();
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        // Same session: Create User must still work after the edit
        manageUsersPage.assertCreateUserVisible();

        manageUsersPage.clickCreateUser();
        page.waitForURL("**/admin/user/create/details**");

        final String email = manageUsersPage.fillInUserDetails(true);
        manageUsersPage.selectMultiFirmAccess(false);
        manageUsersPage.searchAndSelectFirmByCode("90001");
        manageUsersPage.clickContinueFirmSelectPage();
        manageUsersPage.clickConfirmNewUserButton();
        manageUsersPage.clickGoBackToManageUsers();

        assertTrue(manageUsersPage.searchAndVerifyUser(email),
                "New user should be created after editing an existing user's first name");
    }
}
