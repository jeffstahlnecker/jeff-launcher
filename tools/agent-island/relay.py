#!/usr/bin/env python3
"""
Minimal self-hosted relay server for the unified Antigravity + Claude Agent Island.
Python 3.12 stdlib only — runs cleanly beside Miniflux / Home Assistant over Tailscale.

Environment variables:
  AGENT_ISLAND_HOST       Bind address (default: 0.0.0.0)
  AGENT_ISLAND_PORT       Bind port (default: 8787)
  AGENT_ISLAND_TOKEN      Optional Bearer token required on all API endpoints
  AGENT_ISLAND_STATE_FILE Optional JSON file path to persist active sessions across restarts
  AGENT_ISLAND_TTL_SEC    Expire untouched sessions after N seconds (default: 86400)
"""

from __future__ import annotations

import hmac
import json
import os
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from typing import Any
from urllib.parse import parse_qs, unquote, urlparse

HOST = os.environ.get("AGENT_ISLAND_HOST", "0.0.0.0")
PORT = int(os.environ.get("AGENT_ISLAND_PORT", "8787"))
TOKEN = os.environ.get("AGENT_ISLAND_TOKEN", "").strip()
STATE_FILE = os.environ.get("AGENT_ISLAND_STATE_FILE", "").strip()
TTL_MS = int(os.environ.get("AGENT_ISLAND_TTL_SEC", "86400")) * 1000

STATUS_RANK = {"needs_you": 0, "error": 1, "done": 2, "running": 3}

_lock = threading.Lock()
_cond = threading.Condition(_lock)
_sessions: dict[str, dict[str, Any]] = {}
_decisions: dict[str, dict[str, Any]] = {}


def _now_ms() -> int:
    return int(time.time() * 1000)


def _load_state() -> None:
    if not STATE_FILE or not os.path.exists(STATE_FILE):
        return
    try:
        with open(STATE_FILE, "r", encoding="utf-8") as f:
            data = json.load(f)
        if isinstance(data, dict):
            for sid, item in data.items():
                if isinstance(item, dict):
                    _sessions[str(sid)] = item
    except Exception:
        pass


def _save_state() -> None:
    if not STATE_FILE:
        return
    tmp = f"{STATE_FILE}.tmp"
    try:
        with open(tmp, "w", encoding="utf-8") as f:
            json.dump(_sessions, f, indent=2)
        os.replace(tmp, STATE_FILE)
    except Exception:
        pass


def _prune_expired() -> None:
    cutoff = _now_ms() - TTL_MS
    stale = [sid for sid, s in _sessions.items() if int(s.get("updatedAtEpochMillis", 0)) < cutoff]
    for sid in stale:
        _sessions.pop(sid, None)
        _decisions.pop(sid, None)


def _merge_event(event: dict[str, Any]) -> dict[str, Any]:
    sid = str(event.get("id") or "").strip()
    if not sid:
        raise ValueError("Missing session id")
    existing = _sessions.get(sid, {})
    merged = dict(existing)
    for key, val in event.items():
        if val is not None:
            merged[key] = val
    merged["id"] = sid
    merged["updatedAtEpochMillis"] = int(event.get("updatedAtEpochMillis") or _now_ms())
    _sessions[sid] = merged
    _prune_expired()
    _save_state()
    return merged


def _sorted_sessions() -> list[dict[str, Any]]:
    _prune_expired()
    return sorted(
        _sessions.values(),
        key=lambda s: (
            STATUS_RANK.get(str(s.get("status", "running")).lower(), 9),
            -int(s.get("updatedAtEpochMillis", 0)),
            str(s.get("repo", "")).lower(),
        ),
    )


class RelayHandler(BaseHTTPRequestHandler):
    def log_message(self, fmt: str, *args: Any) -> None:
        return

    def _send_json(self, status_code: int, payload: Any) -> None:
        body = json.dumps(payload).encode("utf-8")
        self.send_response(status_code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def _read_json(self) -> dict[str, Any]:
        length = int(self.headers.get("Content-Length", "0") or "0")
        if length <= 0:
            return {}
        raw = self.rfile.read(min(length, 2_000_000))
        data = json.loads(raw.decode("utf-8"))
        return data if isinstance(data, dict) else {}

    def _authorized(self) -> bool:
        if not TOKEN:
            return True
        auth = self.headers.get("Authorization", "")
        if not auth.startswith("Bearer "):
            return False
        provided = auth[len("Bearer "):].strip()
        return hmac.compare_digest(provided, TOKEN)

    def do_GET(self) -> None:
        parsed = urlparse(self.path)
        path = parsed.path.rstrip("/")

        if path == "/healthz":
            self._send_json(200, {"ok": True, "sessions": len(_sessions)})
            return

        if not self._authorized():
            self._send_json(401, {"error": "Unauthorized"})
            return

        if path == "/api/agent-island/state":
            with _lock:
                self._send_json(200, {"sessions": _sorted_sessions(), "serverTimeMs": _now_ms()})
            return

        if path.startswith("/api/agent-island/sessions/") and path.endswith("/decision"):
            mid = path[len("/api/agent-island/sessions/"):-len("/decision")].strip("/")
            sid = unquote(mid)
            qs = parse_qs(parsed.query)
            wait_sec = min(max(int(qs.get("wait", ["0"])[0] or "0"), 0), 120)
            deadline = time.monotonic() + wait_sec
            with _cond:
                while sid not in _decisions:
                    remaining = deadline - time.monotonic()
                    if remaining <= 0:
                        break
                    _cond.wait(timeout=remaining)
                decision = _decisions.pop(sid, None)
            if decision is None:
                self._send_json(200, {"decision": None})
            else:
                self._send_json(200, decision)
            return

        self._send_json(404, {"error": "Not found"})

    def do_POST(self) -> None:
        if not self._authorized():
            self._send_json(401, {"error": "Unauthorized"})
            return

        parsed = urlparse(self.path)
        path = parsed.path.rstrip("/")

        try:
            payload = self._read_json()
        except Exception:
            self._send_json(400, {"error": "Invalid JSON"})
            return

        if path == "/api/agent-island/events":
            try:
                with _lock:
                    merged = _merge_event(payload)
                self._send_json(200, {"ok": True, "session": merged})
            except ValueError as err:
                self._send_json(400, {"error": str(err)})
            return

        if path.startswith("/api/agent-island/sessions/") and path.endswith("/decision"):
            mid = path[len("/api/agent-island/sessions/"):-len("/decision")].strip("/")
            sid = unquote(mid)
            decision = str(payload.get("decision") or "").strip().lower()
            text = str(payload.get("text") or "").strip()
            if not decision:
                self._send_json(400, {"error": "Missing decision"})
                return
            record = {"decision": decision, "text": text, "atMs": _now_ms()}
            with _cond:
                _decisions[sid] = record
                if sid in _sessions:
                    s = _sessions[sid]
                    s["updatedAtEpochMillis"] = _now_ms()
                    if decision == "approve":
                        s["status"] = "running"
                        s["kind"] = "running"
                        s["shortLabel"] = "Approved"
                        s["currentTool"] = "Resuming after approval"
                    elif decision == "deny":
                        s["status"] = "error"
                        s["kind"] = "error"
                        s["shortLabel"] = "Denied"
                        s["errorText"] = "Denied from phone launcher."
                    elif decision in ("reply", "run_next"):
                        s["status"] = "running"
                        s["kind"] = "running"
                        s["shortLabel"] = "Resuming"
                        s["currentTool"] = text or "Processing reply"
                    elif decision == "retry":
                        s["status"] = "running"
                        s["kind"] = "running"
                        s["shortLabel"] = "Retrying"
                        s["errorText"] = None
                    _save_state()
                _cond.notify_all()
            self._send_json(200, {"ok": True, "record": record})
            return

        if path.startswith("/api/agent-island/sessions/") and path.endswith("/dismiss"):
            mid = path[len("/api/agent-island/sessions/"):-len("/dismiss")].strip("/")
            sid = unquote(mid)
            with _lock:
                _sessions.pop(sid, None)
                _decisions.pop(sid, None)
                _save_state()
            self._send_json(200, {"ok": True})
            return

        self._send_json(404, {"error": "Not found"})


def main() -> None:
    _load_state()
    server = ThreadingHTTPServer((HOST, PORT), RelayHandler)
    print(f"Agent Island relay listening on http://{HOST}:{PORT} (auth={'on' if TOKEN else 'off'})")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
