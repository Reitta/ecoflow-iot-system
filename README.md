# EcoFlow | Monitoreo energético industrial

EcoFlow convierte lecturas eléctricas de dispositivos IoT en información para operar instalaciones industriales. Detecta sobrecargas, alerta cuando el factor de potencia cae por debajo de **0.90** y estima el costo de la energía y la posible penalidad por bajo factor de potencia. El dashboard permite revisar alertas y tendencias, consultar históricos y exportar mediciones para su análisis.

## Arquitectura

```mermaid
flowchart LR
    IoT["Simulador Python / ESP32"] -->|"POST /api/metrics · X-API-Key"| API["API REST · Spring Boot 3.5.16 · Java 25"]
    API -->|"Mediciones, dispositivos y alertas"| DB[("PostgreSQL 17")]
    API -->|"Encadena cada alerta"| Audit["Auditoría blockchain · SHA-256"]
    Audit -->|"Bloques y cabecera de la cadena"| DB
    DB -->|"Datos persistidos"| API
    API -->|"Consultas REST · refresco cada 5 s"| Web["Dashboard web · monitoreo en vivo"]
```

La API separa los controladores HTTP, los servicios de negocio, los repositorios Spring Data JPA y los modelos persistentes. La ingesta guarda la medición, sus alertas y sus bloques de auditoría en una sola transacción. La cadena reside en PostgreSQL y vincula cada bloque con el hash del anterior. Al consultarla, el backend recalcula los hashes y comprueba los índices, los enlaces y la cabecera almacenada.

### Reglas de cálculo

- La potencia aparente es `S = V RMS × I RMS`, en VA. Si se recibe `activePower` en W, se usa para calcular el consumo y tiene prioridad para determinar el factor de potencia mediante `FP = P / S`. Si solo se recibe `powerFactor`, se calcula `P = S × FP`. Si se omiten ambos, la potencia aparente redondeada a dos decimales estima la potencia activa y el factor queda indeterminado.
- Un factor inferior a `0.90` genera una alerta. Una potencia activa superior a `1200 W` genera una alerta de sobrecarga con el umbral predeterminado. Por ejemplo, `220 V`, `5 A` y `880 W` equivalen a `1100 VA` y un factor de `0.80`.
- El consumo en kWh se obtiene integrando la potencia activa entre lecturas consecutivas del mismo dispositivo mediante la regla del trapecio. Dos lecturas de `880 W` separadas por 30 minutos aportan `0.44 kWh`. Con una sola lectura, el consumo integrado es cero.
- El resumen por dispositivo aplica una tarifa predeterminada de `0.85` por kWh y admite `costPerKwh`. El módulo de costos calcula por separado el costo base y la penalidad estimada por exceso de energía aparente, con tarifas configurables en PEN.

## API REST

La API local escucha en el puerto `8080`. Las operaciones protegidas requieren `X-API-Key` con el valor de `METRICS_API_KEY`. Una clave incorrecta o ausente devuelve `401 Unauthorized`. La ingesta válida devuelve `201 Created` y los datos inválidos devuelven `400 Bad Request`.

| Método | Ruta | Acceso | Operación |
| --- | --- | --- | --- |
| GET | `/api/metrics` | Público | Lista las mediciones. |
| POST | `/api/metrics` | API Key | Registra telemetría con `deviceId`, `voltage` e `current`, y opcionalmente `activePower` y `powerFactor`. |
| GET | `/api/metrics/history` | Público | Consulta el histórico con filtros `deviceId`, `sector`, `from` y `to`. |
| GET | `/api/metrics/charts` | Público | Consulta lecturas recientes y potencia por sector. Admite `deviceId` y `sector`. |
| GET | `/api/metrics/device/{deviceId}` | Público | Consulta lecturas de un dispositivo. Admite `start` y `end`. |
| GET | `/api/metrics/device/{deviceId}/summary` | Público | Resume consumo y costo estimado. Admite `start`, `end` y `costPerKwh`. |
| GET | `/api/alerts` | Público | Lista las alertas. |
| GET | `/api/alerts/device/{deviceId}` | Público | Lista las alertas de un dispositivo. |
| PATCH | `/api/alerts/{id}/acknowledge` | API Key | Marca una alerta como atendida. |
| GET | `/api/devices` | Público | Lista los dispositivos registrados. |
| POST | `/api/devices` | API Key | Registra un dispositivo. |
| PATCH | `/api/devices/{id}/status` | API Key | Actualiza el estado de un dispositivo. |
| GET | `/api/costs/summary` | Público | Resume consumo, costo base y penalidad estimada. Admite `deviceId` y `sector`. |
| GET | `/api/reports/export.csv` | Público | Descarga el histórico filtrado como `ecoflow-metricas.csv`. Admite los mismos filtros que `/api/metrics/history`. |
| GET | `/api/audit/chain` | Público | Devuelve los bloques con `previousHash` y `blockHash`, y el resultado de la verificación en `valid`. |

Envía las fechas en ISO 8601 sin zona horaria, por ejemplo `2026-12-05T10:00:00`. En las rutas por dispositivo, envía `start` y `end` juntos para aplicar el rango.

## Ejecución local

### Maven o IntelliJ IDEA

1. Instala el JDK 25 e inicia PostgreSQL 17. Crea la base de datos con un rol que tenga permisos para hacerlo.

   ```bash
   psql -h localhost -p 5432 -U postgres -d postgres -c "CREATE DATABASE ecoflow_db;"
   ```

2. Desde la raíz, copia [`.env.example`](.env.example) a `.env` con `cp .env.example .env` en Bash o `Copy-Item .env.example .env` en PowerShell. Ajusta `DB_URL`, `DB_USERNAME` y `DB_PASSWORD` a tu instalación. Elige `METRICS_API_KEY` para las escrituras y configura `CORS_ALLOWED_ORIGINS` si accedes desde otro origen. Hibernate administra las tablas.
3. Ejecuta `mvn spring-boot:run` desde la raíz. Con Maven Wrapper, usa `./mvnw spring-boot:run` en Bash o `.\mvnw.cmd spring-boot:run` en Windows.
4. Para iniciar desde IntelliJ, abre el `pom.xml` como proyecto Maven, configura JDK 25 para el proyecto y Maven Runner, y recarga Maven para importar Lombok. Ejecuta `EcoflowBackendApplication` con la raíz del repositorio como directorio de trabajo para cargar `.env`.
5. Abre el [dashboard](http://localhost:8080/) o prueba la API desde [Swagger UI](http://localhost:8080/swagger-ui/index.html). En Swagger, usa **Authorize** antes de probar una operación protegida. El esquema está en [OpenAPI](http://localhost:8080/v3/api-docs).

### Docker Compose

1. Inicia Docker con Compose v2 y deja libre el puerto `8080`.
2. Copia `.env.example` a `.env` si aún no existe. Define una `METRICS_API_KEY` no vacía. Compose usa `DB_USERNAME` y `DB_PASSWORD` para configurar ambos servicios, y construye la URL JDBC con el host interno `db` y `POSTGRES_DB` (por defecto, `ecoflow_db`).
3. Desde la raíz, construye e inicia los servicios.

   ```bash
   docker compose up --build -d
   docker compose ps
   docker compose logs -f app
   ```

4. Cuando la aplicación esté lista, abre el [dashboard](http://localhost:8080/). Para detener los servicios, usa `docker compose down`. Las mediciones quedan en el volumen `ecoflow_pgdata`.

### Simulador IoT y ESP32

Con el backend iniciado, ejecuta desde la raíz uno de estos comandos con Python 3.

```bash
python iot-simulator/simulator.py
python iot-simulator/simulator.py --anomaly
python iot-simulator/simulator.py --anomaly overload
```

El simulador envía una lectura cada tres segundos a `http://localhost:8080/api/metrics` y muestra el resultado HTTP. Usa `SIM-01` por defecto y acepta `--device-id` para cambiarlo. `--anomaly` simula un factor de `0.80` y `--anomaly overload` genera lecturas por encima del umbral de sobrecarga predeterminado. Usa `--api-key` o exporta `METRICS_API_KEY` si la clave del backend difiere de `local-dev-key`. Detén el envío con Ctrl+C.

Para probar con hardware, configura la red Wi-Fi, la IP del backend y la clave en el sketch. Consulta las instrucciones del [ESP32 y del simulador](iot-simulator/README.md).

## Pruebas y demostración

Ejecuta `mvn test` con el JDK 25. Las pruebas de integración cargan Spring Boot y usan la base PostgreSQL configurada para la aplicación.

El [guion de demostración de dos minutos](DEMO_GUIDE.md) cubre la ingesta de una anomalía, su aparición en el dashboard, la verificación de la cadena y la exportación del CSV.
