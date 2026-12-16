package uk.gov.justice.laa.portal.landingpage.controller;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MvcResult;
import uk.gov.justice.laa.portal.landingpage.entity.AppRole;
import uk.gov.justice.laa.portal.landingpage.entity.Announcement;
import uk.gov.justice.laa.portal.landingpage.entity.AnnouncementLevel;
import uk.gov.justice.laa.portal.landingpage.entity.Permission;
import uk.gov.justice.laa.portal.landingpage.repository.AnnouncementRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
        mockMvc.perform(post("/admin/manage-announcements/create")
                        .with(userOauth2Login(silasAdminUser))
                        .with(csrf())
                        .param("title", "Integration announcement")
                        .param("message", "Created through the management page")
                        .param("level", "WARNING")
                        .param("startsAt", "2026-12-01T09:00")
                        .param("expiresAt", "2026-12-02T09:00")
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

        mockMvc.perform(post("/admin/manage-announcements/{id}/update", created.getId())
                        .with(userOauth2Login(silasAdminUser))
                        .with(csrf())
                        .param("title", "Updated integration announcement")
                        .param("message", "Updated through the management page")
                        .param("level", "CRITICAL")
                        .param("startsAt", "2026-12-01T10:00")
                        .param("page", "2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/manage-announcements?page=2"));

        Announcement updated = announcementRepository.findById(created.getId()).orElseThrow();
        assertThat(updated.getTitle()).isEqualTo("Updated integration announcement");
        assertThat(updated.getMessage()).isEqualTo("Updated through the management page");
        assertThat(updated.getLevel()).isEqualTo(AnnouncementLevel.CRITICAL);
        assertThat(updated.getStartsAt()).isEqualTo(LocalDateTime.parse("2026-12-01T10:00"));
        assertThat(updated.getExpiresAt()).isNull();
        MvcResult edit = mockMvc.perform(get("/admin/manage-announcements").with(userOauth2Login(silasAdminUser))
                        .param("selected", created.getId().toString()))
                .andExpect(status().isOk()).andReturn();
        assertThat(edit.getResponse().getContentAsString())
                .contains("Updated integration announcement", "value=\"2026-12-01T10:00:00\"");
    }

    @Test
    void silasAdminWithPermissionCanDeleteAnnouncement() throws Exception {
        grantAnnouncementManagementPermission();
        Announcement announcement = announcementRepository.save(Announcement.builder()
                .title("Announcement to delete")
                .message("Delete through the management endpoint")
                .level(AnnouncementLevel.INFO)
                .startsAt(LocalDateTime.parse("2026-12-01T09:00"))
                .build());

        mockMvc.perform(post("/admin/manage-announcements/{id}/delete", announcement.getId())
                        .with(userOauth2Login(silasAdminUser))
                        .with(csrf())
                        .param("page", "2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/manage-announcements?page=2"));

        assertThat(announcementRepository.findById(announcement.getId())).isEmpty();
    }

    @Test
    void announcementRestApiSupportsCreateListGetPatchAndDelete() throws Exception {
        grantAnnouncementManagementPermission();
        String createJson = """
                {"title":"REST announcement","message":"Created through the REST API","level":"WARNING",
                 "starts_at":"%s","expires_at":"%s"}
                """.formatted(LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1));
        MvcResult createResult = mockMvc.perform(post("/laa/announcements")
                        .with(userOauth2Login(silasAdminUser)).with(csrf())
                        .contentType("application/json")
                        .content(createJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Announcement created successfully."))
                .andReturn();
        String id = com.jayway.jsonpath.JsonPath.read(createResult.getResponse().getContentAsString(), "$.id");
        Map<String, Object> response = com.jayway.jsonpath.JsonPath.read(createResult.getResponse().getContentAsString(), "$");
        assertThat(response).containsOnlyKeys("success", "message", "id");
        assertThat(createResult.getResponse().getHeader("Location")).endsWith("/laa/announcements/" + id);
        assertThat(announcementRepository.findById(UUID.fromString(id)).orElseThrow().getTitle())
                .isEqualTo("REST announcement");

        MvcResult listResult = mockMvc.perform(get("/laa/announcements").with(userOauth2Login(silasAdminUser)))
                .andExpect(status().isOk())
                .andReturn();
        List<String> ids = com.jayway.jsonpath.JsonPath.read(
                listResult.getResponse().getContentAsString(), "$[*].id");
        assertThat(ids).contains(id);

        MvcResult getResult = mockMvc.perform(get("/laa/announcements/{id}", id).with(userOauth2Login(silasAdminUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level").value("warning"))
                .andReturn();
        Map<String, Object> getResponse = com.jayway.jsonpath.JsonPath.read(getResult.getResponse().getContentAsString(), "$");
        assertThat(getResponse).containsOnlyKeys("id", "title", "message", "level", "created_at", "starts_at", "expires_at");
        assertThat((String) getResponse.get("starts_at")).endsWith("Z");
        assertThat((String) getResponse.get("created_at")).endsWith("Z");

        MvcResult updateResult = mockMvc.perform(patch("/laa/announcements/{id}", id)
                        .with(userOauth2Login(silasAdminUser)).with(csrf())
                        .contentType("application/json")
                        .content("""
                                {"title":"Updated REST announcement","expires_at":null}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Announcement updated successfully."))
                .andReturn();
        Map<String, Object> updateResponse = com.jayway.jsonpath.JsonPath.read(updateResult.getResponse().getContentAsString(), "$");
        assertThat(updateResponse).containsOnlyKeys("success", "message");
        Announcement updated = announcementRepository.findById(UUID.fromString(id)).orElseThrow();
        assertThat(updated.getTitle()).isEqualTo("Updated REST announcement");
        assertThat(updated.getExpiresAt()).isNull();

        MvcResult deleteResult = mockMvc.perform(delete("/laa/announcements/{id}", id)
                        .with(userOauth2Login(silasAdminUser)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Announcement deleted successfully."))
                .andReturn();
        Map<String, Object> deleteResponse = com.jayway.jsonpath.JsonPath.read(deleteResult.getResponse().getContentAsString(), "$");
        assertThat(deleteResponse).containsOnlyKeys("success", "message");
        assertThat(announcementRepository.findById(UUID.fromString(id))).isEmpty();
        mockMvc.perform(patch("/laa/announcements/{id}", id)
                        .with(userOauth2Login(silasAdminUser)).with(csrf())
                        .contentType("application/json").content("{\"title\":\"Missing\"}"))
                .andExpect(status().isNotFound())
                .andExpect(content().json("""
                        {"success":false,"code":"NOT_FOUND","message":"Announcement not found"}
                        """, true));
        mockMvc.perform(delete("/laa/announcements/{id}", id)
                        .with(userOauth2Login(silasAdminUser)).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(content().json("""
                        {"success":false,"code":"NOT_FOUND","message":"Announcement not found"}
                        """, true));
        mockMvc.perform(get("/laa/announcements/{id}", id).with(userOauth2Login(silasAdminUser)))
                .andExpect(status().isNotFound())
                .andExpect(content().json("""
                        {"success":false,"code":"NOT_FOUND","message":"Announcement not found"}
                        """, true));
    }

    @Test
    void announcementApiAcceptsCaseInsensitiveLevelsAndOffsetDates() throws Exception {
        grantAnnouncementManagementPermission();
        MvcResult result = mockMvc.perform(post("/laa/announcements")
                        .with(userOauth2Login(silasAdminUser)).with(csrf())
                        .contentType("application/json")
                        .content("""
                                {"title":"Offset dates","message":"Message","level":"warning",
                                 "starts_at":"2027-01-16T04:00:00Z","expires_at":"2027-07-16T04:00:00Z"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();
        UUID id = UUID.fromString(com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
        Announcement created = announcementRepository.findById(id).orElseThrow();
        assertThat(created.getLevel()).isEqualTo(AnnouncementLevel.WARNING);
        assertThat(created.getStartsAt()).isEqualTo(serverTime("2027-01-16T04:00:00Z"));
        assertThat(created.getExpiresAt()).isEqualTo(serverTime("2027-07-16T04:00:00Z"));
        mockMvc.perform(get("/laa/announcements/{id}", id).with(userOauth2Login(silasAdminUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.starts_at").value("2027-01-16T04:00:00Z"))
                .andExpect(jsonPath("$.expires_at").value("2027-07-16T04:00:00Z"));

        mockMvc.perform(patch("/laa/announcements/{id}", id)
                        .with(userOauth2Login(silasAdminUser)).with(csrf())
                        .contentType("application/json")
                        .content("""
                                {"level":"cRiTiCaL","starts_at":"2027-02-01T04:00:00Z",
                                 "expires_at":"2027-08-16T04:00:00+02:00"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        Announcement updated = announcementRepository.findById(id).orElseThrow();
        assertThat(updated.getLevel()).isEqualTo(AnnouncementLevel.CRITICAL);
        assertThat(updated.getStartsAt()).isEqualTo(serverTime("2027-02-01T04:00:00Z"));
        assertThat(updated.getExpiresAt()).isEqualTo(serverTime("2027-08-16T04:00:00+02:00"));

        for (String invalid : List.of("{\"level\":\"unknown\"}", "{\"level\":42}",
                "{\"starts_at\":\"bad\"}", "{\"expires_at\":42}", "{\"startsAt\":\"2027-01-01T00:00:00\"}")) {
            mockMvc.perform(patch("/laa/announcements/{id}", id)
                            .with(userOauth2Login(silasAdminUser)).with(csrf())
                            .contentType("application/json").content(invalid))
                    .andExpect(status().isBadRequest());
        }
        for (String invalid : List.of(
                "{\"title\":\"Invalid\",\"message\":\"Message\",\"level\":\"unknown\"}",
                "{\"title\":\"Invalid\",\"message\":\"Message\",\"level\":\"warning\",\"expires_at\":\"bad\"}",
                "{\"title\":\"Invalid\",\"message\":\"Message\",\"level\":\"warning\",\"starts_at\":42}",
                "{\"title\":\"Invalid\",\"message\":\"Message\",\"level\":\"warning\",\"expiresAt\":\"2027-01-01T00:00:00\"}",
                "{\"title\":\"Invalid\",\"message\":\"Message\",\"level\":null}")) {
            mockMvc.perform(post("/laa/announcements").with(userOauth2Login(silasAdminUser)).with(csrf())
                            .contentType("application/json").content(invalid))
                    .andExpect(status().isBadRequest());
        }
        assertThat(announcementRepository.findAll()).noneMatch(item -> item.getTitle().equals("Invalid"));
    }

    private static LocalDateTime serverTime(String timestamp) {
        return OffsetDateTime.parse(timestamp).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }

    @Test
    void creationReturnsStructuredValidationErrors() throws Exception {
        grantAnnouncementManagementPermission();
        MvcResult missing = mockMvc.perform(post("/laa/announcements")
                        .with(userOauth2Login(silasAdminUser)).with(csrf())
                        .contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andReturn();
        Map<String, Object> response = com.jayway.jsonpath.JsonPath.read(missing.getResponse().getContentAsString(), "$");
        assertThat(response).containsOnlyKeys("success", "code", "message", "errors");
        List<String> errors = com.jayway.jsonpath.JsonPath.read(missing.getResponse().getContentAsString(), "$.errors");
        assertThat(errors).contains("title is required and must be a non-empty string",
                "message is required and must be a non-empty string",
                "level is required and must be INFO, WARNING or CRITICAL");
        mockMvc.perform(post("/laa/announcements").with(userOauth2Login(silasAdminUser)).with(csrf())
                        .contentType("application/json")
                        .content("{\"title\":\"Invalid\",\"message\":\"Message\",\"level\":\"warning\",\"expires_at\":\"bad\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value("expires_at must be a valid ISO 8601 date-time"));
        for (String invalid : List.of(
                "{\"title\":42,\"message\":\"Message\",\"level\":\"warning\"}",
                "{\"title\":\"Invalid\",\"message\":\"Message\",\"level\":\"warning\",\"expires_at\":\"bad\"}",
                "{\"title\":\"Invalid\",\"message\":\"Message\",\"level\":\"warning\","
                        + "\"starts_at\":\"2027-01-02T00:00\",\"expires_at\":\"2027-01-01T00:00\"}",
                "{bad json")) {
            mockMvc.perform(post("/laa/announcements").with(userOauth2Login(silasAdminUser)).with(csrf())
                            .contentType("application/json").content(invalid))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                    .andExpect(jsonPath("$.errors[0]").isNotEmpty());
        }
        mockMvc.perform(post("/laa/announcements").with(userOauth2Login(silasAdminUser)).with(csrf())
                        .contentType("application/json")
                        .content("{\"title\":\"No expiry\",\"message\":\"Message\",\"level\":\"warning\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void readApiReturnsActiveAndQueuedAnnouncementsButNotExpiredOnes() throws Exception {
        revokeAnnouncementManagementPermission();
        LocalDateTime now = LocalDateTime.now();
        Announcement active = announcementRepository.save(Announcement.builder()
                .title("Active")
                .message("Active announcement")
                .level(AnnouncementLevel.INFO)
                .startsAt(now.minusDays(1))
                .expiresAt(now.plusDays(1))
                .build());
        Announcement future = announcementRepository.save(Announcement.builder()
                .title("Future")
                .message("Future announcement")
                .level(AnnouncementLevel.WARNING)
                .startsAt(now.plusDays(1))
                .build());
        Announcement expired = announcementRepository.save(Announcement.builder()
                .title("Expired")
                .message("Expired announcement")
                .level(AnnouncementLevel.CRITICAL)
                .startsAt(now.minusDays(2))
                .expiresAt(now.minusDays(1))
                .build());

        MvcResult result = mockMvc.perform(get("/laa/announcements").with(userOauth2Login(silasAdminUser)))
                .andExpect(status().isOk())
                .andReturn();
        List<String> ids = com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$[*].id");
        assertThat(ids).contains(active.getId().toString(), future.getId().toString())
                .doesNotContain(expired.getId().toString());

        mockMvc.perform(get("/laa/announcements/{id}", active.getId()).with(userOauth2Login(silasAdminUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(active.getId().toString()));
        mockMvc.perform(get("/laa/announcements/{id}", future.getId())
                        .with(userOauth2Login(silasAdminUser)).accept("application/json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(future.getId().toString()));
        mockMvc.perform(get("/laa/announcements/{id}", expired.getId())
                        .with(userOauth2Login(silasAdminUser)).accept("application/json"))
                .andExpect(status().isNotFound())
                .andExpect(content().json("""
                        {"success":false,"code":"NOT_FOUND","message":"Announcement not found"}
                        """, true));
        mockMvc.perform(get("/laa/announcements/{id}", UUID.randomUUID())
                        .with(userOauth2Login(silasAdminUser)).accept("application/json"))
                .andExpect(status().isNotFound());
    }

    @Test
    void announcementApiReadsRequireSignIn() throws Exception {
        mockMvc.perform(get("/laa/announcements"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/laa/announcements/{id}", UUID.randomUUID()))
                .andExpect(status().is3xxRedirection());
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
    void managementFormValidatesAndPreservesFields() throws Exception {
        grantAnnouncementManagementPermission();
        mockMvc.perform(get("/admin/manage-announcements").with(userOauth2Login(silasAdminUser)).param("create", "true"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.containsString("name=\"title\"")));
        MvcResult invalid = mockMvc.perform(post("/admin/manage-announcements/create")
                        .with(userOauth2Login(silasAdminUser)).with(csrf())
                        .param("title", "").param("message", "Preserved message").param("level", "INFO")
                        .param("startsAt", "invalid-date"))
                .andExpect(status().isOk())
                .andExpect(view().name("manage-announcement"))
                .andReturn();
        assertThat(invalid.getResponse().getContentAsString())
                .contains("Enter a title", "Enter a valid start date and time", "Preserved message");
        mockMvc.perform(post("/admin/manage-announcements/create")
                        .with(userOauth2Login(silasAdminUser)).with(csrf())
                        .param("title", "Bad dates").param("message", "Message").param("level", "INFO")
                        .param("startsAt", "2026-12-02T09:00").param("expiresAt", "2026-12-01T09:00"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.containsString("The expiry date must be after the start date.")));
        assertThat(announcementRepository.findAll()).noneMatch(item -> item.getTitle().equals("Bad dates"));
    }

    @Test
    void patchRejectsInvalidFieldsAndDistinguishesOmittedAndNullExpiry() throws Exception {
        grantAnnouncementManagementPermission();
        Announcement existing = announcementRepository.save(Announcement.builder().title("Patch")
                .message("Original message").level(AnnouncementLevel.INFO)
                .startsAt(LocalDateTime.now().minusDays(1)).expiresAt(LocalDateTime.now().plusDays(1)).build());
        UUID id = existing.getId();
        mockMvc.perform(patch("/laa/announcements/{id}", id).with(userOauth2Login(silasAdminUser)).with(csrf())
                        .contentType("application/json").content("{\"title\":\"Changed\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        assertThat(announcementRepository.findById(id).orElseThrow().getExpiresAt()).isNotNull();
        for (String invalid : List.of("{\"title\":null}", "{\"title\":42}", "{\"level\":\"BAD\"}",
                "{\"starts_at\":null}", "{\"expires_at\":\"bad\"}", "{\"unexpected\":true}",
                "{\"titlePresent\":true}", "[]")) {
            mockMvc.perform(patch("/laa/announcements/{id}", id).with(userOauth2Login(silasAdminUser)).with(csrf())
                            .contentType("application/json").content(invalid))
                    .andExpect(status().isBadRequest());
        }
        assertThat(announcementRepository.findById(id).orElseThrow().getTitle()).isEqualTo("Changed");
        mockMvc.perform(patch("/laa/announcements/{id}", id).with(userOauth2Login(silasAdminUser)).with(csrf())
                        .contentType("application/json").content("{\"expires_at\":null}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        assertThat(announcementRepository.findById(id).orElseThrow().getExpiresAt()).isNull();
    }

    @Test
    void updateAndDeleteReportInvalidRequests() throws Exception {
        grantAnnouncementManagementPermission();
        Announcement existing = announcementRepository.save(Announcement.builder().title("Existing")
                .message("Message").level(AnnouncementLevel.INFO)
                .startsAt(LocalDateTime.now().minusDays(1)).expiresAt(LocalDateTime.now().plusDays(1)).build());
        UUID id = existing.getId();
        mockMvc.perform(patch("/laa/announcements/{id}", id).with(userOauth2Login(silasAdminUser)).with(csrf())
                        .contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"success":false,"code":"BAD_REQUEST","message":"Validation failed",
                         "errors":["At least one field must be provided for update"]}
                        """, true));
        for (String invalid : List.of("{\"title\":null}", "{\"unexpected\":true}", "{")) {
            mockMvc.perform(patch("/laa/announcements/{id}", id).with(userOauth2Login(silasAdminUser)).with(csrf())
                            .contentType("application/json").content(invalid))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                    .andExpect(jsonPath("$.message").value("Validation failed"))
                    .andExpect(jsonPath("$.errors[0]").isNotEmpty());
        }
        mockMvc.perform(patch("/laa/announcements").with(userOauth2Login(silasAdminUser)).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"success":false,"code":"BAD_REQUEST","message":"Announcement ID is required"}
                        """, true));
        mockMvc.perform(delete("/laa/announcements/").with(userOauth2Login(silasAdminUser)).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"success":false,"code":"BAD_REQUEST","message":"Announcement ID is required"}
                        """, true));
        for (String path : List.of("/laa/announcements/invalid", "/laa/announcements/123")) {
            mockMvc.perform(delete(path).with(userOauth2Login(silasAdminUser)).with(csrf()))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().json("""
                            {"success":false,"code":"BAD_REQUEST","message":"Announcement ID must be a valid UUID"}
                            """, true));
            mockMvc.perform(patch(path).with(userOauth2Login(silasAdminUser)).with(csrf())
                            .contentType("application/json").content("{\"title\":\"Changed\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().json("""
                            {"success":false,"code":"BAD_REQUEST","message":"Announcement ID must be a valid UUID"}
                            """, true));
        }
        assertThat(announcementRepository.findById(id).orElseThrow().getTitle()).isEqualTo("Existing");

        revokeAnnouncementManagementPermission();
        mockMvc.perform(delete("/laa/announcements").with(userOauth2Login(silasAdminUser)).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/laa/announcements").with(userOauth2Login(silasAdminUser)).with(csrf()))
                .andExpect(status().isForbidden());
        grantAnnouncementManagementPermission();
        mockMvc.perform(delete("/laa/announcements").with(userOauth2Login(silasAdminUser)))
                .andExpect(status().is3xxRedirection());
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
                        .param("title", "Unauthorized announcement")
                        .param("message", "Must not be saved").param("level", "INFO"))
                .andExpect(status().isForbidden());

        assertThat(announcementRepository.findAll())
                .noneMatch(item -> item.getTitle().equals("Unauthorized announcement"));
    }

    @Test
    void announcementApiWritesRequirePermissionAndCsrf() throws Exception {
        revokeAnnouncementManagementPermission();
        Announcement existing = announcementRepository.save(Announcement.builder()
                .title("Protected")
                .message("Must not be changed")
                .level(AnnouncementLevel.INFO)
                .startsAt(LocalDateTime.now().minusDays(1))
                .build());
        String body = "{\"title\":\"Change\",\"message\":\"Message\",\"level\":\"INFO\"}";
        mockMvc.perform(post("/laa/announcements").with(userOauth2Login(silasAdminUser)).with(csrf())
                        .contentType("application/json").content(body))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/laa/announcements/{id}", existing.getId()).with(userOauth2Login(silasAdminUser))
                        .with(csrf()).contentType("application/json").content("{\"title\":\"Change\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/laa/announcements/{id}", existing.getId()).with(userOauth2Login(silasAdminUser))
                        .with(csrf()))
                .andExpect(status().isForbidden());
        assertThat(announcementRepository.findById(existing.getId()).orElseThrow().getTitle()).isEqualTo("Protected");

        grantAnnouncementManagementPermission();
        mockMvc.perform(post("/laa/announcements").with(userOauth2Login(silasAdminUser))
                        .contentType("application/json").content(body))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(patch("/laa/announcements/{id}", existing.getId()).with(userOauth2Login(silasAdminUser))
                        .contentType("application/json").content("{\"title\":\"Change\"}"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(delete("/laa/announcements/{id}", existing.getId()).with(userOauth2Login(silasAdminUser)))
                .andExpect(status().is3xxRedirection());
        assertThat(announcementRepository.findById(existing.getId()).orElseThrow().getTitle()).isEqualTo("Protected");
    }

    @Test
    void otherBusinessUnitHasNoAnnouncementEndpoint() throws Exception {
        mockMvc.perform(get("/other/announcements").with(userOauth2Login(silasAdminUser)))
                .andExpect(status().isNotFound());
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
            permissions.add(Permission.MANAGE_SERVICE_ANNOUNCEMENTS);
        } else {
            permissions.remove(Permission.MANAGE_SERVICE_ANNOUNCEMENTS);
        }
        silasAdminRole.setPermissions(permissions);
        appRoleRepository.saveAndFlush(silasAdminRole);
    }
}
