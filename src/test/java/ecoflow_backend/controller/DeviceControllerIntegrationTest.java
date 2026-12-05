package ecoflow_backend.controller;

import ecoflow_backend.model.Device;
import ecoflow_backend.repository.DeviceRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static ecoflow_backend.config.SecurityConfig.API_KEY_HEADER;
import static ecoflow_backend.controller.MetricControllerIntegrationTest.TEST_API_KEY;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "ecoflow.metrics.api-key=" + TEST_API_KEY)
@AutoConfigureMockMvc
@Transactional
class DeviceControllerIntegrationTest {

    private static final String DEVICE_JSON = """
            {"deviceId":"TEST-CATALOG-01","name":"Medidor","sector":"Planta A"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DeviceRepository repository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void registersDeviceAndListsItWithoutApiKey() throws Exception {
        mockMvc.perform(post("/api/devices").header(API_KEY_HEADER, TEST_API_KEY)
                        .contentType(APPLICATION_JSON).content(DEVICE_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.deviceId").value("TEST-CATALOG-01"))
                .andExpect(jsonPath("$.name").value("Medidor"))
                .andExpect(jsonPath("$.sector").value("Planta A"))
                .andExpect(jsonPath("$.active").value(true));

        mockMvc.perform(get("/api/devices"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].deviceId", hasItem("TEST-CATALOG-01")));
    }

    @Test
    void updatesStatusAndPersistsIt() throws Exception {
        long id = repository.saveAndFlush(new Device("TEST-STATUS-01", "Medidor", "Planta B", true)).getId();

        mockMvc.perform(patch("/api/devices/{id}/status", id).header(API_KEY_HEADER, TEST_API_KEY)
                        .contentType(APPLICATION_JSON).content("""
                                {"active":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        entityManager.flush();
        entityManager.clear();
        mockMvc.perform(get("/api/devices"))
                .andExpect(jsonPath("$[?(@.deviceId == 'TEST-STATUS-01')].active", hasItem(false)));
    }

    @Test
    void requiresValidApiKeyForBothWrites() throws Exception {
        for (var request : List.of(
                post("/api/devices"), patch("/api/devices/1/status")
        )) {
            mockMvc.perform(request).andExpect(status().isUnauthorized());
            mockMvc.perform(request.header(API_KEY_HEADER, "invalid")).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void rejectsDuplicateDeviceId() throws Exception {
        repository.saveAndFlush(new Device("TEST-CATALOG-01", "Medidor original", "Planta B", true));

        mockMvc.perform(post("/api/devices").header(API_KEY_HEADER, TEST_API_KEY)
                        .contentType(APPLICATION_JSON).content(DEVICE_JSON))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectsInvalidRequestBodies() throws Exception {
        mockMvc.perform(post("/api/devices").header(API_KEY_HEADER, TEST_API_KEY)
                        .contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.deviceId").exists())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.sector").exists());

        mockMvc.perform(patch("/api/devices/1/status").header(API_KEY_HEADER, TEST_API_KEY)
                        .contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.active").exists());
    }

    @Test
    void returns404WhenUpdatingUnknownDevice() throws Exception {
        mockMvc.perform(patch("/api/devices/{id}/status", Long.MAX_VALUE).header(API_KEY_HEADER, TEST_API_KEY)
                        .contentType(APPLICATION_JSON).content("""
                                {"active":false}
                                """))
                .andExpect(status().isNotFound());
    }
}
