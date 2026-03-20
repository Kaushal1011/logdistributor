"""
Locust load testing script for the Log Distributor system.

This script simulates multiple users sending random log packets to the distributor,
allowing for high-throughput testing and performance benchmarking.
"""

from locust import HttpUser, task, between
import uuid
import random
import time


def random_packet():
    """
    Generate a random log packet with 1-5 messages.

    Returns:
        dict: A log packet with random ID, current timestamp, and random log messages
    """
    num_messages = random.randint(1, 5)
    log_levels = ["INFO", "WARN", "ERROR", "DEBUG"]

    return {
        "id": str(uuid.uuid4()),
        "timestamp": int(time.time() * 1000),
        "messages": [
            {
                "level": random.choice(log_levels),
                "message": f"log-{uuid.uuid4()}",
            }
            for _ in range(num_messages)
        ],
    }


class DistributorUser(HttpUser):
    """
    Simulated user that continuously sends log packets to the distributor.

    Wait time between requests is randomized between 10ms and 200ms
    to simulate realistic varying load patterns.
    """

    wait_time = between(0.01, 0.2)

    @task
    def send_packet(self):
        """Send a random log packet to the distributor endpoint."""
        self.client.post("/distributor/packet", json=random_packet())
