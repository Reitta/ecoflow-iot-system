package ecoflow_backend.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class DeviceSummaryDTO {
    private String deviceId;
    private long totalReadings;
    private double averagePowerWatts;
    private double maxPowerWatts;
    private double minPowerWatts;
    private double totalEnergyKwh;
    private double trackingDurationHours;
    private double costPerKwh;
    private double estimatedCostTotal;
}