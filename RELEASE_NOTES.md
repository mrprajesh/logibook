# LogiBook release notes

What changed in each version, newest first. The version is shown in Settings → About.
Design details: [docs/DESIGN.md](docs/DESIGN.md).

## 1.18
- About's GitHub link opens these release notes.

## 1.17
- About refreshed: full author name, GitHub Releases link, "Made with ❤️ Claude".

## 1.16
- **Light and dark themes:** Settings → Appearance lets you pick System (follows your phone), Light or Dark.

## 1.15
- Timer voice no longer gives up after a few seconds with "Didn't catch that": it keeps listening for up to 12 seconds, tolerates short pauses, and keeps words it already heard.

## 1.14
- **Voice clean-up:** filler words like "um", "uh" and "hmm" are removed from everything you dictate; edit the list in Settings.
- **Personal dictionary:** teach LogiBook words it keeps mishearing, by voice or by typing; corrections apply to every transcript.
- **Whisper microphone:** mic volume slider and noise suppression.

## 1.13
- Dictation goes in at the cursor, so you can add a sentence between two others (or replace selected text).

## 1.12
- Diary search with nothing typed shows as many recent notes as fit the screen.

## 1.11
- Dictation stops by itself after 30 seconds without hearing any words.

## 1.10
- New note opens listening without the keyboard; speak the title or the note; Save and Cancel moved to the top.

## 1.9
- Only timers under an hour show a ticking countdown; longer ones show when they ring.

## 1.8
- Diary backups include `created`, `updated` and `synced` dates for every note.

## 1.7
- App names in HourGlass are readable even for uninstalled apps.

## 1.6
- Tabs order themselves by how often you use them, and the app opens on your favourite.
- Simpler, centred About.

## 1.5
- About links to the source code on GitHub. README screenshots.

## 1.4
- Reminders set for a date or time always show when they ring, not a countdown.

## 1.3
- **Calendar reminders:** dates, weekdays and "in 3 days"; repeats every day, on weekdays, on chosen days or yearly (birthdays at 6:30 AM).
- Confirmation card for far-off reminders, Scheduled list by month, long-press to edit or delete.

## 1.2
- Diary settings: labels, statistics and JSON backup/restore compatible with the Voice Diary web app.
- Reminder volume; reminders chime for 5 seconds and stop by themselves.
- Android speech by default with whisper as the offline fallback. New flat hourglass icon.

## 1.1
- Three tabs: HourGlass, Voice Diary and Timer, with on-device whisper.cpp voice input.

## 1.0
- First version: private, on-device screen-time tracker.
