package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.entity.AccessBundle;
import com.ems.entity.AccessRole;
import com.ems.entity.Role;
import com.ems.entity.User;
import com.ems.repository.AccessBundleRepository;
import com.ems.repository.AccessRoleRepository;
import com.ems.repository.PermissionRepository;
import com.ems.repository.UserRepository;
import com.ems.security.jwt.JwtService;
import com.ems.security.service.CustomUserDetailsService;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Exercises every access-administration read and mutation route through the
 * bearer-token filter and method-security boundary.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AccessAdministrationPermissionAuthorizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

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
    void accessReadAndManagePermissionsProtectEveryAccessAdministrationRoute()
            throws Exception {
        String suffix = suffix();
        String publicId = UUID.randomUUID().toString();
        User manager = createUser("access-manager-" + suffix + "@example.test",
                Set.of("access.manage"));
        User reader = createUser("access-reader-" + suffix + "@example.test",
                Set.of("access.read"));
        User unrelated = createUser("access-unrelated-" + suffix + "@example.test",
                Set.of("employee.read"));

        String managerToken = bearerToken(manager);
        String readerToken = bearerToken(reader);
        String unrelatedToken = bearerToken(unrelated);

        List<Route> readRoutes = List.of(
                new Route("GET", "/api/access/permissions", null, 200),
                new Route("GET", "/api/access/bundles", null, 200),
                new Route("GET", "/api/access/bundles/by-public-id/" + publicId, null, 404),
                new Route("GET", "/api/access/roles", null, 200),
                new Route("GET", "/api/access/roles/by-public-id/" + publicId, null, 404),
                new Route("GET", "/api/access/users/" + publicId + "/roles", null, 404)
        );

        for (Route route : readRoutes) {
            perform(route, managerToken).andExpect(status().is(route.allowedStatus()));
            perform(route, readerToken).andExpect(status().is(route.allowedStatus()));
            perform(route, unrelatedToken).andExpect(status().isForbidden());
            perform(route, null).andExpect(status().isUnauthorized());
        }

        String bundleBody = """
                {
                  "code": "ACCESS_TEST_BUNDLE_%s",
                  "name": "Access administration test bundle",
                  "description": "Synthetic bundle used by a rolled-back authorization test.",
                  "permissionCodes": ["employee.read"]
                }
                """.formatted(suffix);
        AccessBundle roleBundleFixture = new AccessBundle();
        roleBundleFixture.setCode("ACCESS_ROLE_FIXTURE_BUNDLE_" + suffix);
        roleBundleFixture.setName("Access role route test bundle");
        roleBundleFixture.setDescription("Custom bundle assigned to the synthetic role fixture.");
        roleBundleFixture.setBuiltIn(false);
        roleBundleFixture.setPermissions(Set.of(
                permissionRepository.findById("employee.read").orElseThrow()));
        Long existingBundleId = accessBundleRepository.saveAndFlush(roleBundleFixture).getId();
        String roleBody = """
                {
                  "code": "ACCESS_TEST_ROLE_%s",
                  "name": "Access administration test role",
                  "description": "Synthetic role used by a rolled-back authorization test.",
                  "bundleIds": [%d],
                  "bundlePublicIds": []
                }
                """.formatted(suffix, existingBundleId);
        String assignmentBody = """
                {
                  "roleIds": [],
                  "rolePublicIds": []
                }
                """;

        List<Route> manageRoutes = List.of(
                new Route("POST", "/api/access/bundles", bundleBody, 201),
                new Route("PUT", "/api/access/bundles/" + Long.MAX_VALUE, bundleBody, 404),
                new Route("PUT", "/api/access/bundles/by-public-id/" + publicId, bundleBody, 404),
                new Route("DELETE", "/api/access/bundles/" + Long.MAX_VALUE, null, 404),
                new Route("DELETE", "/api/access/bundles/by-public-id/" + publicId, null, 404),
                new Route("POST", "/api/access/roles", roleBody, 201),
                new Route("PUT", "/api/access/roles/" + Long.MAX_VALUE, roleBody, 404),
                new Route("PUT", "/api/access/roles/by-public-id/" + publicId, roleBody, 404),
                new Route("DELETE", "/api/access/roles/" + Long.MAX_VALUE, null, 404),
                new Route("DELETE", "/api/access/roles/by-public-id/" + publicId, null, 404),
                new Route("PUT", "/api/access/users/" + publicId + "/roles", assignmentBody, 404)
        );

        for (Route route : manageRoutes) {
            perform(route, managerToken).andExpect(status().is(route.allowedStatus()));
            perform(route, readerToken).andExpect(status().isForbidden());
            perform(route, unrelatedToken).andExpect(status().isForbidden());
            perform(route, null).andExpect(status().isUnauthorized());
        }
    }

    @Test
    @Transactional
    void malformedBundleAndRolePublicIdsAreRejectedForReadAndMutationRoutes() throws Exception {
        User manager = createUser("access-uuid-validation-" + suffix() + "@example.test",
                Set.of("access.manage"));
        String token = bearerToken(manager);
        String bundleBody = """
                {
                  "code": "UUID_VALIDATION_BUNDLE_%s",
                  "name": "UUID validation bundle",
                  "description": "Synthetic request for malformed UUID route validation.",
                  "permissionCodes": ["employee.read"]
                }
                """.formatted(suffix());
        String roleBody = """
                {
                  "code": "UUID_VALIDATION_ROLE_%s",
                  "name": "UUID validation role",
                  "description": "Synthetic request for malformed UUID route validation.",
                  "bundleIds": [],
                  "bundlePublicIds": []
                }
                """.formatted(suffix());

        List<Route> malformedRoutes = List.of(
                new Route("GET", "/api/access/bundles/by-public-id/not-a-uuid", null, 400),
                new Route("PUT", "/api/access/bundles/by-public-id/not-a-uuid", bundleBody, 400),
                new Route("DELETE", "/api/access/bundles/by-public-id/not-a-uuid", null, 400),
                new Route("GET", "/api/access/roles/by-public-id/not-a-uuid", null, 400),
                new Route("PUT", "/api/access/roles/by-public-id/not-a-uuid", roleBody, 400),
                new Route("DELETE", "/api/access/roles/by-public-id/not-a-uuid", null, 400)
        );

        for (Route route : malformedRoutes) {
            perform(route, token).andExpect(status().isBadRequest());
        }
    }

    private org.springframework.test.web.servlet.ResultActions perform(
            Route route, String bearerToken) throws Exception {
        MockHttpServletRequestBuilder request = request(
                HttpMethod.valueOf(route.method()), route.path());

        if (bearerToken != null) {
            request.header(HttpHeaders.AUTHORIZATION, bearerToken);
        }
        if (route.body() != null) {
            request.contentType(MediaType.APPLICATION_JSON)
                    .content(route.body());
        }

        return mockMvc.perform(request);
    }

    private User createUser(String username, Set<String> permissionCodes) {
        String suffix = suffix();

        AccessBundle bundle = new AccessBundle();
        bundle.setCode("ACCESS_ROUTE_TEST_BUNDLE_" + suffix);
        bundle.setName("Access route test bundle");
        bundle.setDescription("Synthetic bundle for access route authorization tests.");
        bundle.setBuiltIn(false);
        bundle.setPermissions(permissionCodes.stream()
                .map(code -> permissionRepository.findById(code).orElseThrow())
                .collect(java.util.stream.Collectors.toSet()));
        AccessBundle savedBundle = accessBundleRepository.saveAndFlush(bundle);

        AccessRole role = new AccessRole();
        role.setCode("ACCESS_ROUTE_TEST_ROLE_" + suffix);
        role.setName("Access route test role");
        role.setDescription("Synthetic role for access route authorization tests.");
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

    private record Route(String method, String path, String body, int allowedStatus) {
    }
}
