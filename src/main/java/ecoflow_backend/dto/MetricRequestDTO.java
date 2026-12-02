package ecoflow_backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MetricRequestDTO {

    @NotBlank(message = "El identificador del dispositivo es obligatorio")
    private String deviceId;

    @NotNull(message = "El voltaje es obligatorio")
    @Positive(message = "El voltaje debe ser mayor a 0")
    private Double voltage;

    @NotNull(message = "La corriente es obligatoria")
    @Positive(message = "La corriente debe ser mayor a 0")
    private Double current;

    private Double activePower;

    private Double powerFactor;

    public MetricRequestDTO(String deviceId, Double voltage, Double current) {
        this(deviceId, voltage, current, null, null);
    }
}