# LogiBook — Design and change log

LogiBook is a private, local-only Android app with three tabs: **HourGlass** (screen time),
**Voice Diary** (a native port of the Voice Diary web app) and **Timer** (spoken timers and
calendar reminders). Nothing leaves the phone: the app has no internet permission, backups are
disabled, and diary backups are files you save yourself.

## Change log (newest first)

Versions 0.0–0.18 were development builds (shown in the app as 1.0–1.18 at the time); 1.0 is the first release.

Each feature or fix bumps the version shown in Settings → About and gets a line here, a user-facing entry in [RELEASE_NOTES.md](../RELEASE_NOTES.md), and a README update when it's significant.

- **v1.1 (9 Dec 2026):** Ready for Google Play: targets Android 16 (API 36), native whisper library aligned to 16 KB pages, Android Gradle plugin 8.10.1, NDK r28c and CMake 3.31.6 from a self-contained SDK. App ID changed from `app.logibook` to `com.ycla.logibook` (permanent on Play), so 1.1 installs as a new app next to older builds; code namespace stays `app.logibook`. New `play` build type (`./gradlew bundlePlay`) signs with a separate Play upload key; sideloaded APKs keep the original key.
- **v1.0 (8 Dec 2026):** First release. Signed release build (optimised, not debuggable) published as a GitHub Release with the APK; it uses the original signing key, so it updates existing installs without losing data. RELEASE_NOTES.md lists the top 10 features.
- **v0.18 (7 Dec 2026):** About's GitHub link opens RELEASE_NOTES.md in the repo (there are no GitHub Releases).
- **v0.17 (7 Dec 2026):** About shows the author's full name (linked to the website, no "Author:" label), GitHub links to the Releases page, and "Made with ❤️ Claude".
- **v0.16 (7 Dec 2026):** Appearance setting: System (default, follows the phone), Light or Dark, applied instantly including the system bars.
- **v0.15 (7 Dec 2026):** Timer voice is more patient: it keeps listening for up to 12 seconds instead of giving up on the first miss, allows short pauses mid-phrase, and keeps words Google showed live even when it ends with "no match" (Diary too).
- **v0.14 (7 Dec 2026):** Voice clean-up in Settings: an editable filler-word list (um, uh, hmm…) removed from all dictation, and a personal dictionary of misheard words (teach one by voice, edit or delete) applied to every transcript and given to the recognizers as hints. Whisper microphone options: mic volume slider and noise suppression with a noise gate.
- **v0.13 (7 Dec 2026):** Dictation goes in at the cursor (or replaces selected text) in the New note and Edit note boxes, so you can add a sentence between two others; with no cursor placed it still adds to the end.
- **v0.12 (7 Dec 2026):** An empty diary search shows as many recent notes as fit the screen (at least 3; about 3-4 on a phone, more on a tablet) instead of the last 2.
- **v0.11 (7 Dec 2026):** Dictation stops by itself after 30 seconds without hearing any words (Android speech and whisper), instead of listening forever.
- **v0.10 (7 Dec 2026):** New note opens listening without the keyboard. Voice goes into the field marked "voice goes here" (Note by default; tap Title or its mic to speak the title, then voice moves to the note). Save and Cancel moved to the top; shorter note box.
- **v0.9 (7 Dec 2026):** Countdowns only for timers under an hour; longer timers show when they ring ("Today · 3:40 PM · in 2 h").
- **v0.8 (7 Dec 2026):** Every note in a diary backup carries `created`, `updated` (null if never edited) and `synced` (when it was last backed up), in milliseconds like the web app. Notes remember their sync date.
- **v0.7 (7 Dec 2026):** App names in HourGlass no longer fall back to raw package ids: names are looked up for uninstalled apps too, remembered once seen, and otherwise tidied ("com.linkedin.android" → "Linkedin").
- **v0.6 (7 Dec 2026):** Tabs are ordered by how often you open them (recent use counts most) and the app opens on the most-used one; the order only changes at app start. Settings has a switch and Reset. About is shorter and centred: name, version, author and GitHub links.
- **v0.5 (7 Dec 2026):** About links to the source code on GitHub (github.com/mrprajesh/logibook). README shows screenshots of the three tabs.
- **v0.4 (7 Dec 2026):** Only countdown timers tick. Reminders set for a date or clock time always show when they ring ("Tomorrow · 6:30 AM · in 22 h"), even within 24 hours.
- **v0.3 (7 Dec 2026):** Calendar reminders. Say dates ("tomorrow 5 pm", "on Friday evening", "15 October 2027 at 6 am", "in 3 days") and repeats (every day, weekdays, chosen weekdays, yearly; birthdays and anniversaries repeat yearly at 6:30 AM). Reminders more than a day away show a date instead of a countdown, a confirmation card asks for a missing title or day, a Scheduled list groups later reminders by month, and long-press opens Edit/Delete.
- **v0.2 (7 Dec 2026):** Diary settings with exactly Labels (searchable, add/rename/delete, long-press), Statistics (top 5 labels) and Backup (JSON in the web app's format: save/copy, restore from file or pasted text). Reminder volume slider; reminders chime for 5 seconds and stop by themselves. Android speech is the default voice engine with whisper.cpp as the offline fallback. Flat sunset hourglass icon.
- **v0.1 (6 Dec 2026):** Three tabs: HourGlass with Day/Week/Month, top-10 donut, unlocks and app opens (simulated days marked `*`); Voice Diary port; voice Timer with the phone's alarm sound; on-device whisper.cpp with an in-app model picker.
- **v0.0 (6 Dec 2026):** Screen-time tracker: foreground sessions from UsageStatsManager stored in local SQLite, hourly and daily WorkManager aggregation, no network access.

## To do (later)

Ideas agreed but not built yet.

1. **Suggested filler words:** keep a local log of raw dictation (last ~500 or 30 days, switch to turn off, Clear history) and suggest fillers from it: hum/vowel sounds (mm, uhh, erm) and habit words you overuse ("basically", "you know"), each with a count and an example. Tap + to add to the list or × to dismiss; nothing is added automatically.
2. **Dictionary suggestions** from the same log: words you often correct right after dictating.
3. **Timer edit:** long-press a countdown timer to change its title and time left (−1 / +1 / +5 / +10 min) or restart it, instead of the date-and-time editor.
4. **Demo GIF or video** of the three tabs for the README.
5. **Declutter the Timer tab:** bring it to the Voice Diary's clean style (big mic and a short hint first; quick chips, typed input and the scheduled list kept out of the way until needed).
6. **Tablet layout:** on tablet screens the HourGlass tracker's app icons look too small, text runs too wide, and there are large gaps and empty space. Fix after the API 36 update (cap content width, scale icons, tighten spacing).

## Principles

- Local only: no `INTERNET` permission; data stays in the app's private SQLite database.
- Voice: Android's recognizer by default; whisper.cpp on the phone when offline or chosen.
- Diary backups use the Voice Diary JSON format so they move between the web app and LogiBook.
