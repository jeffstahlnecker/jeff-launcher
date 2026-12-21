# Antigravity Agent Island — Experience Contract

> **Owner:** Sally (`🎨`, UX Designer)  
> **Target Device:** Samsung Galaxy S26 Ultra (6.9" AMOLED, One UI 8+ / Android 16+, S Pen, Edge Panel)  
> **Status:** Draft UX Plan & Interactive Prototype Ready (`preview/index.html`)  
> **Related Architecture:** Unified `AgentSessionState` fed by Pipe A (`NotificationListenerService` for `com.google.android.apps.antigravity`) and/or Pipe B (`~/.gemini/config/hooks.json` → self-hosted Tailscale relay)

---

## 1. Intent & Anti-Clutter Contract

Bring Antigravity prompt responses, blocking approvals/questions, and actionable **Next Steps** front and center on the Galaxy S26 Ultra — inspired by macOS Magic Island / Claude Island — while honoring `jeff-launcher`'s core rule: *"nothing pulls you in without a task."*

- **Zero Idle Footprint:** When no Antigravity session is active (or all sessions have been dismissed), the Island collapses completely to `0 dp`:
  - **Top Cutout** returns to the bare camera punch-hole dot.
  - **Top Glance** and **Bottom Thumb** hide completely with zero leftover gap or placeholder banner.
- **Zero Muscle-Memory Shift:** Expanding, collapsing, switching, or dismissing sessions **never** reorders, removes, or shifts pinned Work, Home, or Dock icons.
- **Quiet by Default:** Never auto-expands over your work, never steals focus while typing, never plays sounds, and never mutates or cancels Android notifications.

---

## 2. Three Placement Modes (All Live in Prototype)

All three modes share the exact same underlying session state and expanded sheet. Switch between them in **Settings → Antigravity Agent Island** (and test live in the GitHub Pages prototype).

| Mode | Anchor & Footprint | Collapsed Glance | Expansion Motion | Best For |
| :--- | :--- | :--- | :--- | :--- |
| **Top Cutout** (`top-cutout`, Default) | `25–28 dp` AMOLED capsule (`#05070C`, status-tinted hairline border) centered over the camera cutout inside the status bar | Status dot + repo name + crisp 2–3 word state (`Approve push`, `3 next steps`, `Step 3/5`) + `+N` count pill. **0 dp stolen** from Dæly Calendar, Weather, or grids. | Expands smoothly **downward** as a scrimmed floating sheet anchored under the status bar | True Magic Island look; zero vertical space cost above Dæly Calendar |
| **Top Glance** (`top-glance`) | `44 dp` frosted-glass bar at the top of Layer 2, right above Dæly Calendar | Status dot + repo + one-line summary/next step + inline primary CTA (`Approve` / `Reply` / `Open`). Compacts Dæly Calendar slightly to 2 visible events while active so the 3-row Home grid keeps breathing room. | Expands **downward** from the top | Scanning full next-step text at arm's length without tapping first |
| **Bottom Thumb** (`bottom-thumb`) | `40 dp` frosted-glass pill inside Layer 3, directly above the end-of-work prompt / `ModeControlBar` | Status dot + repo + one-line summary/next step + `+N` count pill + inline CTA | Expands **upward** as a scrimmed bottom sheet anchored above the navigation bar | One-handed thumb reach on the 6.9" S26 Ultra |

### Status Bar Safety (`top-cutout`)
- Inside the status bar row, the capsule caps its width (`max-width: 214 dp` in prototype; dynamically bounded between clock + Work badge on the left and 5G/Wi-Fi/battery on the right on device) so system icons never wrap or collide.
- When `state.page === 0` (Personal Briefing), the Top Cutout capsule, Top Glance card, and Bottom Thumb pill all fade/slide out cleanly with Layers 2 & 3 so reading remains distraction-free.

---

## 3. Visual Hierarchy & Status Language (`Theme.kt` Tokens)

Multiple concurrent sessions are always sorted deterministically by **human attention needed** (never randomly or alphabetically):

1. **`needs_you` — Approval or Question** · Amber `#F4B266` (`WarnBg` / `WarnBorder` / `WarnText`) · Gentle breathing pulse dot. Always rises to the front so blocking work is never hidden behind a finished task.
2. **`error` — Failed / Stalled** · Coral `#F87171` (`Danger`) · Solid dot.
3. **`done` — Ready / Next Steps** · Emerald `#5ED4A8` (`HomeAccent`) · Solid dot. Pulls concrete next actions straight to the surface.
4. **`running` — In Progress** · Sky Blue `#6EA8FF` (`WorkAccent`) · Gentle breathing pulse dot + `Step X/Y` counter.

### Expanded Island Sheet Anatomy
1. **Handle & Header:** Collapse grab bar, `Antigravity Island` title, active source chip (`Hooks · devbox` or `Mobile · Cloud`), and `✕` close button.
2. **Stale / Offline Banner *(conditional)*:** Amber inline strip (`Relay offline · showing cached state`) with one-tap `Retry` whenever the hook relay cannot be reached. Never blocks the launcher or hides cached next steps.
3. **Multi-Session Switcher Tabs *(hidden when ≤1 session active)*:** Horizontal row of compact rounded tabs sorted by priority, each displaying status dot + repo name.
4. **Session Identity & Prompt Recap:** Repo name, Work/Home tag pill, model + relative timestamp, status chip, quoted prompt line, and a concise 2–3 line latest response summary.
5. **State-Specific Action Core:**
   - **`needs_you` (`approval`):** Monospace command/tool preview block, primary **`Approve`** button, secondary **`Deny`** button, and subtle safety note: *"Falls back to terminal in 45s — never auto-approves."*
   - **`needs_you` (`question`):** One-tap choice pills for structured options plus an inline quick-reply text input and **Send** button.
   - **`done` (`next steps`):** Numbered, checkable **Next Steps** list so you can mark items done directly from your phone, each with a one-tap **`Run ▸`** action to kick off or queue that step.
   - **`running`:** Determinate progress bar (`Step 3 of 5`), active tool badge (e.g., `Extracting Confluence milestones`), and compact step trail.
   - **`error`:** Scoped error detail box + one-tap **`Retry step`** button.
6. **Footer:** **`Open in Antigravity`** (deep-links to Antigravity Mobile or Remote Control in Brave) and **`Dismiss`** (clears the session from the Island only — never cancels or mutes Android notifications).

---

## 4. Edge-State Matrix

| State / Scenario | Behavior |
| :--- | :--- |
| **Idle / Empty (0 active sessions)** | Complete `0 dp` collapse. Bare camera punch-hole dot on Top Cutout; Top Glance & Bottom Thumb hidden. |
| **Multiple active repos (2–4+)** | Pill shows top-priority session + `+N` badge. Tapping opens switcher tabs in priority order. |
| **Left-swipe to Briefing (`-1`)** | Island slides/fades off-screen alongside Layers 2 & 3 so personal reading stays uncluttered. |
| **After Work (`16:35`) + End-of-Work prompt** | Bottom Thumb pill stacks cleanly above the dismissible `Work hours ended · Pause work profile` prompt — neither hides or triggers the other. |
| **Mode-awareness filter** | `All sessions` by default. Optional toggle `Match Work/Home mode` filters background `running`/`done` sessions to match the active mode while letting `needs_you` break through. |
| **Offline / Stale Hook Relay** | Shows cached session state with an inline amber banner + `Retry` inside the expanded sheet. Launcher pages remain instant. |
| **Missing Notification Access (Pipe A)** | Non-intrusive status row in Settings explains that Notification Access is **read-only** (never mutes notifications) with a single button to open Android settings. |
| **Lock Screen — Samsung Now Bar** | Optional Android 16 / One UI 8+ **Live Update** ongoing notification mirrors the highest-priority active session in Samsung's lock-screen Now Bar pill; tapping unlocks straight into the expanded Island sheet. |

---

## 5. Policy & Hardware Invariants (`AGENTS.md`)

- **Never** mute notifications or auto-pause the Android Work Profile.
- **Never** intercept `TOOL_TYPE_STYLUS` / `TOOL_TYPE_ERASER` pointer events or register gesture exclusions inside the right bezel (`edgeSafeZoneDp`, default `32 dp`) — Samsung Edge Panel split-screen and S Pen Air Command stay completely untouched.
- **Never** store Hook Relay Bearer tokens or Basic passwords in plaintext DataStore — route exclusively through Android Keystore AES/GCM in `data/prefs/SecretStore.kt`.
- **Single UI Contract:** Compose UI reads one unified `AgentSessionState` list so Pipe A (`NotificationListenerService` for `com.google.android.apps.antigravity`) and Pipe B (`~/.gemini/config/hooks.json` → self-hosted Tailscale relay) can ship incrementally or run together without UI churn.

---

## 6. Interactive Prototype Checklist

Open the live prototype (`https://jeffstahlnecker.github.io/jeff-launcher/`) and test:
1. Toggle **Top Cutout** vs. **Top Glance** vs. **Bottom Thumb** to feel thumb reach vs. screen density on a Galaxy S26 Ultra.
2. Tap the pill on **Needs Approval** (`jeff-launcher`), inspect the command block, and tap **Approve** to watch it flip into checkable **Next Steps**.
3. Switch presets to **Agent Question**, **Running (3/5)**, **Error**, and **Idle (0 dp)**.
4. Toggle **Simulate offline relay** inside the expanded sheet and check **Lock Screen (Now Bar)** to preview One UI 8+ lock-screen continuity.
5. Swipe left to **Briefing (-1)** and confirm the Island clears completely out of your reading view.
