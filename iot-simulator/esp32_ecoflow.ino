#include <WiFi.h>
#include <HTTPClient.h>

constexpr char WIFI_SSID[] = "TU_RED";
constexpr char WIFI_PASSWORD[] = "TU_CONTRASENA";
constexpr char METRICS_URL[] = "http://192.168.1.100:8080/api/metrics";
constexpr char METRICS_API_KEY[] = "local-dev-key";
constexpr unsigned long INTERVAL_MS = 3000;

void setup() {
  Serial.begin(115200);
  WiFi.mode(WIFI_STA);
  WiFi.setAutoReconnect(true);
  WiFi.begin(WIFI_SSID, WIFI_PASSWORD);
}

void loop() {
  const unsigned long startedAt = millis();
  if (WiFi.status() == WL_CONNECTED) {
    // Sustituye estos valores por mediciones del sensor.
    const float voltage = 220.0;
    const float current = 4.5;
    const float powerFactor = 0.96;
    const float activePower = voltage * current * powerFactor;

    char payload[192];
    snprintf(payload, sizeof(payload),
             "{\"deviceId\":\"ESP32-01\",\"voltage\":%.2f,\"current\":%.2f,"
             "\"activePower\":%.2f,\"powerFactor\":%.3f}",
             voltage, current, activePower, powerFactor);

    WiFiClient client;
    HTTPClient http;
    if (http.begin(client, METRICS_URL)) {
      http.setConnectTimeout(INTERVAL_MS);
      http.setTimeout(INTERVAL_MS);
      http.addHeader("Content-Type", "application/json");
      http.addHeader("X-API-Key", METRICS_API_KEY);
      const int status = http.POST(String(payload));
      if (status > 0) {
        Serial.printf("HTTP %d %s\n", status, payload);
      } else {
        Serial.printf("Error de conexión: %s\n", HTTPClient::errorToString(status).c_str());
      }
      http.end();
    } else {
      Serial.println("No se pudo iniciar la solicitud HTTP.");
    }
  } else {
    Serial.println("Esperando conexión Wi-Fi.");
  }

  const unsigned long elapsed = millis() - startedAt;
  if (elapsed < INTERVAL_MS) {
    delay(INTERVAL_MS - elapsed);
  }
}
