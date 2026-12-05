package ecoflow_backend.controller;

import ecoflow_backend.model.Alert;
import ecoflow_backend.service.MetricService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static ecoflow_backend.config.OpenApiConfig.METRICS_API_KEY_SCHEME;

@Tag(name = "Alertas de Seguridad", description = "Endpoints para monitoreo de anomalías y sobrecargas eléctricas")
@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    private final MetricService metricService;

    public AlertController(MetricService metricService) {
        this.metricService = metricService;
    }

    @Operation(summary = "Listar todas las alertas", description = "Retorna el historial completo de sobrecargas registradas.")
    @GetMapping
    public ResponseEntity<List<Alert>> getAllAlerts() {
        return ResponseEntity.ok(metricService.getAllAlerts());
    }

    @Operation(summary = "Marcar alerta como atendida",
            security = @SecurityRequirement(name = METRICS_API_KEY_SCHEME))
    @PatchMapping("/{id}/acknowledge")
    public ResponseEntity<Alert> acknowledgeAlert(@PathVariable Long id) {
        return ResponseEntity.ok(metricService.acknowledgeAlert(id));
    }

    @Operation(summary = "Alertas por dispositivo", description = "Retorna incidentes de sobrecarga para un sensor específico ordenados del más reciente al más antiguo.")
    @GetMapping("/device/{deviceId}")
    public ResponseEntity<List<Alert>> getAlertsByDevice(@PathVariable String deviceId) {
        return ResponseEntity.ok(metricService.getAlertsByDevice(deviceId));
    }
}
