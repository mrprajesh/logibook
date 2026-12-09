# LogiBook

<p align="center">
  <img src="docs/screenshots/hourglass.png" width="260" alt="HourGlass tab: screen time with top-10 apps donut">
  <img src="docs/screenshots/diary.png" width="260" alt="Voice Diary tab: big mic and search">
  <img src="docs/screenshots/timer.png" width="260" alt="Timer tab: big mic, quick timers and reminders">
</p>

A private, on-device personal logbook for Android: screen time, a voice diary, and voice timers and calendar reminders. Nothing leaves the device.

**Download:** [LogiBook 1.0 APK](https://github.com/mrprajesh/logibook/releases/latest) · What's new: [RELEASE_NOTES.md](RELEASE_NOTES.md) · Design and change log: [docs/DESIGN.md](docs/DESIGN.md) · Time spent: [docs/BUILD_LOG.md](docs/BUILD_LOG.md)

## Features

**HourGlass (screen time)**
- Day, week or month view with a top-10 apps donut, daily bars, unlocks and app opens.
- Days before install can be filled with simulated data, always marked `*` and never saved.
- Readable app names, even for apps you've since uninstalled.

**Voice Diary**
- Native port of the Voice Diary web app: auto titles, `#labels` or "label work", auto labels, ranked search.
- Opens listening; speak the title or the note, and dictation goes in at the cursor. Say "save note" to finish.
- Diary settings: searchable labels (add, rename, delete), statistics, and JSON backup/restore in the web app's format (`created`, `updated`, `synced` per note).

**Timer and reminders**
- Countdown timers ("tea in 10 minutes", "pomodoro"); only timers under an hour show a ticking countdown.
- Calendar reminders: "tomorrow 5 pm", "on Friday evening", "15 October 2027 at 6 am", "in 3 days".
- Repeats: every day, weekdays, chosen weekdays, yearly (birthdays and anniversaries default to 6:30 AM).
- Chimes for 5 seconds with the phone's alarm sound at your chosen volume, then leaves a quiet note. Long-press a reminder to edit or delete it.

**Voice everywhere**
- Android speech by default, with on-device [whisper.cpp](https://github.com/ggml-org/whisper.cpp) as the offline fallback (or "whisper only").
- Voice clean-up: removes filler words (um, uh, hmm… editable) and applies a personal dictionary of misheard words, which you can teach by voice.
- Whisper microphone options: mic volume and noise suppression.

**General**
- Light and dark themes: follows your phone by default, or pick one in Settings → Appearance.
- Tabs order themselves by how often you use them; the app opens on your most-used tab.
- Local only: no `INTERNET` permission, backups disabled, data in the app's private SQLite database.

## Build stats

Built with Claude Code by Rajesh Pandian Muniasamy.

| Time spent | Sessions | Commits | Pushes | Versions |
|---|---|---|---|---|
| ≈ 6 h 15 min | 6 | 51 | 12 | 0.1 → 0.18, 1.0 → 1.1 |

Details per session and push: [docs/BUILD_LOG.md](docs/BUILD_LOG.md).

## Whisper models

Models are not bundled: in Settings → Voice model pick one, let the browser download it, then tap Import. Models are kept in the app's private storage (`files/models`). For a debug build you can also copy one in from a PC:

```bash
adb push ggml-base.en.bin /data/local/tmp/
adb shell "run-as com.ycla.logibook mkdir -p files/models"
adb shell "run-as com.ycla.logibook cp /data/local/tmp/ggml-base.en.bin files/models/"
adb shell rm /data/local/tmp/ggml-base.en.bin
```

## Screen time

Logs daily foreground app usage **on the device only**.

- Reads foreground sessions from `UsageStatsManager.queryEvents`.
- Stores everything in a local SQLite database (Room, `logibook.db`).
- Keeps daily aggregates up to date with WorkManager background workers.
- No cloud sync and no outbound traffic: `INTERNET` is removed from the merged manifest, and backup and device transfer are disabled.

## Build

Open the folder in Android Studio (Ladybug or newer) and run the `app` configuration. Studio adds the Gradle wrapper jar if it's missing. From the command line, with Gradle 8.10+ installed:

```bash
gradle wrapper && ./gradlew :app:assembleDebug :app:testDebugUnitTest
```

Requirements: minSdk 29, targetSdk 36, JDK 17+, and a whisper.cpp checkout. From the Android SDK: platform 36, build-tools 36.0.0, NDK 28.2.13676358 and CMake 3.31.6 (`sdkmanager "platforms;android-36" "build-tools;36.0.0" "ndk;28.2.13676358" "cmake;3.31.6"`). Machine paths go in `local.properties`:

```
sdk.dir=/path/to/Android/Sdk
whisper.dir=/path/to/whisper.cpp
```

On first launch, tap **Open usage access settings** and turn the app on.

## How it works

| Piece | File | Role |
|---|---|---|
| Event reader | `usage/UsageEventReader.kt` | Maps `ACTIVITY_RESUMED` / `ACTIVITY_PAUSED` / `SCREEN_NON_INTERACTIVE` / `KEYGUARD_SHOWN` / `DEVICE_SHUTDOWN` to plain events |
| Session builder | `usage/SessionBuilder.kt` | Pure Kotlin: rebuilds sessions per package, handles in-app activity hand-offs, merges gaps under 2 s, splits at local midnight |
| Repository | `usage/UsageRepository.kt` | Cursor-based incremental ingest, upserts sessions, rebuilds aggregates for the days that changed |
| Ingest worker | `work/UsageIngestWorker.kt` | Runs hourly |
| Rollup worker | `work/DailyRollupWorker.kt` | Runs daily at about 00:20: final ingest, marks past days `finalized`, prunes raw sessions only if `RAW_RETENTION_DAYS` is set |

### Database schema

- `usage_sessions(package_name, start_ts, end_ts, duration_ms, day)`, PK `(package_name, start_ts)`. Raw sessions, kept forever (set `RAW_RETENTION_DAYS` to prune).
- `daily_app_usage(day, package_name, total_ms, session_count, first_used_ts, last_used_ts)`. Per-app daily aggregates, kept forever.
- `daily_totals(day, total_ms, app_count, session_count, finalized, updated_at)`. Device-wide daily aggregates, kept forever.
- `ingest_state(key, value)`. Holds the event cursor.

### Incremental ingest

The cursor stores the last processed time. If an app is still in the foreground when a run ends, that session is written up to "now" and the cursor stops at its start. The next run reads it again and extends the same row, because rows are keyed by package and start time. This makes ingest idempotent, so overlapping windows never double-count.

The default launcher is left out of totals. On the first run, the app backfills whatever history Android still keeps, usually about 7 days.

## Verifying it stays local

```bash
./gradlew :app:processDebugMainManifest && grep -c INTERNET app/build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml
```

This should print `0`.
