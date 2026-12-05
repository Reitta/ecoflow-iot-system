package ecoflow_backend.service;

import ecoflow_backend.dto.MetricHistoryFilter;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;

@Service
public class ReportService {

    private final MetricService metricService;

    public ReportService(MetricService metricService) {
        this.metricService = metricService;
    }

    public String exportCsv(MetricHistoryFilter filter) {
        StringBuilder csv = new StringBuilder(
                "fecha,dispositivo,sector,voltaje,corriente,potencia_w,factor_potencia,estado\r\n");
        for (var reading : metricService.getHistory(filter)) {
            csv.append(DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(reading.timestamp())).append(',')
                    .append(csvCell(reading.deviceId())).append(',')
                    .append(csvCell(reading.sector())).append(',')
                    .append(reading.voltage()).append(',')
                    .append(reading.current()).append(',')
                    .append(reading.power()).append(',');
            if (reading.powerFactor() != null) {
                csv.append(reading.powerFactor());
            }
            csv.append(',').append(csvCell(reading.status())).append("\r\n");
        }
        return csv.toString();
    }

    private static String csvCell(String value) {
        String trimmed = value.stripLeading();
        // Impide que una hoja de cálculo ejecute fórmulas incluidas en campos de texto.
        if ((!value.isEmpty() && "\t\r\n".indexOf(value.charAt(0)) >= 0)
                || (!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0)) {
            value = "'" + value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
