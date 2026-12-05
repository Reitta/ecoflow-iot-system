package ecoflow_backend.controller;

import ecoflow_backend.model.Device;
import ecoflow_backend.model.Metric;
import ecoflow_backend.repository.DeviceRepository;
import ecoflow_backend.repository.MetricRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"ecoflow.tariff.kwh-pen=0.65", "ecoflow.tariff.excess-kvah-pen=0.65"})
@AutoConfigureMockMvc
@Transactional
class CostControllerIntegrationTest {
    private static final String URL = "/api/costs/summary";

    @Autowired private MockMvc mockMvc;
    @Autowired private DeviceRepository devices;
    @Autowired private MetricRepository metrics;

    @Test
    void publicSummaryUsesStoredMetricsAndSupportsBothFilters() throws Exception {
        String sector = UUID.randomUUID().toString();
        String device = "A-" + sector;
        String other = "B-" + sector;
        devices.saveAll(List.of(new Device(device, "Motor", sector, true),
                new Device(other, "Bomba", "Otro-" + sector, true)));
        LocalDateTime start = LocalDateTime.of(2026, 1, 1, 0, 0);
        metrics.saveAll(List.of(
                new Metric(null, device, 250, 4, 800, 0.80, start.plusHours(1)),
                new Metric(null, device, 250, 4, 800, 0.80, start),
                new Metric(null, other, 250, 4, 900, 0.90, start),
                new Metric(null, other, 250, 4, 900, 0.90, start.plusHours(1))));

        mockMvc.perform(get(URL).param("sector", sector))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metricCount").value(2))
                .andExpect(jsonPath("$.hasIntervals").value(true))
                .andExpect(jsonPath("$.totalKwh").value(0.8))
                .andExpect(jsonPath("$.baseCostPen").value(0.52))
                .andExpect(jsonPath("$.lowPowerFactorPenaltyPen").value(0.10))
                .andExpect(jsonPath("$.potentialSavingsPen").value(0.10));

        mockMvc.perform(get(URL).param("deviceId", other))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalKwh").value(0.9))
                .andExpect(jsonPath("$.potentialSavingsPen").value(0));

        mockMvc.perform(get(URL).param("deviceId", other).param("sector", sector))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasIntervals").value(false))
                .andExpect(jsonPath("$.metricCount").value(0));
    }
}
