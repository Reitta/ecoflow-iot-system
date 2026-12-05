package ecoflow_backend.controller;

import ecoflow_backend.model.Alert;
import ecoflow_backend.repository.AlertRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.UUID;

import static ecoflow_backend.config.SecurityConfig.API_KEY_HEADER;
import static ecoflow_backend.controller.MetricControllerIntegrationTest.TEST_API_KEY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "ecoflow.metrics.api-key=" + TEST_API_KEY)
@AutoConfigureMockMvc
class AlertControllerIntegrationTest {

    private static final String ACKNOWLEDGE_URL = "/api/alerts/{id}/acknowledge";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AlertRepository alertRepository;

    private Alert alert;

    @BeforeEach
    void createAlert() {
        alert = alertRepository.save(new Alert("TEST-" + UUID.randomUUID(), 1300.0, 1200.0,
                "Alerta de prueba", LocalDateTime.now()));
    }

    @AfterEach
    void deleteAlert() {
        alertRepository.deleteById(alert.getId());
    }

    @Test
    void acknowledgeWithValidKeyPersistsStateAndIsIdempotent() throws Exception {
        String deviceAlerts = "/api/alerts/device/{deviceId}";
        mockMvc.perform(get(deviceAlerts, alert.getDeviceId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].acknowledged").value(false));

        mockMvc.perform(patch(ACKNOWLEDGE_URL, alert.getId()).header(API_KEY_HEADER, TEST_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acknowledged").value(true));
        mockMvc.perform(patch(ACKNOWLEDGE_URL, alert.getId()).header(API_KEY_HEADER, TEST_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acknowledged").value(true));

        mockMvc.perform(get(deviceAlerts, alert.getDeviceId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].acknowledged").value(true));
    }

    @Test
    void acknowledgeWithMissingOrInvalidKeyLeavesAlertPending() throws Exception {
        mockMvc.perform(patch(ACKNOWLEDGE_URL, alert.getId()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch(ACKNOWLEDGE_URL, alert.getId()).header(API_KEY_HEADER, "incorrect-key"))
                .andExpect(status().isUnauthorized());

        assertThat(alertRepository.findById(alert.getId()).orElseThrow().isAcknowledged()).isFalse();
    }

    @Test
    void acknowledgeUnknownAlertReturnsNotFound() throws Exception {
        mockMvc.perform(patch(ACKNOWLEDGE_URL, -1).header(API_KEY_HEADER, TEST_API_KEY))
                .andExpect(status().isNotFound());
    }
}
