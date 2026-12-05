package ecoflow_backend.service;

import ecoflow_backend.model.Alert;
import ecoflow_backend.model.Metric;
import ecoflow_backend.repository.AlertRepository;
import ecoflow_backend.repository.MetricRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;


import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MetricServiceTest {

    @Mock
    private MetricRepository metricRepository;

    @Mock
    private AlertRepository alertRepository;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private MetricService metricService;

    @BeforeEach
    void setUp() {
        // Asignar los valores inyectados por @Value en el entorno de prueba
        ReflectionTestUtils.setField(metricService, "defaultCostPerKwh", 0.85);
        ReflectionTestUtils.setField(metricService, "powerThresholdWatts", 1200.0);
    }

    @Test
    @DisplayName("Debe calcular la potencia correctamente y persistir la métrica sin alerta cuando no supera el umbral")
    void registerMetric_NormalPower_SavesMetricWithoutAlert() {
        when(metricRepository.save(any(Metric.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Metric result = metricService.registerMetric("SENSOR-TEST-01", 220.0, 4.0);

        assertNotNull(result);
        assertEquals("SENSOR-TEST-01", result.getDeviceId());
        assertEquals(880.0, result.getPower(), 0.01);
        verify(metricRepository, times(1)).save(any(Metric.class));
        verify(alertRepository, never()).save(any(Alert.class));
    }

    @Test
    @DisplayName("Debe generar y persistir una alerta cuando la potencia calculada supera los 1200 W")
    void registerMetric_PowerExceedsThreshold_CreatesAlert() {
        when(metricRepository.save(any(Metric.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(alertRepository.save(any(Alert.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Metric result = metricService.registerMetric("SENSOR-TEST-02", 220.0, 6.5);

        // 220.0 * 6.5 = 1430.0 W (> 1200.0 W)
        assertEquals(1430.0, result.getPower(), 0.01);

        ArgumentCaptor<Alert> alertCaptor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepository, times(1)).save(alertCaptor.capture());

        Alert capturedAlert = alertCaptor.getValue();
        verify(auditService).append(capturedAlert);
        assertEquals("SENSOR-TEST-02", capturedAlert.getDeviceId());
        assertEquals(1430.0, capturedAlert.getMeasuredPower(), 0.01);
        assertEquals(1200.0, capturedAlert.getThresholdPower(), 0.01);
        assertTrue(capturedAlert.getMessage().contains("ALERTA: Sobrecarga"));
    }

    @Test
    void registerMetric_ActivePowerBelowThreshold_CreatesLowPowerFactorAlert() {
        when(metricRepository.save(any(Metric.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(alertRepository.save(any(Alert.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Metric result = metricService.registerMetric("SENSOR-TEST-03", 200.0, 5.0, 890.0, null);

        assertEquals(1000.0, result.getApparentPower(), 0.01);
        assertEquals(890.0, result.getPower(), 0.01);
        assertEquals(0.89, result.getPowerFactor(), 0.00001);
        ArgumentCaptor<Alert> alertCaptor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepository).save(alertCaptor.capture());
        verify(auditService).append(alertCaptor.getValue());
        assertTrue(alertCaptor.getValue().getMessage().contains("ALERTA: Bajo factor de potencia"));
    }

    @Test
    void registerMetric_PowerFactorAtThreshold_DoesNotCreateAlert() {
        when(metricRepository.save(any(Metric.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Metric result = metricService.registerMetric("SENSOR-TEST-04", 200.0, 5.0, null, 0.90);

        assertEquals(900.0, result.getPower(), 0.01);
        assertEquals(0.90, result.getPowerFactor(), 0.00001);
        verify(alertRepository, never()).save(any(Alert.class));
    }

    @Test
    void registerMetric_PowerFactorAboveThreshold_DoesNotCreateAlert() {
        when(metricRepository.save(any(Metric.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Metric result = metricService.registerMetric("SENSOR-TEST-05", 200.0, 5.0, null, 0.91);

        assertEquals(910.0, result.getPower(), 0.01);
        assertEquals(0.91, result.getPowerFactor(), 0.00001);
        verify(alertRepository, never()).save(any(Alert.class));
    }

    @Test
    void getDeviceSummary_UsesActivePowerToCalculateEnergyKwh() {
        String deviceId = "SENSOR-TEST-06";
        LocalDateTime start = LocalDateTime.of(2026, 1, 1, 10, 0);
        when(metricRepository.save(any(Metric.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Metric first = metricService.registerMetric(deviceId, 200.0, 5.0, 900.0, null);
        Metric second = metricService.registerMetric(deviceId, 200.0, 5.0, 1000.0, null);
        first.setTimestamp(start);
        second.setTimestamp(start.plusMinutes(30));
        when(metricRepository.findByDeviceIdOrderByTimestampAsc(deviceId)).thenReturn(List.of(first, second));

        assertEquals(0.475, metricService.getDeviceSummary(deviceId, null, null, null).getTotalEnergyKwh(), 0.00001);
    }
}
