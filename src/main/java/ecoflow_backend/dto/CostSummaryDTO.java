package ecoflow_backend.dto;

import java.math.BigDecimal;

public record CostSummaryDTO(
        long metricCount,
        boolean hasIntervals,
        double totalKwh,
        BigDecimal tariffKwhPen,
        BigDecimal baseCostPen,
        BigDecimal lowPowerFactorPenaltyPen,
        BigDecimal potentialSavingsPen
) {}
