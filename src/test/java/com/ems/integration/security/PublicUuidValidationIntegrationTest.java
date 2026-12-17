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

/** Verifies malformed and unknown UUID behavior for the remaining public resource lookup routes. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@WithMockUser(authorities = {
        "user.read",
        "announcement.read",
        "performance.read",
        "payroll.read"
})
class PublicUuidValidationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void userAnnouncementPerformanceAndPayrollLookupsRejectMalformedAndUnknownUuids()
            throws Exception {
        assertMalformedAndUnknown("/api/users/public/");
        assertMalformedAndUnknown("/api/announcements/public/");
        assertMalformedAndUnknown("/api/performance/public/");
        assertMalformedAndUnknown("/api/payroll/public/");
    }

    private void assertMalformedAndUnknown(String routePrefix) throws Exception {
        mockMvc.perform(get(routePrefix + "not-a-uuid"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get(routePrefix + UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }
}
