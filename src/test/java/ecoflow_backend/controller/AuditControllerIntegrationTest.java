package ecoflow_backend.controller;

import ecoflow_backend.dto.AuditChainDTO.Block;
import ecoflow_backend.service.AuditService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static ecoflow_backend.config.SecurityConfig.API_KEY_HEADER;
import static ecoflow_backend.controller.MetricControllerIntegrationTest.TEST_API_KEY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "ecoflow.metrics.api-key=" + TEST_API_KEY)
@AutoConfigureMockMvc
@Transactional
class AuditControllerIntegrationTest {

    private static final String AUDIT_URL = "/api/audit/chain";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuditService auditService;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    @Test
    void chainsBothAlertsFromAMetricAndVerifiesThemWithoutAnApiKey() throws Exception {
        var existing = auditService.readChain().blocks();
        int firstIndex = existing.size();
        String expectedPreviousHash = existing.isEmpty() ? "0".repeat(64) : existing.getLast().blockHash();

        postMetric(5, 0.9);
        mockMvc.perform(get(AUDIT_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blocks.length()").value(firstIndex));

        postMetric(10, 0.8);
        reloadFromDatabase();
        var chain = auditService.readChain();
        assertThat(chain.blocks()).hasSize(firstIndex + 2);
        Block overload = chain.blocks().get(firstIndex);
        Block lowPowerFactor = chain.blocks().getLast();
        assertThat(overload.detail()).contains("Sobrecarga");
        assertThat(overload.previousHash()).isEqualTo(expectedPreviousHash);
        assertThat(overload.blockHash()).matches("[0-9a-f]{64}");
        assertThat(lowPowerFactor.detail()).contains("Bajo factor de potencia");
        assertThat(lowPowerFactor.alertId()).isNotEqualTo(overload.alertId());
        assertThat(lowPowerFactor.previousHash()).isEqualTo(overload.blockHash());
        assertThat(lowPowerFactor.blockHash()).isNotEqualTo(overload.blockHash());

        mockMvc.perform(patch("/api/alerts/{id}/acknowledge", overload.alertId())
                        .header(API_KEY_HEADER, TEST_API_KEY))
                .andExpect(status().isOk());
        reloadFromDatabase();

        mockMvc.perform(get(AUDIT_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.blocks[%d].blockIndex", firstIndex).value(firstIndex))
                .andExpect(jsonPath("$.blocks[%d].deviceId", firstIndex).value("AUDIT-TEST"))
                .andExpect(jsonPath("$.blocks[%d].blockHash", firstIndex).value(overload.blockHash()))
                .andExpect(jsonPath("$.blocks[%d].previousHash", firstIndex + 1).value(overload.blockHash()));
    }

    @Test
    void detectsAlteredAlertDetailsBrokenLinksAndDeletionOfTheLastBlock() throws Exception {
        postMetric(10, 0.8);
        reloadFromDatabase();
        var chain = auditService.readChain();
        assertThat(chain.valid()).isTrue();
        Block last = chain.blocks().getLast();

        jdbc.update("update alerts set message = ? where id = ?", "Detalle alterado", last.alertId());
        assertChainInvalid();
        jdbc.update("update alerts set message = ? where id = ?", last.detail(), last.alertId());

        jdbc.update("update audit_blocks set previous_hash = ? where block_index = ?",
                "0".repeat(64), last.blockIndex());
        assertChainInvalid();
        jdbc.update("update audit_blocks set previous_hash = ? where block_index = ?",
                last.previousHash(), last.blockIndex());

        jdbc.update("delete from audit_blocks where block_index = ?", last.blockIndex());
        assertChainInvalid();
    }

    private void postMetric(int current, double factor) throws Exception {
        mockMvc.perform(post("/api/metrics")
                        .header(API_KEY_HEADER, TEST_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"deviceId":"AUDIT-TEST","voltage":220,"current":%d,"powerFactor":%s}
                                """.formatted(current, factor)))
                .andExpect(status().isCreated());
    }

    private void reloadFromDatabase() {
        entityManager.flush();
        entityManager.clear();
    }

    private void assertChainInvalid() throws Exception {
        reloadFromDatabase();
        mockMvc.perform(get(AUDIT_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false));
    }
}
