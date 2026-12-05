package ecoflow_backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "devices")
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class Device {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String deviceId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String sector;

    @Column(nullable = false)
    private boolean active;

    public Device(String deviceId, String name, String sector, boolean active) {
        this.deviceId = deviceId;
        this.name = name;
        this.sector = sector;
        this.active = active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
