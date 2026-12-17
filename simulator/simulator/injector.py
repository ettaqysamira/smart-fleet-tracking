"""Injection des positions simulées vers tracking-service via l'API Gateway (JWT)."""

from __future__ import annotations

import json
import time
import urllib.error
import urllib.request
from threading import Lock
from typing import Optional

from .config import SimConfig


class PositionInjector:
    def __init__(self, config: SimConfig):
        self.config = config
        self.token: Optional[str] = None
        self.expires_at: float = 0.0
        self._auth_lock = Lock()

    @classmethod
    def from_env(cls) -> "PositionInjector":
        return cls(SimConfig())

    def _login(self) -> None:
        payload = json.dumps({
            "email": self.config.auth_email,
            "password": self.config.auth_password,
        }).encode("utf-8")
        req = urllib.request.Request(self.config.auth_url, data=payload,
                                     headers={"Content-Type": "application/json"}, method="POST")
        for attempt in range(12):
            try:
                with urllib.request.urlopen(req, timeout=10) as resp:
                    data = json.loads(resp.read().decode("utf-8"))
                self.token = data["accessToken"]
                self.expires_at = time.time() + 540  # marge de 9 min sous l'expiration (15 min)
                return
            except (urllib.error.HTTPError, urllib.error.URLError) as exc:
                status = getattr(exc, "code", None)
                if status not in (502, 503, 504) and not isinstance(exc, urllib.error.URLError):
                    raise
                time.sleep(min(5, 0.5 * (attempt + 1)))
        raise RuntimeError("Authentification indisponible après plusieurs tentatives")

    def _headers(self) -> dict:
        with self._auth_lock:
            if self.token is None or time.time() > self.expires_at:
                self._login()
            token = self.token
        return {"Content-Type": "application/json", "Authorization": f"Bearer {token}"}

    def send(self, position: dict) -> None:
        data = json.dumps(position).encode("utf-8")
        req = urllib.request.Request(self.config.tracking_url, data=data,
                                     headers=self._headers(), method="POST")
        for attempt in range(3):
            try:
                with urllib.request.urlopen(req, timeout=10) as resp:
                    if resp.status not in (200, 201, 202):
                        raise RuntimeError(f"Injection rejetée: {resp.status}")
                return
            except (urllib.error.HTTPError, urllib.error.URLError) as exc:
                status = getattr(exc, "code", None)
                if status not in (500, 502, 503, 504) and not isinstance(exc, urllib.error.URLError):
                    raise
                if attempt == 2:
                    raise
                time.sleep(0.5 * (attempt + 1))

    def send_batch(self, positions) -> int:
        sent = 0
        for pos in positions:
            try:
                self.send(pos)
                sent += 1
            except urllib.error.URLError as exc:
                print(f"[SIMULÉ] Échec injection {pos.get('deviceId')}: {exc}")
        return sent
