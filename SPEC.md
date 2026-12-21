# Jeff Launcher Specification (Samsung Galaxy S26 Ultra)

## Goals
1. Replace Google Discover on the left-swipe (`-1`) panel with the owner's personal briefing (Claude artifact built from self-hosted Miniflux feeds).
2. Switch the front page and wallpaper automatically between **Work** (Mon–Fri `07:30–16:30`) and **Home** (all other times, weekends, vacation days).
3. Keep phone use purposeful without adding friction, nag delays, or confirmation prompts.

## Architecture Summary
- **Platform:** Native Kotlin + Jetpack Compose (`minSdk 31`, `targetSdk 35`, `compileSdk 35`).
- **3-Page Pager:**
  - Page `0` (`-1`): Personal Briefing (`SAMPLE` preview, `URL` with optional Keystore-encrypted Bearer/Basic auth, or `LOCAL_FILE` via SAF picker). Supports HTML (sandboxed `WebView`), Markdown (native Compose), and JSON. Offline-cached.
  - Page `1`: Active mode front page (Work apps in Work mode; Home apps in Home mode).
  - Page `2`: Secondary page (Home apps in Work mode; Work apps in Home mode).
- **Persistent Regions on Pages 1 & 2:**
  - Top Mode Control Bar (one-tap manual override with expiry presets + quiet end-of-work prompt to pause the Work Profile after `16:30` Mon–Fri — never pauses automatically).
  - Always-visible **Dæly Calendar** and **Weather** `AppWidgetHost` slots (single host view instance per widget; slides away only on Page `0`).
  - Bottom Dock: Phone, Messages (SMS), Signal.
- **Multi-Profile Disambiguation:** Every app is keyed by `(userSerialNumber, packageName, activityName)` so Work Profile Chrome/Slack never collide with personal copies. Manual Work/Home tagging supports personal-profile work apps like **WhatsApp Business**.
- **Search & Distraction Policy:** Swiping up from the middle of Page 1/2 opens search immediately with the keyboard ready. `com.instagram.android` (and any user-flagged app) is pinned to no page and excluded from usage suggestions and the initial empty list, while remaining instantaneously reachable by typing.
- **Samsung Compatibility:**
  - Right bezel (`32 dp` default, configurable `16–56 dp`) is never consumed or blocked with gesture exclusions, keeping Samsung Edge Panel & drag-to-split working.
  - Stylus (`TOOL_TYPE_STYLUS` / `TOOL_TYPE_ERASER`) events pass through untouched for S Pen Air Command and Quick Notes.

## Open Questions — Research Answers

### 1. Can the launcher read the Outlook calendar on a company-managed Work Profile?
- **Usually blocked by default on Intune / Android Enterprise Work Profiles.** Cross-profile calendar access only works if company IT explicitly enables the **Connected work and personal apps** policy and the company's calendar app permits bridging.
- **Fallback built into Jeff Launcher:** Timed manual overrides (`+1h`, `+2h`, `End of today`, `Next workday`, `Next Monday`) always work on their own without any calendar access. Vacation detection is an optional stretch feature supporting personal `CalendarContract` calendars and an optional private ICS URL (with RFC 5545 parsing).

### 2. Does Dæly expose a widget or calendar data for vacation days?
- **Dæly (`net.daely.familyplannerapp`)** is the companion app for the Dæly family wall calendar (Google, Apple, and Outlook calendars can be synced into Dæly). Dæly added Android/iOS widgets to its roadmap (Sep 2026); once installed on your S26 Ultra, any widget Dæly publishes appears at the top of Jeff Launcher's **Pick Home Calendar Widget** dialog automatically.
- Dæly does not publish a documented third-party Android `ContentProvider` API for reading events directly. If you also sync the underlying family/vacation calendar (Google/Apple/Nextcloud/ICS) to Android's calendar provider or expose a private ICS link, Jeff Launcher's optional **Vacation detection** setting can read those days off directly.
