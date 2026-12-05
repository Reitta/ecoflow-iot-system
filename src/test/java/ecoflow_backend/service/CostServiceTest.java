package ecoflow_backend.service;

import ecoflow_backend.model.Metric;
import ecoflow_backend.repository.MetricRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CostServiceTest {
    private static final LocalDateTime START = LocalDateTime.of(2026, 1, 1, 0, 0);
    private final MetricRepository repository = mock(MetricRepository.class);
    private final CostService service = new CostService(repository, new BigDecimal("0.65"), new BigDecimal("0.80"));

    @Test
    void integratesEachDeviceAndChargesOnlyReadingsBelowThreshold() {
        when(repository.findForCostSummary(null, null)).thenReturn(List.of(
                reading("A", 0, 800, 0.80), reading("A", 2, 900, 0.90),
                reading("B", 0, 950, 0.95), reading("B", 2, 1000, null),
                reading("C", 1, 700, 0.70)));

        var summary = service.summarize(null, null);

        assertThat(summary.metricCount()).isEqualTo(5);
        assertThat(summary.hasIntervals()).isTrue();
        assertThat(summary.totalKwh()).isCloseTo(3.65, within(1e-10));
        assertThat(summary.baseCostPen()).isEqualByComparingTo("2.37");
        assertThat(summary.lowPowerFactorPenaltyPen()).isEqualByComparingTo("0.13");
        assertThat(summary.potentialSavingsPen()).isEqualByComparingTo("0.13");
    }

    @Test
    void returnsZeroWhenThereAreNoReadingsOrNoElapsedTime() {
        when(repository.findForCostSummary("A", null)).thenReturn(List.of(
                reading("A", 0, 800, 0.80), reading("A", 0, 800, 0.80)));
        when(repository.findForCostSummary("B", null)).thenReturn(List.of());

        assertThat(service.summarize("A", null).hasIntervals()).isFalse();
        var summary = service.summarize("B", null);
        assertThat(summary.metricCount()).isZero();
        assertThat(summary.hasIntervals()).isFalse();
        assertThat(summary.totalKwh()).isZero();
        assertThat(summary.baseCostPen()).isEqualByComparingTo("0");
        assertThat(summary.lowPowerFactorPenaltyPen()).isEqualByComparingTo("0");
        assertThat(summary.potentialSavingsPen()).isEqualByComparingTo("0");
    }

    private static Metric reading(String device, int hour, double watts, Double factor) {
        return new Metric(null, device, 250, 4, watts, factor, START.plusHours(hour));
    }
}
