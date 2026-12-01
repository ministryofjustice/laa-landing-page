package uk.gov.justice.laa.portal.landingpage.controller;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import uk.gov.justice.laa.portal.landingpage.entity.AppRole;
import uk.gov.justice.laa.portal.landingpage.entity.Announcement;
import uk.gov.justice.laa.portal.landingpage.entity.AnnouncementLevel;
import uk.gov.justice.laa.portal.landingpage.entity.Permission;
import uk.gov.justice.laa.portal.landingpage.repository.AnnouncementRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@ActiveProfiles("test")
@Transactional
class AnnouncementControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private AnnouncementRepository announcementRepository;

    @Test
    void silasAdminWithPermissionCanCreateAndUpdateAnnouncement() throws Exception {
        grantAnnouncementManagementPermission();
        String createJson = """
                {"title":"Integration announcement","message":"Created through the management page",
                 "level":"WARNING","startsAt":"2026-12-01T09:00","expiresAt":"2026-12-02T09:00"}
                """;
        mockMvc.perform(post("/admin/manage-announcements/create")
                        .with(userOauth2Login(silasAdminUser))
                        .with(csrf())
                        .param("announcementJson", createJson)
                        .param("page", "1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/manage-announcements?page=1"));

        Announcement created = announcementRepository.findAll().stream()
                .filter(announcement -> announcement.getTitle().equals("Integration announcement"))
                .findFirst()
                .orElseThrow();
        assertThat(created.getMessage()).isEqualTo("Created through the management page");
        assertThat(created.getLevel()).isEqualTo(AnnouncementLevel.WARNING);
        assertThat(created.getStartsAt()).isEqualTo(LocalDateTime.parse("2026-12-01T09:00"));
        assertThat(created.getExpiresAt()).isEqualTo(LocalDateTime.parse("2026-12-02T09:00"));

        String updateJson = """
                {"title":"Updated integration announcement","message":"Updated through the management page",
                 "level":"CRITICAL","startsAt":"2026-12-01T10:00"}
                """;
        mockMvc.perform(post("/admin/manage-announcements/{id}/update", created.getId())
                        .with(userOauth2Login(silasAdminUser))
                        .with(csrf())
                        .param("announcementJson", updateJson)
                        .param("page", "2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/manage-announcements?page=2"));

        Announcement updated = announcementRepository.findById(created.getId()).orElseThrow();
        assertThat(updated.getTitle()).isEqualTo("Updated integration announcement");
        assertThat(updated.getMessage()).isEqualTo("Updated through the management page");
        assertThat(updated.getLevel()).isEqualTo(AnnouncementLevel.CRITICAL);
        assertThat(updated.getStartsAt()).isEqualTo(LocalDateTime.parse("2026-12-01T10:00"));
        assertThat(updated.getExpiresAt()).isNull();
    }

    @Test
    void managementPageIsRenderedForSilasAdminWithPermission() throws Exception {
        grantAnnouncementManagementPermission();
        mockMvc.perform(get("/admin/manage-announcements")
                        .with(userOauth2Login(silasAdminUser)))
                .andExpect(status().isOk())
                .andExpect(view().name("manage-announcement"));
    }

    @Test
    void silasAdminWithoutPermissionCannotAccessOrCreateAnnouncements() throws Exception {
        revokeAnnouncementManagementPermission();
        mockMvc.perform(get("/admin/manage-announcements")
                        .with(userOauth2Login(silasAdminUser)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/admin/manage-announcements/create")
                        .with(userOauth2Login(silasAdminUser))
                        .with(csrf())
                        .param("announcementJson", """
                                {"title":"Unauthorized announcement","message":"Must not be saved","level":"INFO"}
                                """))
                .andExpect(status().isForbidden());

        assertThat(announcementRepository.findAll())
                .noneMatch(announcement -> announcement.getTitle().equals("Unauthorized announcement"));
    }

    private void grantAnnouncementManagementPermission() {
        updateAnnouncementManagementPermission(true);
    }

    private void revokeAnnouncementManagementPermission() {
        updateAnnouncementManagementPermission(false);
    }

    private void updateAnnouncementManagementPermission(boolean allowed) {
        AppRole silasAdminRole = appRoleRepository.findAllWithPermissions().stream()
                .filter(AppRole::isAuthzRole)
                .filter(role -> role.getName().equals("SILAS System Administration"))
                .findFirst()
                .orElseThrow();
        Set<Permission> permissions = new HashSet<>(silasAdminRole.getPermissions());
        if (allowed) {
            permissions.add(Permission.MANAGE_SILAS_ANNOUNCEMENTS);
        } else {
            permissions.remove(Permission.MANAGE_SILAS_ANNOUNCEMENTS);
        }
        silasAdminRole.setPermissions(permissions);
        appRoleRepository.saveAndFlush(silasAdminRole);
    }
}
