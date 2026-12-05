package ecoflow_backend.dto;

import java.time.LocalDateTime;

public record MetricHistoryReading(
        LocalDateTime timestamp,
        String deviceId,
        String sector,
        double voltage,
        double current,
        double power,
        Double powerFactor,
        String status
) {}
