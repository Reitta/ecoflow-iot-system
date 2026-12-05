# EcoFlow | Guion de demostración de dos minutos

## Preparación

Inicia EcoFlow con una de las opciones del [README](README.md#ejecución-local). Abre una terminal en la raíz del repositorio y deja listas dos pestañas, el [dashboard](http://localhost:8080/) y la [cadena de auditoría](http://localhost:8080/api/audit/chain). Los comandos usan `local-dev-key` por defecto. Si configuraste otra clave, pásala con `--api-key` o expórtala como `METRICS_API_KEY` en la terminal del simulador.

## Guion

| Tiempo | Acción | Qué mostrar |
| --- | --- | --- |
| 0:00–0:20 | Abre **Dashboard** e inicia `python iot-simulator/simulator.py --device-id DEMO-S4`. | Señala el `HTTP 201` y deja llegar dos lecturas normales. Explica que el factor de potencia se calcula a partir de la potencia activa y la aparente. |
| 0:20–0:50 | Detén el proceso con Ctrl+C y ejecuta `python iot-simulator/simulator.py --device-id DEMO-S4 --anomaly`. Tras el primer `HTTP 201`, detén el proceso. | Sin recargar el navegador, espera el siguiente refresco del dashboard, de unos cinco segundos. Pulsa el contador de **alertas activas** y muestra la nueva alerta de bajo factor de potencia para `DEMO-S4`. El simulador envía un factor de `0.80` frente al umbral de `0.90`. |
| 0:50–1:25 | Recarga la pestaña de [auditoría](http://localhost:8080/api/audit/chain). Busca el bloque de `DEMO-S4` por hora y detalle de la alerta. | Muestra `alertId`, `blockHash` y `previousHash`. Compara `previousHash` con el `blockHash` del bloque anterior. Si es el primer bloque, el hash anterior tiene 64 ceros. Señala `"valid": true`, el resultado de la verificación que hace el backend al consultar la cadena. |
| 1:25–2:00 | En el dashboard, abre **Reportes**, escribe `DEMO-S4` en **Dispositivo**, pulsa **Aplicar filtros** y después **Exportar CSV**. | Abre `ecoflow-metricas.csv` y muestra la lectura anómala junto a las lecturas normales. Si necesitas descargarlo directamente, usa el [CSV filtrado por DEMO-S4](http://localhost:8080/api/reports/export.csv?deviceId=DEMO-S4). |
