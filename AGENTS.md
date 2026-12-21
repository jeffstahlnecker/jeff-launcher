<!-- bmad:context -->
<!-- Verified 2026-12-21 against 1f9cfb5. Managed by bmad-project-context; edits inside this block are replaced on refresh. Keep anything you want preserved outside the markers. -->

## jeff-launcher

Personal native Android home-screen launcher for a Samsung Galaxy S26 Ultra. Kotlin 2.0.21, Jetpack Compose (BOM 2024.10.01), DataStore + kotlinx.serialization, AGP 8.5.2, Gradle 8.8 (`minSdk 31`, `compileSdk 35`, `targetSdk 35`, JDK 21 / JVM target 17). Product brief lives in `SPEC.md`; BMad planning output and tickets live in `_bmad-output/`.

## Policy

- Never mute notifications or auto-pause the Android Work Profile — show only the dismissible one-tap prompt after work hours end (`ModeEngine.kt`).
- Never intercept `TOOL_TYPE_STYLUS` / `TOOL_TYPE_ERASER` events or block the right bezel (`edgeSafeZoneDp`, default `32 dp`) with gesture exclusions — keep Samsung Edge Panel split-screen and S Pen Air Command intact.
- Never store briefing Bearer tokens or Basic passwords in plaintext DataStore — route them exclusively through Android Keystore AES/GCM in `data/prefs/SecretStore.kt`.
- Never place distraction-flagged apps (pre-seeded `com.instagram.android`) on a page or in search suggestions; keep them instantly reachable when typed.

## Where things are

- Mode schedule, overrides, vacation fallback, end-of-work prompt: `app/src/main/java/dev/jeffstahlnecker/launcher/domain/mode/ModeEngine.kt`
- Search & suggestion exclusions: `app/src/main/java/dev/jeffstahlnecker/launcher/domain/search/AppSearchEngine.kt`
- First-run Dock, Work, and Home seeding: `app/src/main/java/dev/jeffstahlnecker/launcher/data/seed/DefaultLayoutSeeder.kt`
- Multi-profile app catalog, icons, quiet mode: `app/src/main/java/dev/jeffstahlnecker/launcher/data/apps/AppRepository.kt`
- 3-page pager, persistent Dæly/Weather widgets, dock, right-edge guard: `app/src/main/java/dev/jeffstahlnecker/launcher/ui/home/LauncherRoot.kt`
- Left-swipe briefing (`-1`): `app/src/main/java/dev/jeffstahlnecker/launcher/ui/briefing/BriefingScreen.kt` and `data/briefing/BriefingRepository.kt`
- Continued BMad workflow: use `bmad-agent-po` (Sofia) for initiatives/epics/stories under `_bmad-output/`, `bmad-build` for implementing stories or changes, and `bmad-code-review` / `bmad-retrospective` for validation.

## Running and verifying

- Build and run all unit tests with `./gradlew testDebugUnitTest assembleDebug --no-daemon` (CI workflow `.github/workflows/android-build.yml` runs the same command without `--no-daemon` on JDK 21).
- Debug APK outputs to `app/build/outputs/apk/debug/app-debug.apk`.
- Pure domain/parser tests live under `app/src/test/java/dev/jeffstahlnecker/launcher/` and run on JVM without an emulator.

## Conventions that differ from defaults

- Always identify apps by `AppKey(packageName, activityName, userSerialNumber)` via `.serialized()`, never by `packageName` alone — Work Profile and personal copies (Chrome, Slack) share package names.
- Keep fixed manual page ordering; never reorder pinned Work, Home, or Dock icons by usage count.
- Render the Dæly Calendar and Weather `AppWidgetHostView` strip once above Pages 1 & 2 (sliding off-screen only on Page 0 Briefing) and detach any prior parent in `WidgetHostController.getOrCreateHostView` — attaching one host view to two parents crashes.
- `UserManager.requestQuietModeEnabled` throws `SecurityException` unless set as default Home launcher; always return `Result` and surface a prompt to set the default Home app.

## Known pitfalls

- In `IcsParser.kt`, RFC 5545 line unfolding removes the single leading whitespace folding indicator after CRLF; folded spaces must be represented as two leading spaces in fixtures (`IcsParserTest.kt`).
- Do not add `androidx.security:security-crypto`; use the direct Android Keystore helper in `SecretStore.kt`.
- AGP 8.5.2 logs a benign warning about `compileSdk = 35` (tested up to 34); builds and tests pass cleanly against SDK 35.

<!-- /bmad:context -->
