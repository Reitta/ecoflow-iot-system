package ecoflow_backend.dto;

import jakarta.validation.constraints.NotNull;

public record DeviceStatusDTO(@NotNull Boolean active) {}
