"""Envía lecturas de prueba a la API de métricas de EcoFlow."""

import argparse
import json
import os
import random
import time
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen


ENDPOINT = "http://localhost:8080/api/metrics"
INTERVAL_SECONDS = 3


def make_reading(device_id, mode):
    voltage = round(random.uniform(218, 222), 2)
    current = round(random.uniform(4, 5), 2)
    power_factor = round(random.uniform(0.95, 0.98), 3)

    if mode == "low-pf":
        power_factor = 0.80
    elif mode == "overload":
        current = 7.0

    return {
        "deviceId": device_id,
        "voltage": voltage,
        "current": current,
        "activePower": round(voltage * current * power_factor, 2),
        "powerFactor": power_factor,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--api-key", default=os.environ.get("METRICS_API_KEY", "local-dev-key"))
    parser.add_argument("--device-id", default="SIM-01")
    parser.add_argument("--anomaly", nargs="?", const="low-pf", choices=("low-pf", "overload"))
    args = parser.parse_args()

    try:
        while True:
            next_send = time.monotonic() + INTERVAL_SECONDS
            reading = make_reading(args.device_id, args.anomaly)
            payload = json.dumps(reading)
            request = Request(
                ENDPOINT,
                data=payload.encode("utf-8"),
                headers={"Content-Type": "application/json", "X-API-Key": args.api_key},
                method="POST",
            )
            try:
                with urlopen(request, timeout=INTERVAL_SECONDS) as response:
                    print(f"HTTP {response.status} {payload}", flush=True)
            except HTTPError as error:
                with error:
                    print(f"HTTP {error.code} {error.reason}", flush=True)
            except (URLError, TimeoutError) as error:
                print(f"Error de conexión: {error}", flush=True)

            time.sleep(max(0, next_send - time.monotonic()))
    except KeyboardInterrupt:
        print("\nSimulador detenido.")


if __name__ == "__main__":
    main()
