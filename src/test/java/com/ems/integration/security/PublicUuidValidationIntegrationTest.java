package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@WithMockUser(authorities = {
        "user.read",
        "user.manage",
        "employee.read",
        "employee.delete",
        "department.read",
        "department.delete",
        "access.read",
        "announcement.read",
        "performance.read",
        "payroll.read",
        "attendance.read",
        "leave.read",
        "notification.manage",
        "leave.approve",
        "leave.manage",
        "performance.delete",
        "payroll.manage",
        "announcement.manage",
        "access.manage"
})
class PublicUuidValidationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void employeeDepartmentAndUserLookupsRejectMalformedAndUnknownUuids()
            throws Exception {
        assertMalformedAndUnknown("/api/employees/public/");
        assertMalformedAndUnknown("/api/departments/public/");
        assertMalformedAndUnknown("/api/users/public/");
    }

    @Test
    void accessBundleAndRoleLookupsRejectMalformedAndUnknownUuids()
            throws Exception {
        assertMalformedAndUnknown("/api/access/bundles/by-public-id/");
        assertMalformedAndUnknown("/api/access/roles/by-public-id/");
    }

    @Test
    void announcementPerformanceAndPayrollLookupsRejectMalformedAndUnknownUuids()
            throws Exception {
        assertMalformedAndUnknown("/api/announcements/public/");
        assertMalformedAndUnknown("/api/performance/public/");
        assertMalformedAndUnknown("/api/payroll/public/");
    }

    @Test
    void attendanceAndLeaveLookupsRejectMalformedAndUnknownUuids()
            throws Exception {
        assertMalformedAndUnknown("/api/attendance/public/");
        assertMalformedAndUnknown("/api/leaves/public/");
    }

    @Test
    void leavePerformanceAndPayrollUuidMutationsRejectMalformedAndUnknownIds()
            throws Exception {
        assertMalformedAndUnknownMutation(
                "/api/leaves/public/", "/approve", "PUT");
        assertMalformedAndUnknownMutation(
                "/api/leaves/public/", "/reject", "PUT");
        assertMalformedAndUnknownMutation(
                "/api/leaves/public/", "/cancel", "PUT");
        assertMalformedAndUnknownMutation(
                "/api/performance/public/", "", "DELETE");
        assertMalformedAndUnknownMutation(
                "/api/payroll/public/", "", "DELETE");
        assertMalformedAndUnknownMutation(
                "/api/announcements/public/", "", "DELETE");
        assertMalformedAndUnknownMutation(
                "/api/access/bundles/by-public-id/", "", "DELETE");
        assertMalformedAndUnknownMutation(
                "/api/access/roles/by-public-id/", "", "DELETE");
    }


    @Test
    void employeeAndDepartmentUuidDeletesRejectMalformedAndUnknownIds() throws Exception {
        assertMalformedAndUnknownMutation("/api/employees/public/", "", "DELETE");
        assertMalformedAndUnknownMutation("/api/departments/public/", "", "DELETE");
    }

    @Test
    void userUuidLifecycleMutationsRejectMalformedAndUnknownIds() throws Exception {
        assertMalformedAndUnknownMutation("/api/users/public/", "", "DELETE");
        assertMalformedAndUnknownPost("/api/users/public/", "/enable");
        assertMalformedAndUnknownPost("/api/users/public/", "/disable");
    }

    private void assertMalformedAndUnknownPost(String routePrefix, String suffix)
            throws Exception {
        mockMvc.perform(post(routePrefix + "not-a-uuid" + suffix))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(routePrefix + UUID.randomUUID() + suffix))
                .andExpect(status().isNotFound());
    }

    private void assertMalformedAndUnknownMutation(
            String routePrefix, String suffix, String method) throws Exception {
        String malformedUrl = routePrefix + "not-a-uuid" + suffix;
        String unknownUrl = routePrefix + UUID.randomUUID() + suffix;

        if ("PUT".equals(method)) {
            mockMvc.perform(put(malformedUrl))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(put(unknownUrl))
                    .andExpect(status().isNotFound());
        } else {
            mockMvc.perform(delete(malformedUrl))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(delete(unknownUrl))
                    .andExpect(status().isNotFound());
        }
    }

    @Test
    void employeePhotoPayslipAndUserRoleLookupsRejectMalformedAndUnknownUuids()
            throws Exception {
        assertMalformedAndUnknown("/api/employees/public/", "/photo");
        assertMalformedAndUnknown("/api/payslips/public/", "");
        assertMalformedAndUnknown("/api/access/users/", "/roles");
    }

    @Test
    void notificationMarkReadRejectsMalformedAndUnknownUuids() throws Exception {
        mockMvc.perform(post("/api/notifications/public/not-a-uuid/read"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/notifications/public/" + UUID.randomUUID() + "/read"))
                .andExpect(status().isNotFound());
    }

    private void assertMalformedAndUnknown(String routePrefix, String suffix) throws Exception {
        mockMvc.perform(get(routePrefix + "not-a-uuid" + suffix))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get(routePrefix + UUID.randomUUID() + suffix))
                .andExpect(status().isNotFound());
    }

    private void assertMalformedAndUnknown(String routePrefix) throws Exception {
        mockMvc.perform(get(routePrefix + "not-a-uuid"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get(routePrefix + UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }
}
