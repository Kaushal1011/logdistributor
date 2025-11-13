# A simple FastAPI application to simulate the analyser behavior
# and provide endpoints for packet analysis, health checks, and custom metrics.
# Supports logging and monitoring with Prometheus and Grafana.
# Very basic implementation for demonstration purposes.
# - Could be extended with a reset endpoint to reset the state of the analyser.
# - Could be extended with auth to secure the endpoints where only the distributor can send packets
# - Probably auth is not needed as the distributor is the only one sending packets and it will be run in a secure environment.
# - Could be extended with more complex logic to analyze the packets, queue them in kafka to be used by other services, etc.

from fastapi import FastAPI, APIRouter
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
from prometheus_client import Counter, Gauge, Histogram, make_asgi_app


# Data Model as required in the take home
class LogMessage(BaseModel):
    level: str
    message: str


class LogPacket(BaseModel):
    id: str
    timestamp: int
    messages: list[LogMessage]


app = FastAPI(title="Log-Analyser")

# All CORS origins are allowed for simplicity, but this could be restricted in production.
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


router = APIRouter(prefix="/internal")

APP_LABEL = "fastapi_analyser"

live_state = {"alive": True, "packets": 0, "messages": 0}

PACKETS = Counter(
    "analyser_packets_total",
    "Total packets processed by this analyser",
    labelnames=["app"],
)

MESSAGES = Counter(
    "analyser_messages_total",
    "Total messages processed by this analyser",
    labelnames=["app"],
MESSAGES = Counter(
    "analyser_messages_total",
    "Total messages processed by this analyser",
    labelnames=["app"],
)

MESSAGES_BY_LEVEL = Counter(
    "analyser_messages_by_level_total",
    "Total messages processed by this analyser grouped by log level",
    labelnames=["app", "level"],
)

PROCESSING_LATENCY = Histogram(
    "analyser_processing_latency_seconds",
    "Time taken to process each packet in seconds",
    labelnames=["app"],
)

ALIVE = Gauge(


PACKETS.labels(app=APP_LABEL)
ALIVE.labels(app=APP_LABEL).set(1)


@app.post("/analyse")
async def analyse(pkt: LogPacket):
    import time
    start_time = time.time()
    live_state["packets"] += 1
    live_state["messages"] += len(pkt.messages)
    PACKETS.labels(app=APP_LABEL).inc()
    MESSAGES.labels(app=APP_LABEL).inc(len(pkt.messages))
    
    # Track messages by level
    for msg in pkt.messages:
        MESSAGES_BY_LEVEL.labels(app=APP_LABEL, level=msg.level).inc()
    
    # Record processing latency
    processing_time = time.time() - start_time
    PROCESSING_LATENCY.labels(app=APP_LABEL).observe(processing_time)
    
    return {"id": pkt.id}


@router.post("/simulate/fail")
async def fail():
    live_state["alive"] = False
    ALIVE.labels(app=APP_LABEL).set(0)
    return {"status": "down"}


@router.post("/simulate/begin")
async def begin():
    live_state["alive"] = True
    ALIVE.labels(app=APP_LABEL).set(1)
    return {"status": "up"}


@app.get("/heartbeat")
async def heartbeat():
    return {"alive": live_state["alive"]}


@app.get("/custom_metrics")
async def get_custom_metrics():
    """
    Custom metrics endpoint to expose the current state of the analyser.
    """
    return {
        "packets": live_state["packets"],
        "messages": live_state["messages"],
        "alive": live_state["alive"],
        "app": APP_LABEL,
    }


app.include_router(router)


metrics_app = make_asgi_app()
app.mount("/metrics", metrics_app)
