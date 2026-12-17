package com.ems.integration.security;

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
import java.time.ZoneId;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies announcement creation and update operations require announcement.manage.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AnnouncementWritePermissionAuthorizationIntegrationTest {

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
    void announcementCreateRequiresAnnouncementManagePermission() throws Exception {
        String suffix = suffix();
        User manager = createUser("announcement-create-manager-" + suffix + "@example.test",
                Set.of("announcement.manage"));
        User reader = createUser("announcement-create-reader-" + suffix + "@example.test",
                Set.of("announcement.read"));
        String request = announcementRequest("Created announcement " + suffix);

        mockMvc.perform(post("/api/announcements")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(manager))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().is2xxSuccessful());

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
    void announcementUpdateRequiresAnnouncementManageOnNumericAndPublicUuidRoutes()
            throws Exception {
        String suffix = suffix();
        Announcement numericAnnouncement = createAnnouncement("numeric-" + suffix);
        Announcement publicAnnouncement = createAnnouncement("public-" + suffix);
        User manager = createUser("announcement-update-manager-" + suffix + "@example.test",
                Set.of("announcement.manage"));
        User reader = createUser("announcement-update-reader-" + suffix + "@example.test",
                Set.of("announcement.read"));
        String request = announcementRequest("Updated announcement " + suffix);

        mockMvc.perform(put("/api/announcements/" + numericAnnouncement.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(manager))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().is2xxSuccessful());
        mockMvc.perform(put("/api/announcements/public/" + publicAnnouncement.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(manager))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().is2xxSuccessful());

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
        LocalDate today = LocalDate.now(ZoneId.of("Africa/Nairobi"));
        return announcementRepository.saveAndFlush(Announcement.builder()
                .title("Existing announcement " + suffix)
                .message("Synthetic announcement for write authorization tests.")
                .publishDate(today.minusDays(1))
                .expiryDate(today.plusDays(1))
                .build());
    }

    private String announcementRequest(String title) {
        LocalDate today = LocalDate.now(ZoneId.of("Africa/Nairobi"));
        return """
                {
                  "title": "%s",
                  "message": "Synthetic announcement content for authorization tests.",
                  "publishDate": "%s",
                  "expiryDate": "%s"
                }
                """.formatted(title, today, today.plusDays(7));
    }

    private User createUser(String username, Set<String> permissionCodes) {
        String suffix = suffix();
        Set<Permission> permissions = permissionCodes.stream()
                .map(code -> permissionRepository.findById(code).orElseThrow())
                .collect(java.util.stream.Collectors.toSet());

        AccessBundle bundle = new AccessBundle();
        bundle.setCode("ANNOUNCEMENT_WRITE_BUNDLE_" + suffix);
        bundle.setName("Announcement write test bundle");
        bundle.setDescription("Synthetic bundle for announcement write authorization tests.");
        bundle.setBuiltIn(false);
        bundle.setPermissions(permissions);
        AccessBundle savedBundle = accessBundleRepository.saveAndFlush(bundle);

        AccessRole role = new AccessRole();
        role.setCode("ANNOUNCEMENT_WRITE_ROLE_" + suffix);
        role.setName("Announcement write test role");
        role.setDescription("Synthetic role for announcement write authorization tests.");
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
