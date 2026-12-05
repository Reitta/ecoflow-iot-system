package ecoflow_backend.controller;

import ecoflow_backend.model.Device;
import ecoflow_backend.model.Metric;
import ecoflow_backend.repository.DeviceRepository;
import ecoflow_backend.repository.MetricRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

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

    @Autowired
    private MetricRepository metricRepository;

    @Autowired
    private DeviceRepository deviceRepository;

    @Test
    @Transactional
    void getCharts_FiltersBySectorAndDeviceAndSumsLatestPower() throws Exception {
        String sector = "Sector prueba gráficas";
        String deviceId = "CHART-CATALOG-01";
        String otherId = "CHART-CATALOG-02";
        deviceRepository.save(new Device(deviceId, deviceId, sector, true));
        deviceRepository.save(new Device(otherId, otherId, sector, true));
        LocalDateTime start = LocalDateTime.of(2026, 9, 13, 8, 0);
        for (int i = 0; i < 12; i++) {
            metricRepository.save(new Metric(deviceId, 220, 10, 1000, start.plusMinutes(i)));
        }
        metricRepository.save(new Metric(otherId, 220, 10, 1900, start.plusHours(1)));
        metricRepository.save(new Metric(deviceId, 220, 10, 1250, start.plusHours(2)));
        metricRepository.save(new Metric(deviceId, 220, 10, 1500, start.plusHours(2)));

        mockMvc.perform(get("/api/metrics/charts").param("sector", sector))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loadSeries.length()").value(12))
                .andExpect(jsonPath("$.loadSeries[0].timestamp").value("2026-09-13T08:03:00"))
                .andExpect(jsonPath("$.loadSeries[11].powerKw").value(1.5))
                .andExpect(jsonPath("$.sectorDistribution.length()").value(1))
                .andExpect(jsonPath("$.sectorDistribution[0].sector").value(sector))
                .andExpect(jsonPath("$.sectorDistribution[0].powerKw").value(3.4));

        mockMvc.perform(get("/api/metrics/charts").param("sector", sector).param("deviceId", deviceId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loadSeries[11].deviceId").value(deviceId))
                .andExpect(jsonPath("$.sectorDistribution[0].powerKw").value(1.5));

        mockMvc.perform(get("/api/metrics/charts").param("sector", "Sin sector").param("deviceId", deviceId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loadSeries").isEmpty())
                .andExpect(jsonPath("$.sectorDistribution").isEmpty());
    }

    @Test
    @Transactional
    void getCharts_GroupsUncataloguedDeviceUnderSinSector() throws Exception {
        String deviceId = "CHART-UNCATALOGUED";
        metricRepository.save(new Metric(deviceId, 220, 10, 750, LocalDateTime.now()));

        mockMvc.perform(get("/api/metrics/charts").param("deviceId", deviceId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loadSeries.length()").value(1))
                .andExpect(jsonPath("$.loadSeries[0].powerKw").value(0.75))
                .andExpect(jsonPath("$.sectorDistribution[0].sector").value("Sin sector"))
                .andExpect(jsonPath("$.sectorDistribution[0].powerKw").value(0.75));
    }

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
