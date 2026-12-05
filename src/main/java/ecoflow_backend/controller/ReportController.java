package ecoflow_backend.controller;

import ecoflow_backend.dto.MetricHistoryFilter;
import ecoflow_backend.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @Operation(summary = "Descargar las mediciones filtradas como CSV")
    @GetMapping(value = "/api/reports/export.csv", produces = "text/csv")
    public ResponseEntity<String> exportCsv(@ModelAttribute MetricHistoryFilter filter) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("ecoflow-metricas.csv").build().toString())
                .body(reportService.exportCsv(filter));
    }
}
