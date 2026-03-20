# A simple FastAPI application to simulate the analyser behavior
# and provide endpoints for packet analysis, health checks, and custom metrics.
# Supports logging and monitoring with Prometheus and Grafana.
# Very basic implementation for demonstration purposes.
# - Could be extended with auth to secure the endpoints where only the distributor can send packets
# - Probably auth is not needed as the distributor is the only one sending packets and it will be run in a secure environment.
# - Could be extended with more complex logic to analyze the packets, queue them in kafka to be used by other services, etc.

from fastapi import FastAPI, APIRouter, HTTPException, status
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field
from prometheus_client import Counter, Gauge, make_asgi_app
import logging

# Configure structured logging
logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s - %(name)s - %(levelname)s - %(message)s"
)
logger = logging.getLogger(__name__)


# Data Model as required in the take home
class LogMessage(BaseModel):
    level: str = Field(..., description="Log level (INFO, WARN, ERROR, etc.)")
    message: str = Field(..., min_length=1, description="Log message content")


class LogPacket(BaseModel):
    id: str = Field(..., min_length=1, description="Unique packet identifier")
    timestamp: int = Field(..., ge=0, description="Unix timestamp in milliseconds")
    messages: list[LogMessage] = Field(..., min_items=1, description="List of log messages in packet")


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
)

ALIVE = Gauge(
    "analyser_alive",
    "1 if analyser is healthy, 0 otherwise",
    labelnames=["app"],
)


PACKETS.labels(app=APP_LABEL)
ALIVE.labels(app=APP_LABEL).set(1)


@app.post("/analyse")
async def analyse(pkt: LogPacket):
    """
    Analyze a log packet and update metrics.

    Returns the packet ID if processing succeeds.
    Returns 503 if the analyser is currently in failed state.
    """
    if not live_state["alive"]:
        logger.warning(f"Rejected packet {pkt.id} - analyser is in failed state")
        raise HTTPException(
            status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
            detail="Analyser is currently unavailable"
        )

    try:
        live_state["packets"] += 1
        live_state["messages"] += len(pkt.messages)
        PACKETS.labels(app=APP_LABEL).inc()
        MESSAGES.labels(app=APP_LABEL).inc(len(pkt.messages))
        logger.info(f"Processed packet {pkt.id} with {len(pkt.messages)} messages")
        return {"id": pkt.id, "status": "processed"}
    except Exception as e:
        logger.error(f"Error processing packet {pkt.id}: {str(e)}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail="Failed to process packet"
        )


@router.post("/simulate/fail")
async def fail():
    """
    Simulate analyser failure.

    Sets the analyser state to down and updates metrics accordingly.
    """
    live_state["alive"] = False
    ALIVE.labels(app=APP_LABEL).set(0)
    logger.warning("Analyser simulated as FAILED")
    return {"status": "down"}


@router.post("/simulate/begin")
async def begin():
    """
    Bring the analyser back online from failed state.

    Restores the analyser to healthy state and updates metrics.
    """
    live_state["alive"] = True
    ALIVE.labels(app=APP_LABEL).set(1)
    logger.info("Analyser restored to ONLINE state")
    return {"status": "up"}


@router.post("/reset")
async def reset():
    """
    Reset the analyser state and metrics counters.

    This endpoint clears all packet and message counts while maintaining
    the alive/dead state. Useful for testing and benchmarking scenarios.
    """
    old_packets = live_state["packets"]
    old_messages = live_state["messages"]

    live_state["packets"] = 0
    live_state["messages"] = 0

    logger.info(
        f"Analyser state reset - cleared {old_packets} packets "
        f"and {old_messages} messages"
    )

    return {
        "status": "reset",
        "previous_packets": old_packets,
        "previous_messages": old_messages,
        "alive": live_state["alive"]
    }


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
