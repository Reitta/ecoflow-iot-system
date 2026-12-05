package ecoflow_backend.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "alerts")
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "device_id", nullable = false)
    private String deviceId;

    @Column(name = "measured_power", nullable = false)
    private Double measuredPower;

    @Column(name = "threshold_power", nullable = false)
    private Double thresholdPower;

    @Column(name = "message", nullable = false)
    private String message;

    @Column(name = "timestamp", nullable = false)
    private LocalDateTime timestamp;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean acknowledged;

    public Alert(String deviceId, Double measuredPower, Double thresholdPower, String message, LocalDateTime timestamp) {
        this.deviceId = deviceId;
        this.measuredPower = measuredPower;
        this.thresholdPower = thresholdPower;
        this.message = message;
        this.timestamp = timestamp;
    }
}
