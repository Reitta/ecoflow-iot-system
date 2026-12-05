# Simulador IoT de EcoFlow

## Python

1. Inicia el backend con su base de datos configurada según el [README del proyecto](../README.md). En Windows puedes usar `.\mvnw.cmd spring-boot:run`.
2. Desde la raíz del proyecto, ejecuta uno de estos comandos con Python 3.

   ```text
   python iot-simulator/simulator.py
   python iot-simulator/simulator.py --anomaly
   python iot-simulator/simulator.py --anomaly overload
   ```

   El modo normal genera un factor de potencia de 0.95 a 0.98. `--anomaly` envía un factor de 0.80 y `--anomaly overload` supera los 1200 W con el umbral de fábrica. El modo elegido se aplica a todas las lecturas. Usa `--device-id` para cambiar el identificador `SIM-01`.
3. Abre el [dashboard](http://localhost:8080/) y consulta las alertas durante una ejecución con anomalías. El simulador envía una lectura cada tres segundos y muestra el resultado HTTP. Deténlo con Ctrl+C.

La clave debe coincidir con la del backend. Puedes usar `--api-key`, la variable de entorno `METRICS_API_KEY` o el valor predeterminado `local-dev-key`, en ese orden de precedencia.

## ESP32

Abre `esp32_ecoflow.ino` con el soporte de placas ESP32 instalado. Si Arduino IDE solicita una carpeta con el nombre del sketch, guarda una copia en `esp32_ecoflow/esp32_ecoflow.ino`. Configura el SSID, la contraseña, la clave de ingesta y la IP local del equipo que ejecuta el backend. Conecta el ESP32 a la misma red, carga el sketch y abre el monitor serie a 115200 baudios.

Ambos clientes envían `deviceId`, `voltage` (V RMS), `current` (A RMS), `activePower` (W) y `powerFactor` como JSON a `POST /api/metrics`, con la clave en la cabecera `X-API-Key`.
