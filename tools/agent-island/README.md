# Unified Agent Island Relay & Hooks (Antigravity + Claude Code)

Python 3.12 stdlib-only companion scripts so **both Antigravity and Claude Code** push status, approvals, questions, and **Next Steps** straight into `jeff-launcher`'s **Bottom Thumb** Agent Island.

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
**Settings → Agent Island (Antigravity + Claude)** → enter your relay base URL (e.g. `https://island.your-tailnet.ts.net`) and paste `AGENT_ISLAND_TOKEN` (encrypted via Android Keystore AES/GCM in `SecretStore.kt`).

## 2. Wire Antigravity hooks (`~/.gemini/config/hooks.json`)

```json
{
  "agent-island": {
    "SessionStart": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider antigravity" }],
    "PreInvocation": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider antigravity" }],
    "PreToolUse": [{ "matcher": "*", "hooks": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider antigravity" }] }],
    "PostToolUse": [{ "matcher": "*", "hooks": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider antigravity" }] }],
    "Stop": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider antigravity" }]
  }
}
```

## 3. Wire Claude Code hooks (`~/.claude/settings.json`)

```json
{
  "hooks": {
    "SessionStart": [{ "hooks": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider claude" }] }],
    "UserPromptSubmit": [{ "hooks": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider claude" }] }],
    "PreToolUse": [{ "hooks": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider claude" }] }],
    "PermissionRequest": [{ "hooks": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider claude" }] }],
    "Notification": [{ "hooks": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider claude" }] }],
    "Stop": [{ "hooks": [{ "type": "command", "command": "python3 /path/to/jeff-launcher/tools/agent-island/emit_hook.py --provider claude" }] }]
  }
}
```

Export `AGENT_ISLAND_RELAY_URL` and `AGENT_ISLAND_TOKEN` in your shell profile (add `--tag work` for work-tagged repos).
`emit_hook.py` dispatches in a detached background process with a 2.5s timeout and always outputs `{}`, so network glitches never block Antigravity or Claude Code.
