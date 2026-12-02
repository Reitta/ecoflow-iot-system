package ecoflow_backend.controller;

import ecoflow_backend.model.Alert;
import ecoflow_backend.service.MetricService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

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

    @Operation(summary = "Alertas por dispositivo", description = "Retorna incidentes de sobrecarga para un sensor específico ordenados del más reciente al más antiguo.")
    @GetMapping("/device/{deviceId}")
    public ResponseEntity<List<Alert>> getAlertsByDevice(@PathVariable String deviceId) {
        return ResponseEntity.ok(metricService.getAlertsByDevice(deviceId));
    }
}