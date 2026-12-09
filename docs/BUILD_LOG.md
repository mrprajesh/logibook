# LogiBook build log

How much time went into building LogiBook, and how often it was committed and pushed.
Updated with every push, so any session (local or cloud) can carry on from here.

**How time is counted:** a work session runs from the first to the last activity
(messages, builds, commits) with no gap longer than 45 minutes; idle gaps such as overnight
breaks are not counted. Times are local (IST) and approximate to the nearest ~5 minutes.

## Totals

| | |
|---|---|
| Time spent | **≈ 6 h 15 min** over 6 sessions |
| Commits | 51 |
| Pushes to GitHub | 12 |
| Versions | dev builds 0.1 → 0.18, releases 1.0 → 1.1 |

## Sessions

| # | Date | From | To | Duration | What happened |
|---|---|---|---|---|---|
| 1 | 6–7 Dec 2026 | 22:25 | 01:20 | 2 h 55 min | Screen-time tracker, SDK setup, rename to LogiBook, three tabs, whisper.cpp, icons, Android speech, reminder volume and chime, GitHub repo |
| 2 | 7 Dec 2026 | 07:10 | 09:19 | 2 h 09 min | Diary settings and backup, tablet install, calendar reminders and repeats, tab ordering, About, voice clean-up and dictionary, themes, docs (dev builds 0.3 → 0.18), build log |
| 3 | 8 Dec 2026 | 21:58 | 22:25 | 27 min | Release 1.0: signed release APK, top-10 release notes, GitHub Release |
| 4 | 8 Dec 2026 | 23:18 | 23:25 | 7 min | Hardcoded-path check; stopped tracking native build output |
| 5 | 9 Dec 2026 | 02:05 | 02:17 | 12 min | Git status check; how Android app signing works; found the release key is a copy of the debug key |
| 6 | 9 Dec 2026 | 18:12 | 18:37 | 25 min | Google Play prep: own SDK (no more borrowed tools), API 36, 16 KB native alignment, app ID com.ycla.logibook (1.1), Play upload-key build type, privacy policy, store listing and graphics |

## Pushes

| # | When | Up to commit | Version |
|---|---|---|---|
| 1 | 7 Dec 00:38 | `29a375e` | first push (0.1, Android speech default) |
| 2 | 7 Dec 07:15 | `e686aea` | 5-second chime |
| 3 | 7 Dec 07:47 | `9b4fbf5` | diary settings |
| 4 | 7 Dec 08:11 | `98a302a` | 0.5 |
| 5 | 7 Dec 08:13 | `51c7812` | 0.6 |
| 6 | 7 Dec 08:53 | `c00cc01` | 0.15 |
| 7 | 7 Dec 09:12 | `6040367` | 0.18 |
| 8 | 7 Dec 09:19 | `a2beff1` | 0.18 + build log and README stats |
| 9 | 8 Dec 22:21 | `v1.0` | 1.0 first release (GitHub Release with APK) |
| 10 | 8 Dec 23:24 | `9f874c3` | stop tracking native build output |
| 11 | 8 Dec 23:25 | `545f26e` | build log: session split corrected |
| 12 | 9 Dec 18:37 | this push | 1.1 Play-ready build, privacy policy, Play Store kit |
