# Unified Agent Island (Antigravity + Claude) — Experience Contract

> **Owner:** Sally (`🎨`, UX Designer)  
> **Target Device:** Samsung Galaxy S26 Ultra (6.9" AMOLED, One UI 8+ / Android 16+, S Pen, Edge Panel)  
> **Status:** Confirmed Default (`Bottom Thumb`) · Unified Prototype & Native Android Build  
> **Architecture:** Single `AgentSession` model fed by Pipe A (Primary: `~/.gemini/config/hooks.json` + `~/.claude/settings.json` → unified self-hosted Tailscale relay in `tools/agent-island/`, no Antigravity Play Store app required) and/or Pipe B (Read-only `NotificationListenerService` for `com.anthropic.claude`, Brave/Chrome/WebAPK Antigravity Web Push, and `com.google.android.apps.antigravity` if installed)

---

## 1. Intent & Anti-Clutter Contract

Bring **both Antigravity and Claude Code / Claude** prompt responses, blocking approvals/questions, and actionable **Next Steps** front and center in one quiet, thumb-reachable surface on the Galaxy S26 Ultra — honoring `jeff-launcher`'s core rule: *"nothing pulls you in without a task."*

- **Zero Idle Footprint:** When neither Antigravity nor Claude has an active or un-dismissed session, the Island collapses completely to `0 dp` (bare camera dot on Top Cutout; zero gap on Bottom Thumb and Top Glance).
- **Zero Muscle-Memory Shift:** Expanding, collapsing, switching, or dismissing sessions **never** reorders, removes, or shifts pinned Work, Home, or Dock icons.
- **Quiet by Default:** Never auto-expands, never steals focus while typing, never plays sounds, and never mutes or cancels Android notifications.

---

## 2. Three Placement Modes (`Bottom Thumb` Default)

All three modes share the exact same underlying session state and expanded sheet. Switch anytime in **Settings → Agent Island (Antigravity + Claude)**.

| Mode | Anchor & Footprint | Collapsed Glance | Expansion Motion | Best For |
| :--- | :--- | :--- | :--- | :--- |
| **Bottom Thumb** (`bottom-thumb`, **Default**) | `40 dp` frosted-glass pill inside Layer 3, directly above the end-of-work prompt / `ModeControlBar` | Status dot + provider pill (`AGY` / `Claude`) + repo + one-line summary/next step + `+N` badge + inline CTA (`Review` / `Reply` / `Fix` / `Open`) | Expands **upward** as a scrimmed bottom sheet anchored above the navigation bar | One-handed thumb reach on the 6.9" S26 Ultra |
| **Top Cutout** (`top-cutout`) | `25–28 dp` AMOLED capsule (`#05070C`, status-tinted hairline border) centered over the camera punch-hole cutout | Status dot + provider mark + repo + crisp 1–2 word status + `+N` badge. **0 dp stolen** from Dæly Calendar, Weather, or grids. | Expands smoothly **downward** as a floating sheet under the status bar | Magic Island look with maximum vertical grid room |
| **Top Glance** (`top-glance`) | `40 dp` frosted-glass bar at the top of Layer 2, right above Dæly Calendar | Status dot + provider pill (`AGY` / `Claude`) + repo + one-line summary/next step + inline CTA | Expands **downward** from the top | Scanning full next-step text at arm's length without tapping first |

### Briefing (`-1`) & Vertical Clearance
- Swiping left to Personal Briefing (`-1`) slides and fades the Island cleanly off-screen alongside Layers 2 & 3 so reading stays distraction-free.
- On Pages 1 & 2, dynamic overlay measurement (`onSizeChanged`) guarantees fixed grids always clear both the top widget strip and the bottom thumb cluster — even when **Bottom Thumb** stacks above the *Work hours ended · Pause work profile* prompt on the 3-row Home grid.

---

## 3. Unified Provider & Status Language (`Theme.kt` Tokens)

### Provider Identification
- **Antigravity (`AGY`)** — Sky Blue `#6EA8FF` (`AntigravityContainer` / `AntigravityBorder`)
- **Claude (`Claude`)** — Terracotta `#D97757` (`ClaudeContainer` / `ClaudeBorder`, matching the Work-page Claude icon)

### Shared Priority Queue Across Both Agents
Concurrent sessions from both providers are sorted deterministically by **human attention needed**:

1. **`needs_you` — Approval or Question** · Amber `#F4B266` (`WarningContainer` / `WarningBorder` / `WarningText`) · Gentle breathing dot.
2. **`error` — Failed / Stalled** · Coral `#F87171` (`ErrorContainer` / `ErrorBorder` / `ErrorText`) · Solid dot.
3. **`done` — Ready / Next Steps** · Emerald `#5ED4A8` (`DoneContainer` / `DoneBorder` / `DoneText`) · Solid dot.
4. **`running` — In Progress** · Sky Blue `#6EA8FF` · Gentle breathing dot + `Step X/Y` counter.

### Expanded Island Sheet Anatomy
1. **Handle & Header:** Collapse grab bar, `Agent Island` title, active source badge (`AGY Hooks · devbox`, `Claude Code · devbox`, `AGY Web`, `Claude Mobile`), and `✕` close button.
2. **Stale / Offline Relay Banner *(conditional)*:** Amber inline strip (`Relay offline · showing cached state`) with one-tap `Retry` whenever the hook relay cannot be reached. Cached sessions remain usable.
3. **Multi-Session Switcher Tabs *(hidden when ≤1 session active)*:** Compact priority-sorted pills showing status dot + provider accent dot/badge + repo name.
4. **Session Identity & Prompt Recap:** Repo name, provider pill (`AGY` / `Claude`), Work/Home tag pill, model + relative timestamp, status chip, quoted prompt line, and 2–3 line latest response summary.
5. **State-Specific Action Core:**
   - **`needs_you` (`approval`):** Monospace command/tool block, **`Approve`**, **`Deny`**, and safety note: *"Falls back to desktop (`ask`) on timeout — never auto-approves."*
   - **`needs_you` (`question`):** One-tap choice pills + inline quick-reply box and **Send** button.
   - **`done` (`next steps`):** Numbered, checkable **Next Steps** list with one-tap **`Run ▸`** trigger per step (copies the step to the clipboard for one-paste continuation in Antigravity Web and queues it through the relay when connected).
   - **`running`:** Determinate progress bar (`Step X of Y`), current tool label, and compact step trail.
   - **`error`:** Scoped error detail box + **`Retry step`** button.
6. **Footer:** Provider-aware action button (**`Open Antigravity Web ↗`** — or `Open in Antigravity ↗` if native app is ever installed — vs. **`Open in Claude ↗`** / `Open Claude Web ↗`) + **`Dismiss`** (clears from Island only — never cancels or mutes Android notifications).

---

## 4. Two Input Pipes, One Relay Schema

| Layer | Antigravity | Claude Code / Claude | Shared in `jeff-launcher` |
| :--- | :--- | :--- | :--- |
| **Pipe A (Primary — zero Play Store app required)** | `~/.gemini/config/hooks.json` (`SessionStart`, `PreInvocation`, `PreToolUse` with optional `--wait-decision 25` failing safe to `"ask"`, `PostToolUse`, `Stop` + `transcriptPath`) | `~/.claude/settings.json` (`SessionStart`, `UserPromptSubmit`, `PreToolUse`, `PermissionRequest` with optional `--wait-decision 25`, `Notification`, `Stop` + `transcript_path`) | `tools/agent-island/emit_hook.py` normalizes both into one JSON schema (incl. optional `deepLinkUrl` via `AGENT_ISLAND_AGY_WEB_URL`) and POSTs to `tools/agent-island/relay.py` (`POST /api/agent-island/events`); Android reads `GET /api/agent-island/state` with Bearer token in `SecretStore.kt` |
| **Pipe B (Optional, on-device, read-only)** | Brave / Chrome / Samsung Internet / WebAPK Web Push notifications titled/tagged `Antigravity` (plus `com.google.android.apps.antigravity` if ever installed) | `com.anthropic.claude` (response / completion notifications) | Single read-only `AgentNotificationListenerService` (never mutes or cancels notifications) |

---

## 5. Edge-State Matrix

| State / Scenario | Behavior |
| :--- | :--- |
| **Idle / Empty (0 active sessions)** | Complete `0 dp` collapse across all three placements. |
| **Multiple active repos (mixed AGY + Claude)** | Pill shows top-priority session + `+N` badge; sheet shows priority-sorted switcher tabs. |
| **Left-swipe to Briefing (`-1`)** | Island slides/fades off-screen with Layers 2 & 3. |
| **After Work (`16:35`) + End-of-Work prompt** | Bottom Thumb pill stacks cleanly above *Work hours ended · Pause work profile*. |
| **Mode-awareness toggle** | `All sessions` by default. `Match Work / Home mode` filters background `running`/`done` items to active mode while always letting `needs_you` break through. |
| **Offline / Stale Hook Relay** | Shows cached sessions with inline amber banner + `Retry`. Never blocks launcher pages. |
| **Missing Notification Access (Pipe A)** | Read-only status row in Settings with one tap to open Notification Listener settings. |
| **Dismiss vs. New Update** | Dismissing hides that session until a newer `updatedAtEpochMillis` event arrives from the same session ID. |

---

## 6. Policy & Hardware Invariants (`AGENTS.md`)

- **Never** mute notifications or auto-pause the Android Work Profile.
- **Never** intercept `TOOL_TYPE_STYLUS` / `TOOL_TYPE_ERASER` pointer events or block the right bezel (`edgeSafeZoneDp`, default `32 dp`) with gesture exclusions.
- **Never** store Hook Relay Bearer tokens in plaintext DataStore — route exclusively through Android Keystore AES/GCM in `data/prefs/SecretStore.kt` (no `androidx.security:security-crypto`).
- **Always** keep fixed manual Work, Home, and Dock page ordering.
