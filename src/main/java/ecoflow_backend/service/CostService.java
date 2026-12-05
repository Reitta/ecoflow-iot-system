package ecoflow_backend.service;

import ecoflow_backend.dto.CostSummaryDTO;
import ecoflow_backend.model.Metric;
import ecoflow_backend.repository.MetricRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.List;

@Service
public class CostService {
    private static final double LOW_POWER_FACTOR = 0.90;
    private static final double CORRECTED_POWER_FACTOR = 0.95;

    private final MetricRepository metricRepository;
    private final BigDecimal tariffKwhPen;
    private final BigDecimal excessKvahPen;

    public CostService(MetricRepository metricRepository,
                       @Value("${ecoflow.tariff.kwh-pen}") BigDecimal tariffKwhPen,
                       @Value("${ecoflow.tariff.excess-kvah-pen}") BigDecimal excessKvahPen) {
        if (tariffKwhPen.signum() < 0 || excessKvahPen.signum() < 0) {
            throw new IllegalArgumentException("Las tarifas de costos deben ser no negativas");
        }
        this.metricRepository = metricRepository;
        this.tariffKwhPen = tariffKwhPen;
        this.excessKvahPen = excessKvahPen;
    }

    @Transactional(readOnly = true)
    public CostSummaryDTO summarize(String deviceId, String sector) {
        List<Metric> metrics = metricRepository.findForCostSummary(deviceId, sector);
        double totalKwh = 0;
        double excessKvah = 0;
        boolean hasIntervals = false;

        for (int i = 1; i < metrics.size(); i++) {
            Metric previous = metrics.get(i - 1);
            Metric current = metrics.get(i);
            if (!previous.getDeviceId().equals(current.getDeviceId())) {
                continue;
            }
            Duration elapsed = Duration.between(previous.getTimestamp(), current.getTimestamp());
            if (elapsed.isZero()) {
                continue;
            }
            double hours = (elapsed.getSeconds() + elapsed.getNano() / 1_000_000_000.0) / 3600.0;
            hasIntervals = true;
            totalKwh += (previous.getPower() + current.getPower()) / 2000 * hours;
            excessKvah += (excessVa(previous) + excessVa(current)) / 2000 * hours;
        }

        BigDecimal baseCost = price(totalKwh, tariffKwhPen);
        BigDecimal penalty = price(excessKvah, excessKvahPen);
        // A 0.95 desaparece el recargo y el consumo activo se mantiene.
        return new CostSummaryDTO(metrics.size(), hasIntervals, totalKwh, tariffKwhPen, baseCost, penalty, penalty);
    }

    private static double excessVa(Metric metric) {
        Double factor = metric.getPowerFactor();
        if (factor == null || factor >= LOW_POWER_FACTOR) {
            return 0;
        }
        return Math.max(0, metric.getApparentPower() - metric.getPower() / CORRECTED_POWER_FACTOR);
    }

    private static BigDecimal price(double energy, BigDecimal tariff) {
        return BigDecimal.valueOf(energy).multiply(tariff).setScale(2, RoundingMode.HALF_UP);
    }
}
