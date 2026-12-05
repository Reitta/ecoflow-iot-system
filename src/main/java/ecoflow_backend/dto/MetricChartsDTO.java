package ecoflow_backend.dto;

import java.time.LocalDateTime;
import java.util.List;

public record MetricChartsDTO(List<Reading> loadSeries, List<SectorPower> sectorDistribution) {
    public record Reading(LocalDateTime timestamp, String deviceId, double powerKw) {}

    public record SectorPower(String sector, double powerKw) {}
}
