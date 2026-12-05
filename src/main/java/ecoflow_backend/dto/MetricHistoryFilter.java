package ecoflow_backend.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

public record MetricHistoryFilter(
        String sector,
        String deviceId,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to
) {}
