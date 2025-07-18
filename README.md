# Log Distributor

Log Distributor is a small demo environment composed of several services that route and analyse log packets. The project demonstrates a mixture of technologies – a Scala/Akka based packet distributor, multiple Python FastAPI analysers, a React frontend and a Locust based load generator – all orchestrated via Docker Compose.

## Repository structure

```
/                – top‑level Docker Compose file
/analyser        – FastAPI service that accepts log packets
/distributor     – Akka HTTP application distributing packets to analysers
/frontend        – React + TypeScript web interface (Vite)
/prometheus      – example Prometheus configuration (currently unused)
/locustfile.py   – Locust load‑testing script
```

## Tech stack

- **Scala & Akka HTTP** – the `distributor` service exposes HTTP routes and uses Akka Typed actors for a weighted round‑robin distribution of packets to analysers.
- **Python & FastAPI** – each `analyser` container provides an API to process log packets and exposes Prometheus metrics.
- **React & TypeScript (Vite)** – the `frontend` is a simple web application served on port `5173`.
- **Locust** – containers `locust-master` and `locust-worker` generate traffic against the distributor for benchmarking.
- **Docker Compose** – all services can be started together for a complete demo environment.

## Prerequisites

- Docker Engine and Docker Compose installed locally.

## Running with Docker

Use Docker Compose to build the images and start the stack. The detached mode keeps the console uncluttered and gives slightly higher throughput because services do not write logs to the terminal.

```bash
docker compose up --build --detach   # build all images and run in the background
```

For subsequent runs when the images already exist you can skip the build step:

```bash
docker compose up --detach           # start the existing containers in background
```

The services will be available on the following ports:

| Service       | URL / Description                  |
|---------------|-----------------------------------|
| Analyser 1‑6  | `http://localhost:8001` … `8006`   |
| Distributor   | `http://localhost:8080`            |
| Locust UI     | `http://localhost:8089`            |
| Frontend      | `http://localhost:5173`            |

Prometheus and Grafana definitions exist in the repository but are commented out in `docker-compose.yaml`. You can enable them by uncommenting the respective sections if you require metrics collection and dashboards.

## Development notes

- The FastAPI analysers expose metrics under `/metrics` and basic health endpoints such as `/heartbeat`.
- The distributor is implemented using Akka Typed actors. It spawns a pool of worker actors to perform weighted round‑robin routing while monitoring analyser health.
- The frontend was bootstrapped with Vite and contains minimal code inside `frontend/src`.

## Testing the stack

With the services running you can send a sample packet to the distributor:

```bash
curl -X POST http://localhost:8080/distributor/packet \
  -H "Content-Type: application/json" \
  -d '{"id":"1","timestamp":0,"messages":[{"level":"INFO","message":"hello"}]}'
```

Locust will also start generating traffic automatically when the stack is up. Visit `http://localhost:8089` to see the Locust dashboard.

## Using the Frontend

Open `http://localhost:5173` in your browser once the containers are running. The React web UI exposes several controls and charts:

- **Swarm Controls** – start or stop the Locust swarm that sends random sized packets to the distributor. You can tweak the maximum user count and hatch rate. Live metrics such as requests per second and failures are displayed below.
- **Analyser Controls** – toggle individual analysers on or off to simulate failure and recovery. Each analyser exposes `/internal/simulate/begin` and `/internal/simulate/fail` endpoints which the UI calls for you.
- **Dashboard Charts** – view cumulative packets and messages processed by each analyser, packets per second and messages per second line charts, and a pie chart showing the message distribution. The pie chart is useful for confirming that weighted routing is working as expected.

Using these controls you can test scenarios such as taking an analyser offline during a swarm and observing how the distributor rebalances traffic.

## Cleaning up

```bash
docker compose down
```

This stops and removes all containers.

