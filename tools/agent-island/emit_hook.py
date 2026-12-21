#!/usr/bin/env python3
"""
Unified non-blocking lifecycle hook emitter for both Antigravity and Claude Code.
Reads hook JSON from stdin, normalizes into one AgentSession schema, spawns a short-timeout
background POST to AGENT_ISLAND_RELAY_URL, and immediately prints '{}' to stdout so agent loops
never stall.

Usage:
  python3 emit_hook.py --provider antigravity [--tag home|work] [--wait-decision 25] [--web-url URL]
  python3 emit_hook.py --provider claude [--tag home|work] [--wait-decision 25] [--web-url URL]

Environment variables:
  AGENT_ISLAND_RELAY_URL     Base URL (e.g. https://island.tailnet.ts.net or http://100.x.y.z:8787)
  AGENT_ISLAND_TOKEN         Optional Bearer token matching relay.py's AGENT_ISLAND_TOKEN
  AGENT_ISLAND_AGY_WEB_URL   Optional Antigravity Web URL template (supports {conversation_id}, {repo})
  AGENT_ISLAND_CLAUDE_WEB_URL Optional Claude Web URL template (supports {conversation_id}, {repo})
"""

from __future__ import annotations

import argparse
import json
import os
import re
import socket
import subprocess
import sys
import time
import urllib.request
from pathlib import Path
from typing import Any
from urllib.parse import quote

NUMBERED_RE = re.compile(r"^\s*\d+[.)]\s+(.+)$")
BULLET_RE = re.compile(r"^\s*[-*•]\s+(.+)$")


def _extract_next_steps(text: str, limit: int = 5) -> list[dict[str, Any]]:
    if not text:
        return []
    lines = text.splitlines()
    start = next(
        (
            i + 1
            for i, line in enumerate(lines)
            if line.strip().lower().startswith(("next steps", "## next", "### next", "**next steps"))
        ),
        0,
    )
    steps: list[dict[str, Any]] = []
    for raw in lines[start:]:
        match = NUMBERED_RE.match(raw) or BULLET_RE.match(raw)
        if match:
            cleaned = re.sub(r"^\[[ xX]\]\s*", "", match.group(1)).replace("**", "").strip()
            if cleaned and len(cleaned) <= 160:
                done = bool(re.match(r"^\s*[-*•]\s*\[[xX]\]", raw))
                steps.append({"text": cleaned, "done": done})
        if len(steps) >= limit:
            break
    return steps


def _tail_transcript_summary(transcript_path: str) -> str:
    if not transcript_path:
        return ""
    p = Path(transcript_path).expanduser()
    if not p.is_file():
        return ""
    try:
        raw_lines = p.read_text(encoding="utf-8", errors="ignore").splitlines()[-40:]
    except Exception:
        return ""
    for line in reversed(raw_lines):
        try:
            entry = json.loads(line)
        except Exception:
            continue
        if not isinstance(entry, dict):
            continue
        role = str(entry.get("role") or entry.get("type") or "").lower()
        if role in ("assistant", "model", "agent"):
            content = entry.get("content") or entry.get("text") or entry.get("message")
            if isinstance(content, str) and content.strip():
                return content.strip()
            if isinstance(content, list):
                parts = [
                    str(c.get("text", "")).strip()
                    for c in content
                    if isinstance(c, dict) and c.get("type") in ("text", None) and c.get("text")
                ]
                if parts:
                    return "\n".join(parts)
            if isinstance(content, dict) and isinstance(content.get("content"), list):
                parts = [
                    str(c.get("text", "")).strip()
                    for c in content["content"]
                    if isinstance(c, dict) and c.get("text")
                ]
                if parts:
                    return "\n".join(parts)
    return ""


def _repo_name(payload: dict[str, Any]) -> str:
    cwd = str(payload.get("cwd") or "")
    ws = payload.get("workspacePaths")
    if not cwd and isinstance(ws, list) and ws:
        cwd = str(ws[0])
    return Path(cwd).name if cwd else "session"


def _relay_base_url(relay_url: str) -> str:
    url = relay_url.rstrip("/")
    suffix = "/api/agent-island/events"
    if url.endswith(suffix):
        url = url[:-len(suffix)]
    return url.rstrip("/")


def _normalize(
    provider: str,
    tag: str,
    payload: dict[str, Any],
    web_url: str = "",
    wait_decision: int = 0,
) -> dict[str, Any]:
    event_name = str(payload.get("hookEventName") or payload.get("hook_event_name") or "").strip()
    raw_id = str(payload.get("conversationId") or payload.get("session_id") or payload.get("conversation_id") or "").strip()
    repo = _repo_name(payload)
    sid = f"{provider}:{raw_id}" if raw_id else f"{provider}:{repo}"
    host = socket.gethostname().split(".")[0]
    source = f"{'AGY' if provider == 'antigravity' else 'Claude'} Hooks · {host}"
    model = str(payload.get("modelName") or payload.get("model") or "")
    prompt = str(payload.get("lastUserInput") or payload.get("prompt") or "")[:180]
    transcript_path = str(payload.get("transcriptPath") or payload.get("transcript_path") or "")

    tool_call = payload.get("toolCall") if isinstance(payload.get("toolCall"), dict) else {}
    tool_name = str(tool_call.get("name") or payload.get("tool_name") or "")
    tool_args = tool_call.get("args") if isinstance(tool_call.get("args"), dict) else (
        payload.get("tool_input") if isinstance(payload.get("tool_input"), dict) else {}
    )
    cmd = str(tool_args.get("CommandLine") or tool_args.get("command") or "")

    event: dict[str, Any] = {
        "id": sid,
        "provider": provider,
        "repo": repo,
        "tag": tag,
        "source": source,
        "updatedAtEpochMillis": int(time.time() * 1000),
    }
    if model:
        event["model"] = model
    if prompt:
        event["prompt"] = prompt
    if web_url:
        formatted = web_url.replace("{conversation_id}", raw_id).replace("{repo}", repo)
        if formatted.strip():
            event["deepLinkUrl"] = formatted.strip()

    is_interactive_approval = event_name == "PermissionRequest" or (
        wait_decision > 0 and provider == "antigravity" and event_name == "PreToolUse"
    )

    if is_interactive_approval or (event_name == "PreToolUse" and tool_name == "ask_question"):
        if tool_name == "ask_question":
            event["status"] = "needs_you"
            event["kind"] = "question"
            event["shortLabel"] = "Question"
            questions = tool_args.get("questions") or []
            if isinstance(questions, list) and questions and isinstance(questions[0], dict):
                event["question"] = str(questions[0].get("question") or "Input requested")
                opts = questions[0].get("options") or []
                if isinstance(opts, list):
                    event["choices"] = [str(o) for o in opts[:4]]
        else:
            event["status"] = "needs_you"
            event["kind"] = "approval"
            event["shortLabel"] = "Approve"
            event["command"] = cmd[:160] if cmd else (tool_name or "Tool approval needed")
            event["summary"] = str(payload.get("message") or f"Approval requested for {tool_name or 'tool'}")
    elif event_name == "Notification":
        msg = str(payload.get("message") or payload.get("title") or "Waiting for your input")
        event["status"] = "needs_you"
        event["kind"] = "question"
        event["shortLabel"] = "Reply"
        event["question"] = msg[:160]
        event["summary"] = msg[:260]
    elif event_name == "Stop":
        term_reason = str(payload.get("terminationReason") or "").upper()
        err = str(payload.get("error") or "").strip()
        if term_reason == "ERROR" or err:
            event["status"] = "error"
            event["kind"] = "error"
            event["shortLabel"] = "Failed"
            event["errorText"] = err or f"Stopped: {term_reason}"
        else:
            full_reply = _tail_transcript_summary(transcript_path) or str(payload.get("last_assistant_message") or "")
            summary = " ".join(full_reply.split())[:260] if full_reply else "Turn finished — ready for next step."
            next_steps = _extract_next_steps(full_reply)
            event["status"] = "done"
            event["kind"] = "next_steps"
            event["summary"] = summary
            event["nextSteps"] = next_steps
            event["shortLabel"] = f"{len(next_steps)} steps" if next_steps else "Done"
    else:
        event["status"] = "running"
        event["kind"] = "running"
        event["shortLabel"] = "Running"
        if tool_name:
            event["currentTool"] = f"{tool_name}: {cmd[:60]}".rstrip(": ") if cmd else tool_name
        elif event_name == "SessionStart":
            event["summary"] = "Session started."
        elif event_name in ("PreInvocation", "UserPromptSubmit"):
            event["currentTool"] = "Thinking..."
        if payload.get("error"):
            event["status"] = "error"
            event["kind"] = "error"
            event["shortLabel"] = "Tool error"
            event["errorText"] = str(payload["error"])[:180]

    return event


def _post_event(relay_url: str, token: str, event: dict[str, Any]) -> None:
    url = f"{_relay_base_url(relay_url)}/api/agent-island/events"
    data = json.dumps(event).encode("utf-8")
    req = urllib.request.Request(url, data=data, method="POST")
    req.add_header("Content-Type", "application/json; charset=utf-8")
    if token:
        req.add_header("Authorization", f"Bearer {token}")
    with urllib.request.urlopen(req, timeout=2.5):
        pass


def _wait_for_decision(relay_url: str, token: str, sid: str, wait_sec: int) -> dict[str, Any] | None:
    encoded_sid = quote(sid, safe="")
    url = f"{_relay_base_url(relay_url)}/api/agent-island/sessions/{encoded_sid}/decision?wait={int(wait_sec)}"
    req = urllib.request.Request(url, method="GET")
    if token:
        req.add_header("Authorization", f"Bearer {token}")
    try:
        with urllib.request.urlopen(req, timeout=wait_sec + 5) as resp:
            data = json.loads(resp.read().decode("utf-8"))
        if isinstance(data, dict) and data.get("decision"):
            return data
    except Exception:
        return None
    return None


def main() -> None:
    parser = argparse.ArgumentParser(description="Emit Antigravity or Claude hook event to Agent Island relay")
    parser.add_argument("--provider", choices=("antigravity", "claude"), required=True)
    parser.add_argument("--tag", choices=("home", "work"), default="home")
    parser.add_argument("--wait-decision", type=int, default=0, help="Seconds to long-poll relay for approve/deny on PreToolUse/PermissionRequest")
    parser.add_argument("--web-url", default="", help="Web deep-link URL template (supports {conversation_id}, {repo})")
    parser.add_argument("--sync", action="store_true", help="Send synchronously (useful for tests)")
    parser.add_argument("--send-payload", action="store_true", help=argparse.SUPPRESS)
    args = parser.parse_args()

    relay_url = os.environ.get("AGENT_ISLAND_RELAY_URL", "").strip()
    token = os.environ.get("AGENT_ISLAND_TOKEN", "").strip()
    env_web_url = os.environ.get(
        "AGENT_ISLAND_AGY_WEB_URL" if args.provider == "antigravity" else "AGENT_ISLAND_CLAUDE_WEB_URL",
        "",
    ).strip()
    web_url = args.web_url.strip() or env_web_url

    if args.send_payload:
        try:
            event = json.loads(sys.stdin.read() or "{}")
            if relay_url:
                _post_event(relay_url, token, event)
        except Exception:
            pass
        return

    try:
        raw = sys.stdin.read()
        payload = json.loads(raw) if raw.strip() else {}
        if not isinstance(payload, dict):
            payload = {}
    except Exception:
        payload = {}

    event_name = str(payload.get("hookEventName") or payload.get("hook_event_name") or "").strip()
    wait_interactive = (
        args.wait_decision > 0
        and bool(relay_url)
        and (event_name == "PermissionRequest" or (args.provider == "antigravity" and event_name == "PreToolUse"))
    )

    if wait_interactive:
        event = _normalize(args.provider, args.tag, payload, web_url=web_url, wait_decision=args.wait_decision)
        record = None
        try:
            _post_event(relay_url, token, event)
            record = _wait_for_decision(relay_url, token, str(event["id"]), args.wait_decision)
        except Exception:
            record = None

        decision = str((record or {}).get("decision") or "").strip().lower()
        if args.provider == "antigravity":
            # Never emit {} on Antigravity PreToolUse — empty decision defaults to "allow".
            if decision == "approve":
                out: dict[str, Any] = {"decision": "allow"}
            elif decision == "deny":
                out = {"decision": "deny", "reason": "Denied from Jeff Launcher"}
            else:
                out = {"decision": "ask", "reason": "Phone approval timed out — review on desktop"}
        else:
            if decision == "approve":
                out = {
                    "hookSpecificOutput": {
                        "hookEventName": "PermissionRequest",
                        "decision": {"behavior": "allow"},
                    }
                }
            elif decision == "deny":
                out = {
                    "hookSpecificOutput": {
                        "hookEventName": "PermissionRequest",
                        "decision": {"behavior": "deny", "message": "Denied from Jeff Launcher"},
                    }
                }
            else:
                out = {}

        sys.stdout.write(json.dumps(out) + "\n")
        sys.stdout.flush()
        return

    if relay_url:
        event = _normalize(args.provider, args.tag, payload, web_url=web_url, wait_decision=0)
        if args.sync:
            try:
                _post_event(relay_url, token, event)
            except Exception:
                pass
        else:
            try:
                proc = subprocess.Popen(
                    [sys.executable, __file__, "--provider", args.provider, "--send-payload"],
                    stdin=subprocess.PIPE,
                    stdout=subprocess.DEVNULL,
                    stderr=subprocess.DEVNULL,
                    start_new_session=True,
                )
                assert proc.stdin is not None
                proc.stdin.write(json.dumps(event).encode("utf-8"))
                proc.stdin.close()
            except Exception:
                pass

    # Always return valid empty JSON so neither Antigravity nor Claude Code blocks or fails.
    sys.stdout.write("{}\n")
    sys.stdout.flush()


if __name__ == "__main__":
    main()
