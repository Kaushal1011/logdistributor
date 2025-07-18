from locust import HttpUser, task, between
import uuid
import random
import time


def random_packet():
    return {
        "id": str(uuid.uuid4()),
        "timestamp": int(time.time() * 1000),
        "messages": [
            {
                "level": random.choice(["INFO", "WARN", "ERROR"]),
                "message": f"log-{uuid.uuid4()}",
            }
            for _ in range(random.randint(1, 5))
        ],
    }


class AnalyserUser(HttpUser):

    wait_time = between(0.001, 0.1)

    @task
    def send_packet(self):
        self.client.post("/distributor/packet", json=random_packet())
