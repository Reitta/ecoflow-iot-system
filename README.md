# EcoFlow Backend

API REST para registrar telemetría eléctrica de dispositivos IoT, consultar consumo por sensor y detectar sobrecargas y bajo factor de potencia. Usa Java 25, Spring Boot, Spring Data JPA y PostgreSQL.

## Arquitectura

| Capa | Responsabilidad |
| --- | --- |
| `controller` | Expone los endpoints HTTP de métricas y alertas y valida las solicitudes de registro. |
| `service` | Calcula potencia, energía y costo estimado. Guarda cada medición y sus alertas en una misma transacción. |
| `repository` | Consulta y guarda datos en PostgreSQL mediante Spring Data JPA. |
| `model` | Define las entidades persistentes `Metric` y `Alert`. |
| `dto` | Define la entrada de telemetría y la respuesta del resumen energético. |
| `config` | Configura la API Key, los orígenes CORS y la documentación OpenAPI. |

## Cálculos eléctricos

- **Potencia aparente (VA)**. `S = V_RMS × I_RMS`, con voltaje en voltios y corriente en amperios.
- **Potencia activa (W) y factor de potencia**. Si se envía `activePower`, se usa como potencia activa y se calcula `FP = P / S`. Si se envía solo `powerFactor`, se calcula `P = S × FP`. Si ambos campos se omiten, se usa la potencia aparente redondeada a dos decimales como estimación de potencia activa y el factor queda sin determinar.
- **Alertas**. Un factor conocido estrictamente menor que `0.9` genera una alerta. Una potencia activa superior a `1200 W` genera una alerta de sobrecarga con la configuración por defecto. Por ejemplo, a `220 V` y `5 A`, registrar `880 W` da `1100 VA` y un factor de `0.8`.
- **Energía (kWh)**. El resumen ordena las lecturas del dispositivo y aplica la regla del trapecio a cada par consecutivo. Calcula la potencia media del intervalo, la multiplica por su duración en horas y divide la suma entre 1000. Dos lecturas de `880 W` separadas por 30 minutos aportan `0.44 kWh`. Con menos de dos lecturas, la energía calculada es cero.
- **Costo estimado**. Se multiplica la energía en kWh por la tarifa. La tarifa por defecto es `0.85` por kWh y el resumen admite una tarifa positiva mediante `costPerKwh`.

## Ejecución local

1. Instala un JDK 25 y ten PostgreSQL en ejecución. En IntelliJ IDEA, usa el JDK 25 para el proyecto, la importación de Maven y Maven Runner. Selecciona Maven Wrapper y recarga el proyecto Maven para importar el procesador de Lombok desde el POM. Desde la raíz del proyecto, crea la base local con un rol que pueda crear bases de datos. Este comando usa el rol `postgres` y solicita su contraseña.

   ```bash
   psql -h localhost -p 5432 -U postgres -d postgres -c "CREATE DATABASE ecoflow_db;"
   ```

2. Copia [`.env.example`](.env.example) a `.env` con `cp .env.example .env` en Bash o `Copy-Item .env.example .env` en PowerShell. Ajusta los valores para que coincidan con tu instalación. Spring Boot lee `.env` desde el directorio de trabajo.

   | Variable | Uso |
   | --- | --- |
   | `DB_URL` | URL JDBC de PostgreSQL. El ejemplo apunta a `jdbc:postgresql://localhost:5432/ecoflow_db`. |
   | `DB_USERNAME` | Rol de PostgreSQL con permisos para crear y actualizar las tablas que administra Hibernate. |
   | `DB_PASSWORD` | Contraseña real del rol de PostgreSQL. |
   | `METRICS_API_KEY` | Clave que los dispositivos deben enviar en `X-API-Key`. |
   | `CORS_ALLOWED_ORIGINS` | Orígenes de frontend separados por comas. El ejemplo permite los puertos locales 3000 y 5173. |

3. Inicia la aplicación desde la raíz con el Maven Wrapper.

   ```bash
   ./mvnw spring-boot:run
   ```

   En Windows, ejecuta `.\mvnw.cmd spring-boot:run`. La API usa el puerto `8080`. Puedes explorar [Swagger UI](http://localhost:8080/swagger-ui/index.html) o consultar el [documento OpenAPI](http://localhost:8080/v3/api-docs). En Swagger, usa **Authorize** para introducir la clave antes de registrar una medición.

## Ejemplos con curl

Los comandos usan sintaxis Bash. Sustituye `local-dev-key` por el valor de `METRICS_API_KEY` de tu entorno.

### Registrar una medición

```bash
curl -i -X POST 'http://localhost:8080/api/metrics' \
  -H 'Content-Type: application/json' \
  -H 'X-API-Key: local-dev-key' \
  -d '{"deviceId":"SENSOR-01","voltage":220,"current":5,"activePower":880}'
```

El registro válido devuelve `201 Created`. Una clave ausente o incorrecta devuelve `401 Unauthorized`. Los datos de entrada inválidos devuelven `400 Bad Request`.

### Consultar métricas y consumo

```bash
curl 'http://localhost:8080/api/metrics'
curl 'http://localhost:8080/api/metrics/device/SENSOR-01'
curl -G 'http://localhost:8080/api/metrics/device/SENSOR-01/summary' \
  --data-urlencode 'start=2026-12-01T00:00:00' \
  --data-urlencode 'end=2026-12-02T00:00:00' \
  --data-urlencode 'costPerKwh=0.95'
```

Para filtrar el historial de un dispositivo o su resumen por fecha, envía `start` y `end` juntos como fechas y horas ISO 8601 sin zona horaria. Ajusta el rango para que abarque las mediciones que quieras consultar. Los endpoints de lectura son públicos.

### Consultar alertas

```bash
curl 'http://localhost:8080/api/alerts'
curl 'http://localhost:8080/api/alerts/device/SENSOR-01'
```
