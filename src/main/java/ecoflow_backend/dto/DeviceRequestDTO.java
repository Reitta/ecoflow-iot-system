package ecoflow_backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeviceRequestDTO(
        @NotBlank @Size(max = 255) String deviceId,
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 255) String sector,
        Boolean active
) {}
