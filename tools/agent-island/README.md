# Unified Agent Island Relay & Hooks (Antigravity + Claude Code)

Python 3.12 stdlib-only companion scripts so **both Antigravity and Claude Code** push status, approvals, questions, and **Next Steps** straight into `jeff-launcher`'s **Bottom Thumb** Agent Island.

> **No Antigravity Play Store app required (works anywhere, including Germany / EU).** Antigravity streams directly from lifecycle hooks and opens in Brave (`AGENT_ISLAND_AGY_WEB_URL` or `https://antigravity.google`). Claude works via hooks **and** the Claude Android app.

## 1. Run the relay (over Tailscale / LAN beside Miniflux)

```bash
export AGENT_ISLAND_TOKEN="$(python3 -c 'import secrets; print(secrets.token_urlsafe(32))')"
export AGENT_ISLAND_STATE_FILE="$HOME/.local/share/agent-island/state.json"
mkdir -p "$(dirname "$AGENT_ISLAND_STATE_FILE")"
python3 tools/agent-island/relay.py
```

Endpoints:
- `POST /api/agent-island/events` — receives normalized hook updates from `emit_hook.py`
- `GET  /api/agent-island/state` — polled by `jeff-launcher` (only while screen/launcher is resumed)
- `POST /api/agent-island/sessions/<id>/decision` — sends `approve` / `deny` / `reply` / `run_next` / `retry` from the phone
- `GET  /api/agent-island/sessions/<id>/decision?wait=45` — optional long-poll for interactive hooks
- `POST /api/agent-island/sessions/<id>/dismiss` — clears session from the Island
- `GET  /healthz` — health check (no auth)

In `jeff-launcher` on your Galaxy S26 Ultra:
**Settings → Agent Island (Antigravity + Claude) → Hook Relay (Primary)** → enter your relay base URL (e.g. `https://island.your-tailnet.ts.net`), optional **Antigravity Web URL (opens in Brave)** (defaults to `https://antigravity.google`), and paste `AGENT_ISLAND_TOKEN` (encrypted via Android Keystore AES/GCM in `SecretStore.kt`).

## 2. Wire Antigravity hooks (`~/.gemini/config/hooks.json`)

```json
{
  "agent-island": {
    "SessionStart": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider antigravity" }],
    "PreInvocation": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider antigravity" }],
    "PreToolUse": [
      { "matcher": "run_command", "hooks": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider antigravity --wait-decision 25", "timeout": 35 }] },
      { "matcher": "*", "hooks": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider antigravity" }] }
    ],
    "PostToolUse": [{ "matcher": "*", "hooks": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider antigravity" }] }],
    "Stop": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider antigravity" }]
  }
}
```

- `--wait-decision 25` is optional: when included on Antigravity `PreToolUse`, approving/denying on your phone sends `{"decision": "allow"}` or `{"decision": "deny"}` back synchronously. On timeout or network failure, it safely emits `{"decision": "ask"}` so Antigravity falls back to your desktop prompt — **never** auto-approving.

## 3. Wire Claude Code hooks (`~/.claude/settings.json`)

```json
{
  "hooks": {
    "SessionStart": [{ "hooks": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider claude" }] }],
    "UserPromptSubmit": [{ "hooks": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider claude" }] }],
    "PreToolUse": [{ "hooks": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider claude" }] }],
    "PermissionRequest": [{ "hooks": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider claude --wait-decision 25", "timeout": 35 }] }],
    "Notification": [{ "hooks": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider claude" }] }],
    "Stop": [{ "hooks": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider claude" }] }]
  }
}
```

## 4. Shell environment variables

```bash
export AGENT_ISLAND_RELAY_URL="https://island.your-tailnet.ts.net"
export AGENT_ISLAND_TOKEN="<same-token-as-relay>"
# Optional deep-link template (supports {conversation_id} and {repo})
export AGENT_ISLAND_AGY_WEB_URL="https://antigravity.google"
# Optional: add --tag work to hook commands in work repos
```

Without `--wait-decision`, `emit_hook.py` dispatches in a detached background process with a 2.5s timeout and immediately outputs `{}`, so network glitches never block Antigravity or Claude Code. With `--wait-decision` on Claude `PermissionRequest`, timeouts output `{}` so Claude Code falls back cleanly to the terminal prompt.
