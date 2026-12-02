package ecoflow_backend.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "metrics")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Metric {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String deviceId;

    @Column(nullable = false)
    private double voltage;

    @Column(nullable = false)
    private double current;

    @Column(nullable = false)
    private double power;

    private Double powerFactor;

    @Column(nullable = false)
    private LocalDateTime timestamp;

    public Metric(Long id, String deviceId, double voltage, double current, double power, LocalDateTime timestamp) {
        this(id, deviceId, voltage, current, power, null, timestamp);
    }

    public double getApparentPower() {
        return voltage * current;
    }

    public Metric(String deviceId, double voltage, double current, double power, LocalDateTime timestamp) {
        this.deviceId = deviceId;
        this.voltage = voltage;
        this.current = current;
        this.power = power;
        this.timestamp = timestamp;
    }
}