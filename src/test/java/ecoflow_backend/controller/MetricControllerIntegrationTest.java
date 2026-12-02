package ecoflow_backend.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static ecoflow_backend.config.SecurityConfig.API_KEY_HEADER;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "ecoflow.metrics.api-key=" + MetricControllerIntegrationTest.TEST_API_KEY)
@AutoConfigureMockMvc
class MetricControllerIntegrationTest {

    static final String TEST_API_KEY = "metrics-integration-test-key";

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("POST /api/metrics con datos válidos retorna 201 Created y potencia calculada")
    void createMetric_ValidData_Returns201() throws Exception {
        String validJson = """
            {
                "deviceId": "TEST-INT-01",
                "voltage": 220.0,
                "current": 5.0
            }
        """;

        mockMvc.perform(post("/api/metrics")
                        .header(API_KEY_HEADER, TEST_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.deviceId", is("TEST-INT-01")))
                .andExpect(jsonPath("$.power", is(1100.0)));
    }

    @Test
    @DisplayName("POST /api/metrics con datos inválidos es interceptado con 400 Bad Request")
    void createMetric_InvalidData_Returns400() throws Exception {
        String invalidJson = """
            {
                "deviceId": "",
                "voltage": -220.0,
                "current": 0.0
            }
        """;

        mockMvc.perform(post("/api/metrics")
                        .header(API_KEY_HEADER, TEST_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.error", is("Validation Failed")))
                .andExpect(jsonPath("$.errors.deviceId").exists())
                .andExpect(jsonPath("$.errors.voltage").exists())
                .andExpect(jsonPath("$.errors.current").exists());
    }

    @Test
    @DisplayName("POST /api/metrics sin API Key responde 401 Unauthorized")
    void createMetric_MissingApiKey_Returns401() throws Exception {
        mockMvc.perform(post("/api/metrics"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /api/metrics con API Key incorrecta responde 401 Unauthorized")
    void createMetric_InvalidApiKey_Returns401() throws Exception {
        mockMvc.perform(post("/api/metrics").header(API_KEY_HEADER, "incorrect-key"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/metrics responde 200 OK")
    void getAllMetrics_Returns200() throws Exception {
        mockMvc.perform(get("/api/metrics"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON));
    }
}