# jeff-launcher

Personal Kotlin + Jetpack Compose Android launcher tailored for a Samsung Galaxy S26 Ultra.

See [SPEC.md](SPEC.md) for the full design brief, architecture, and answers to the Outlook Work Profile and Dæly widget open questions.

## Key Features
- **Automatic Work / Home switching:** Mon–Fri `07:30–16:30` puts Work apps + Work wallpaper in front; all other times put Home apps + Home wallpaper in front. One-tap manual override with expiry handles long workdays and vacation days.
- **Work Profile aware (non-intrusive):** Detects Android Work Profile apps automatically (with native briefcase badges), supports manual tagging (e.g., WhatsApp Business as Work), never mutes notifications, and shows a calm one-tap prompt after work hours to pause the Work Profile — never pauses automatically.
- **Fixed pages & dock:** Regular app icons in a 4-column manual grid that never reorders itself. Persistent Dock (`Phone`, `Messages`, `Signal`) plus persistent **Dæly Calendar** and **Weather** widget slots across both pages.
- **Left-swipe Personal Briefing (`-1`):** Built for Claude's self-hosted Miniflux briefing artifact (HTML via sandboxed WebView, Markdown in native Compose, or JSON), supporting optional Keystore-encrypted Bearer/Basic auth and local file picking with offline caching.
- **Purposeful search:** Swipe up from the middle to search immediately with keyboard ready. Apps flagged as distracting (Instagram pre-flagged) stay off every page and out of suggestions, while remaining instantly reachable when you type their name.
- **Samsung S26 Ultra safe:** Keeps a configurable right-edge safe zone (`32 dp` default) for Samsung Edge Panel split-screen multitasking and passes S Pen stylus events through untouched.

## Build & Test
```bash
./gradlew testDebugUnitTest assembleDebug
```
Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions (`.github/workflows/android-build.yml`) also builds and uploads `jeff-launcher-debug-apk` on every push to `main`.

## Setup on Galaxy S26 Ultra
1. Install `app-debug.apk` and open **Jeff Launcher**.
2. Open **Settings (gear icon) → Home App → Set** and select **Jeff Launcher** as default (required for pressing Home and for one-tap Work Profile pause).
3. Tap the placeholder **Add Dæly Calendar widget** and **Add Weather widget** slots to bind your widgets.
4. Long-press the **Antigravity** shortcut on the Home page → **Edit shortcut URL** to point it at your home coding setup (opens in Brave).
5. Open **Settings → Personal Briefing** when your Claude + Miniflux artifact URL or synced local file is ready.
6. Open **Settings → Work & Home Wallpapers** to pick distinct Work and Home images.
