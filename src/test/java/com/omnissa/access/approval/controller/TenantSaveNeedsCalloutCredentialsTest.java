package com.omnissa.access.approval.controller;

import com.omnissa.access.approval.repository.OmnissaServerRepository;
import com.omnissa.access.approval.update.RegistryClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A tenant saved through the API makes the callout endpoint worth attacking,
 * exactly as one named in {@code OMNISSA_BOOTSTRAP_URL} does. Until 1.25.2
 * only the variable was checked, so an install that saved its tenant here,
 * with no callout credentials, ran with {@code POST /api/approvals/new} open.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:tenant-save-needs-credentials;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "omnissa.api.username=",
        "omnissa.bootstrap.url="
})
class TenantSaveNeedsCalloutCredentialsTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OmnissaServerRepository repository;

    @MockitoBean
    RegistryClient registryClient;

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("with no callout credentials, saving a tenant is refused and nothing is stored")
    void saveIsRefused() throws Exception {
        mockMvc.perform(post("/api/config/server").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"tenant.invalid\",\"clientId\":\"svc\",\"clientSecret\":\"s3cret-value\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("OMNISSA_API_USERNAME")));
        assertThat(repository.count()).isZero();
    }
}
