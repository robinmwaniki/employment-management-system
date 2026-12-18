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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@WithMockUser(authorities = {
        "user.read",
        "employee.read",
        "department.read",
        "access.read",
        "announcement.read",
        "performance.read",
        "payroll.read",
        "attendance.read",
        "leave.read",
        "notification.manage"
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
    void employeePhotoPayslipAndUserRoleLookupsRejectMalformedAndUnknownUuids()
            throws Exception {
        assertMalformedAndUnknown("/api/employees/public/", "/photo");
        assertMalformedAndUnknown("/api/payslips/public/", "");
        assertMalformedAndUnknown("/api/access/users/", "/roles");
    }

    @Test
    void notificationMarkReadRejectsMalformedAndUnknownUuids() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/notifications/public/not-a-uuid/read"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/notifications/public/" + UUID.randomUUID() + "/read"))
                .andExpect(status().isNotFound());
    }

    private void assertMalformedAndUnknown(String routePrefix) throws Exception {\n        assertMalformedAndUnknown(routePrefix, "");\n    }\n\n    private void assertMalformedAndUnknown(String routePrefix, String suffix) throws Exception {
        mockMvc.perform(get(routePrefix + "not-a-uuid" + suffix))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get(routePrefix + UUID.randomUUID() + suffix))
                .andExpect(status().isNotFound());
    }


}
