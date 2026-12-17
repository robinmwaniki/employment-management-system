package com.ems.announcement.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.entity.AccessBundle;
import com.ems.entity.AccessRole;
import com.ems.entity.Announcement;
import com.ems.entity.Permission;
import com.ems.entity.Role;
import com.ems.entity.User;
import com.ems.repository.AccessBundleRepository;
import com.ems.repository.AccessRoleRepository;
import com.ems.repository.AnnouncementRepository;
import com.ems.repository.PermissionRepository;
import com.ems.repository.UserRepository;
import com.ems.security.jwt.JwtService;
import com.ems.security.service.CustomUserDetailsService;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies announcement read and mutation permissions across numeric and
 * public-UUID routes with PostgreSQL-backed users and access bundles.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AnnouncementPermissionAuthorizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AnnouncementRepository announcementRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AccessRoleRepository accessRoleRepository;

    @Autowired
    private AccessBundleRepository accessBundleRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private CustomUserDetailsService userDetailsService;

    @Autowired
    private JwtService jwtService;

    @Test
    @Transactional
    void announcementReadPermissionProtectsCollectionAndNumericAndPublicUuidRoutes()
            throws Exception {
        String suffix = suffix();
        Announcement announcement = createAnnouncement("read-" + suffix);
        User reader = createUser("announcement-reader-" + suffix + "@example.test",
                "announcement.read");
        User denied = createUser("announcement-denied-" + suffix + "@example.test");
        String readerToken = bearerToken(reader);
        String deniedToken = bearerToken(denied);

        mockMvc.perform(get("/api/announcements")
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/announcements/" + announcement.getId())
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/announcements/public/" + announcement.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/announcements")
                        .header(HttpHeaders.AUTHORIZATION, deniedToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/announcements/" + announcement.getId())
                        .header(HttpHeaders.AUTHORIZATION, deniedToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/announcements/public/" + announcement.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, deniedToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/announcements"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/announcements/" + announcement.getId()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/announcements/public/" + announcement.getPublicId()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void announcementManagePermissionProtectsNumericAndPublicUuidDeleteRoutes()
            throws Exception {
        String suffix = suffix();
        Announcement numericAnnouncement = createAnnouncement("delete-numeric-" + suffix);
        Announcement publicAnnouncement = createAnnouncement("delete-public-" + suffix);
        Announcement protectedNumeric = createAnnouncement("protected-numeric-" + suffix);
        Announcement protectedPublic = createAnnouncement("protected-public-" + suffix);
        User manager = createUser("announcement-manager-" + suffix + "@example.test",
                "announcement.manage");
        User reader = createUser("announcement-delete-reader-" + suffix + "@example.test",
                "announcement.read");
        String managerToken = bearerToken(manager);
        String readerToken = bearerToken(reader);

        mockMvc.perform(delete("/api/announcements/" + numericAnnouncement.getId())
                        .header(HttpHeaders.AUTHORIZATION, managerToken))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/announcements/public/" + publicAnnouncement.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, managerToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/announcements/" + protectedNumeric.getId())
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/announcements/public/" + protectedPublic.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/announcements/" + protectedNumeric.getId()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/announcements/public/" + protectedPublic.getPublicId()))
                .andExpect(status().isUnauthorized());
    }


    @Test
    @Transactional
    void announcementCreateRequiresManagePermission() throws Exception {
        String suffix = suffix();
        User manager = createUser("announcement-create-manager-" + suffix + "@example.test",
                "announcement.manage");
        User reader = createUser("announcement-create-reader-" + suffix + "@example.test",
                "announcement.read");
        String request = """
                {
                  "title": "Created announcement %s",
                  "message": "Synthetic authorization integration test announcement.",
                  "publishDate": "%s",
                  "expiryDate": "%s"
                }
                """.formatted(suffix, LocalDate.now(java.time.ZoneId.of("Africa/Nairobi")),
                LocalDate.now(java.time.ZoneId.of("Africa/Nairobi")).plusDays(1));

        mockMvc.perform(post("/api/announcements")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(manager))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/announcements")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/announcements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void announcementUpdateRequiresManagePermissionOnNumericAndPublicUuidRoutes()
            throws Exception {
        String suffix = suffix();
        Announcement numericAnnouncement = createAnnouncement("update-numeric-" + suffix);
        Announcement publicAnnouncement = createAnnouncement("update-public-" + suffix);
        User manager = createUser("announcement-update-manager-" + suffix + "@example.test",
                "announcement.manage");
        User reader = createUser("announcement-update-reader-" + suffix + "@example.test",
                "announcement.read");
        String request = """
                {
                  "title": "Updated announcement %s",
                  "message": "Updated by the authorization integration test.",
                  "publishDate": "%s",
                  "expiryDate": "%s"
                }
                """.formatted(suffix, LocalDate.now(java.time.ZoneId.of("Africa/Nairobi")),
                LocalDate.now(java.time.ZoneId.of("Africa/Nairobi")).plusDays(1));

        mockMvc.perform(put("/api/announcements/" + numericAnnouncement.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(manager))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/announcements/public/" + publicAnnouncement.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(manager))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/announcements/" + numericAnnouncement.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/announcements/public/" + publicAnnouncement.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/announcements/" + numericAnnouncement.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/announcements/public/" + publicAnnouncement.getPublicId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isUnauthorized());
    }

    private Announcement createAnnouncement(String suffix) {
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Africa/Nairobi"));
        return announcementRepository.saveAndFlush(Announcement.builder()
                .title("Authorization test announcement " + suffix)
                .message("Synthetic announcement used only by the authorization integration test.")
                .publishDate(today.minusDays(1))
                .expiryDate(today.plusDays(1))
                .build());
    }

    private User createUser(String username, String... permissionCodes) {
        String suffix = suffix();
        Set<Permission> permissions = java.util.Arrays.stream(permissionCodes)
                .map(code -> permissionRepository.findById(code).orElseThrow())
                .collect(java.util.stream.Collectors.toSet());

        AccessBundle bundle = new AccessBundle();
        bundle.setCode("ANNOUNCEMENT_TEST_BUNDLE_" + suffix);
        bundle.setName("Announcement authorization test bundle");
        bundle.setDescription("Synthetic bundle for announcement authorization tests.");
        bundle.setBuiltIn(false);
        bundle.setPermissions(permissions);
        AccessBundle savedBundle = accessBundleRepository.saveAndFlush(bundle);

        AccessRole role = new AccessRole();
        role.setCode("ANNOUNCEMENT_TEST_ROLE_" + suffix);
        role.setName("Announcement authorization test role");
        role.setDescription("Synthetic role for announcement authorization tests.");
        role.setBuiltIn(false);
        role.setBundles(Set.of(savedBundle));
        AccessRole savedRole = accessRoleRepository.saveAndFlush(role);

        return userRepository.saveAndFlush(User.builder()
                .username(username)
                .password("integration-test-password-not-used-for-authentication")
                .role(Role.ROLE_EMPLOYEE)
                .enabled(true)
                .accessRoles(Set.of(savedRole))
                .build());
    }

    private String bearerToken(User user) {
        return "Bearer " + jwtService.generateToken(
                userDetailsService.loadUserByUsername(user.getUsername()));
    }

    private String suffix() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }
}
