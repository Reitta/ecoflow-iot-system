package ecoflow_backend.controller;

import ecoflow_backend.dto.DeviceSummaryDTO;
import ecoflow_backend.dto.MetricChartsDTO;
import ecoflow_backend.dto.MetricHistoryFilter;
import ecoflow_backend.dto.MetricHistoryReading;
import ecoflow_backend.dto.MetricRequestDTO;
import ecoflow_backend.model.Metric;
import ecoflow_backend.service.MetricService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

import static ecoflow_backend.config.OpenApiConfig.METRICS_API_KEY_SCHEME;

@Tag(name = "Métricas de Consumo", description = "Endpoints de telemetría y analítica de energía")
@RestController
@RequestMapping("/api/metrics")
public class MetricController {

    private final MetricService metricService;

    public MetricController(MetricService metricService) {
        this.metricService = metricService;
    }

    @Operation(
            summary = "Registrar nueva medición",
            security = @SecurityRequirement(name = METRICS_API_KEY_SCHEME),
            description = "Recibe voltaje y corriente RMS. Puede recibir potencia activa en W o factor de potencia. Si recibe ambos, la potencia activa medida tiene prioridad."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Medición registrada exitosamente"),
            @ApiResponse(responseCode = "400", description = "Datos de entrada inválidos o incompletos"),
            @ApiResponse(responseCode = "401", description = "API Key ausente o inválida")
    })
    @PostMapping
    public ResponseEntity<Metric> createMetric(@Valid @RequestBody MetricRequestDTO request) {
        Metric saved = metricService.registerMetric(
                request.getDeviceId(),
                request.getVoltage(),
                request.getCurrent(),
                request.getActivePower(),
                request.getPowerFactor()
        );
        return new ResponseEntity<>(saved, HttpStatus.CREATED);
    }

    @Operation(
            summary = "Listar todas las mediciones",
            description = "Retorna el historial completo de lecturas persistidas en la base de datos."
    )
    @ApiResponse(responseCode = "200", description = "Lista recuperada exitosamente")
    @GetMapping
    public ResponseEntity<List<Metric>> getAllMetrics() {
        return ResponseEntity.ok(metricService.getAllMetrics());
    }

    @Operation(summary = "Consultar el histórico de mediciones",
            description = "Filtra por sector, dispositivo y límites inclusivos de fecha/hora local en formato ISO-8601.")
    @GetMapping("/history")
    public List<MetricHistoryReading> getHistory(@ModelAttribute MetricHistoryFilter filter) {
        return metricService.getHistory(filter);
    }

    @Operation(
            summary = "Consultar gráficas del dashboard",
            description = "Devuelve hasta 12 lecturas recientes en kW y la potencia de la última lectura de cada dispositivo, sumada por sector."
    )
    @GetMapping("/charts")
    public MetricChartsDTO getCharts(
            @RequestParam(required = false) String deviceId,
            @RequestParam(required = false) String sector
    ) {
        return metricService.getCharts(deviceId, sector);
    }

    @Operation(
            summary = "Consultar mediciones por dispositivo",
            description = "Obtiene las lecturas ordenadas cronológicamente para un sensor específico, con soporte opcional de rango de fechas."
    )
    @ApiResponse(responseCode = "200", description = "Lecturas del dispositivo recuperadas")
    @GetMapping("/device/{deviceId}")
    public ResponseEntity<List<Metric>> getMetricsByDevice(
            @Parameter(description = "Identificador único del sensor/dispositivo", example = "SENSOR-ATE-01")
            @PathVariable String deviceId,
            @Parameter(description = "Fecha/hora inicial en formato ISO-8601", example = "2026-09-13T23:00:00")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @Parameter(description = "Fecha/hora final en formato ISO-8601", example = "2026-09-14T01:00:00")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end
    ) {
        return ResponseEntity.ok(metricService.getMetricsByDevice(deviceId, start, end));
    }

    @Operation(
            summary = "Obtener balance analítico de consumo y costos",
            description = "Calcula potencia promedio/extremos, integración numérica de energía acumulada (kWh), horas de monitoreo y costo económico estimado."
    )
    @ApiResponse(responseCode = "200", description = "Balance analítico y tarifario calculado exitosamente")
    @GetMapping("/device/{deviceId}/summary")
    public ResponseEntity<DeviceSummaryDTO> getDeviceSummary(
            @Parameter(description = "Identificador único del sensor/dispositivo", example = "SENSOR-ATE-02")
            @PathVariable String deviceId,
            @Parameter(description = "Fecha/hora inicial en formato ISO-8601", example = "2026-09-13T23:00:00")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @Parameter(description = "Fecha/hora final en formato ISO-8601", example = "2026-09-14T03:00:00")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end,
            @Parameter(description = "Tarifa por kWh personalizada. Si se omite, usa la tarifa base configurada (0.85)", example = "0.95")
            @RequestParam(required = false) Double costPerKwh
    ) {
        return ResponseEntity.ok(metricService.getDeviceSummary(deviceId, start, end, costPerKwh));
    }

}
