package ecoflow_backend.service;

import ecoflow_backend.dto.DeviceSummaryDTO;
import ecoflow_backend.dto.MetricChartsDTO;
import ecoflow_backend.dto.MetricHistoryFilter;
import ecoflow_backend.dto.MetricHistoryReading;
import ecoflow_backend.model.Alert;
import ecoflow_backend.model.Metric;
import ecoflow_backend.repository.AlertRepository;
import ecoflow_backend.repository.MetricRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.DoubleSummaryStatistics;
import java.util.List;
import java.util.Locale;

@Service
public class MetricService {

    private static final double LOW_POWER_FACTOR_THRESHOLD = 0.9;
    private static final int CHART_READING_LIMIT = 12;

    private final MetricRepository metricRepository;
    private final AlertRepository alertRepository;
    private final AuditService auditService;

    @Value("${ecoflow.energy.default-cost-per-kwh:0.85}")
    private double defaultCostPerKwh;

    @Value("${ecoflow.alerts.power-threshold-watts:1200.0}")
    private double powerThresholdWatts;

    public MetricService(MetricRepository metricRepository, AlertRepository alertRepository, AuditService auditService) {
        this.metricRepository = metricRepository;
        this.alertRepository = alertRepository;
        this.auditService = auditService;
    }

    @Transactional
    public Metric registerMetric(String deviceId, double voltage, double current) {
        return registerMetric(deviceId, voltage, current, null, null);
    }

    @Transactional
    public Metric registerMetric(String deviceId, double voltage, double current,
                                 Double activePower, Double powerFactor) {
        double apparentPower = voltage * current;
        if (!Double.isFinite(apparentPower) || apparentPower <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La potencia aparente debe ser finita y mayor a 0");
        }
        if (activePower != null && (!Double.isFinite(activePower) || activePower < 0 || activePower > apparentPower)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La potencia activa debe estar entre 0 y la potencia aparente");
        }
        if (powerFactor != null && (!Double.isFinite(powerFactor) || powerFactor < 0 || powerFactor > 1)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El factor de potencia debe estar entre 0 y 1");
        }

        double power;
        if (activePower != null) {
            power = activePower;
            powerFactor = activePower / apparentPower;
        } else if (powerFactor != null) {
            power = apparentPower * powerFactor;
        } else {
            power = Math.round(apparentPower * 100.0) / 100.0;
        }

        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
        Metric metric = new Metric(deviceId, voltage, current, power, now);
        metric.setPowerFactor(powerFactor);
        Metric saved = metricRepository.save(metric);

        if (power > powerThresholdWatts) {
            String message = String.format("ALERTA: Sobrecarga detectada en %s con %.2f W (Umbral: %.2f W)",
                    deviceId, power, powerThresholdWatts);
            saveAlert(new Alert(deviceId, power, powerThresholdWatts, message, now));
        }

        if (powerFactor != null && powerFactor < LOW_POWER_FACTOR_THRESHOLD) {
            String message = String.format(Locale.ROOT,
                    "ALERTA: Bajo factor de potencia en %s (%s, umbral: %.2f)",
                    deviceId, powerFactor, LOW_POWER_FACTOR_THRESHOLD);
            double equivalentThresholdWatts = apparentPower * LOW_POWER_FACTOR_THRESHOLD;
            saveAlert(new Alert(deviceId, power, equivalentThresholdWatts, message, now));
        }

        return saved;
    }

    private void saveAlert(Alert alert) {
        auditService.append(alertRepository.save(alert));
    }

    public List<Alert> getAlertsByDevice(String deviceId) {
        return alertRepository.findByDeviceIdOrderByTimestampDesc(deviceId);
    }

    public List<Alert> getAllAlerts() {
        return alertRepository.findAll();
    }

    @Transactional
    public Alert acknowledgeAlert(Long id) {
        Alert alert = alertRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Alerta no encontrada"));
        alert.setAcknowledged(true);
        return alert;
    }

    public List<Metric> getAllMetrics() {
        return metricRepository.findAll();
    }

    public List<MetricHistoryReading> getHistory(MetricHistoryFilter filter) {
        if (filter.from() != null && filter.to() != null && filter.from().isAfter(filter.to())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Desde debe ser anterior o igual a Hasta");
        }
        return metricRepository.findHistory(
                StringUtils.hasText(filter.deviceId()) ? filter.deviceId() : null,
                StringUtils.hasText(filter.sector()) ? filter.sector() : null,
                filter.from(), filter.to(), powerThresholdWatts, LOW_POWER_FACTOR_THRESHOLD);
    }

    @Transactional(readOnly = true)
    public MetricChartsDTO getCharts(String deviceId, String sector) {
        var readings = metricRepository.findRecentChartReadings(deviceId, sector, Limit.of(CHART_READING_LIMIT));
        return new MetricChartsDTO(readings.reversed(), metricRepository.findChartPowerBySector(deviceId, sector));
    }

    public List<Metric> getMetricsByDevice(String deviceId, LocalDateTime start, LocalDateTime end) {
        if (start != null && end != null) {
            return metricRepository.findByDeviceIdAndTimestampBetweenOrderByTimestampAsc(deviceId, start, end);
        }
        return metricRepository.findByDeviceIdOrderByTimestampAsc(deviceId);
    }

    public DeviceSummaryDTO getDeviceSummary(String deviceId, LocalDateTime start, LocalDateTime end, Double customTariff) {
        List<Metric> metrics;
        if (start != null && end != null) {
            metrics = metricRepository.findByDeviceIdAndTimestampBetweenOrderByTimestampAsc(deviceId, start, end);
        } else {
            metrics = metricRepository.findByDeviceIdOrderByTimestampAsc(deviceId);
        }

        double activeTariff = (customTariff != null && customTariff > 0) ? customTariff : defaultCostPerKwh;

        if (metrics.isEmpty()) {
            return new DeviceSummaryDTO(deviceId, 0, 0.0, 0.0, 0.0, 0.0, 0.0, activeTariff, 0.0);
        }

        DoubleSummaryStatistics stats = metrics.stream()
                .mapToDouble(Metric::getPower)
                .summaryStatistics();

        double totalWattHours = 0.0;
        double totalHours = 0.0;

        for (int i = 0; i < metrics.size() - 1; i++) {
            Metric m1 = metrics.get(i);
            Metric m2 = metrics.get(i + 1);

            long secondsBetween = Duration.between(m1.getTimestamp(), m2.getTimestamp()).getSeconds();
            double hours = secondsBetween / 3600.0;

            double avgPower = (m1.getPower() + m2.getPower()) / 2.0;
            totalWattHours += avgPower * hours;
            totalHours += hours;
        }

        double totalKwh = totalWattHours / 1000.0;
        double estimatedCost = totalKwh * activeTariff;

        return new DeviceSummaryDTO(
                deviceId,
                stats.getCount(),
                Math.round(stats.getAverage() * 100.0) / 100.0,
                stats.getMax(),
                stats.getMin(),
                Math.round(totalKwh * 10000.0) / 10000.0,
                Math.round(totalHours * 10000.0) / 10000.0,
                activeTariff,
                Math.round(estimatedCost * 100.0) / 100.0
        );
    }
}
