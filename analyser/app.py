# main.py
from fastapi import FastAPI, APIRouter
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
from prometheus_client import Counter, Gauge, make_asgi_app


# ──────────────── Pydantic models ────────────────
class LogMessage(BaseModel):
    level: str
    message: str


class LogPacket(BaseModel):
    id: str
    timestamp: int  # epoch millis
    messages: list[LogMessage]


# ──────────────── FastAPI app ────────────────
app = FastAPI(title="Log-Analyser")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],  # Allow all origins for simplicity
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


router = APIRouter(prefix="/internal")

APP_LABEL = "fastapi_analyser"

live_state = {"alive": True, "packets": 0, "messages": 0}

# ──────────────── Prometheus custom metrics ────────────────
PACKETS = Counter(
    "analyser_packets_total",
    "Total packets processed by this analyser",
    labelnames=["app"],
)

MESSAGES = Counter(
    "analyser_messages_total",
    "Total messages processed by this analyser",
    labelnames=["app"],
)

ALIVE = Gauge(
    "analyser_alive",
    "1 if analyser is healthy, 0 otherwise",
    labelnames=["app"],
)

# initialise labels once
PACKETS.labels(app=APP_LABEL)
ALIVE.labels(app=APP_LABEL).set(1)


# ──────────────── End-points ────────────────
@app.post("/analyse")
async def analyse(pkt: LogPacket):
    live_state["packets"] += 1
    live_state["messages"] += len(pkt.messages)
    PACKETS.labels(app=APP_LABEL).inc()
    MESSAGES.labels(app=APP_LABEL).inc(len(pkt.messages))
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

# ──────────────── /metrics endpoint ────────────────
metrics_app = make_asgi_app()  # exposes all default + custom metrics
app.mount("/metrics", metrics_app)
