# LogiBook release notes

What changed in each version, newest first. The version is shown in Settings → About.
Design details: [docs/DESIGN.md](docs/DESIGN.md).

## 1.1 (9 December 2026)

- **Ready for Google Play:** built for Android 16, with the on-device voice engine updated to work on newer phones that use 16 KB memory pages. No change to features.
- **New app ID (`com.ycla.logibook`):** 1.1 installs as a new app next to 1.0 instead of updating it. To keep your diary, use Diary settings → Backup in the old app, then Restore in the new one, and uninstall the old one.

## 1.0 — first release (8 December 2026)

LogiBook is a private, on-device logbook for Android: screen time, a voice diary, and voice timers
and reminders. Nothing leaves your phone.

**Top 10 features**

1. **HourGlass screen time:** see your day, week or month at a glance, with a top-10 apps donut, daily bars, unlocks and app opens.
2. **Private by design:** no internet permission, no cloud, backups off; everything stays in the app's own database on your phone.
3. **Voice Diary:** tap the big mic and talk. Notes get automatic titles and labels (say "label work" or type #tags), and search ranks your labels first.
4. **Natural dictation:** speak the title or the note, add a sentence anywhere by placing the cursor, say "save note" to finish; listening stops after 30 seconds of silence.
5. **Diary backup and restore:** save or copy a JSON backup (with created, updated and synced dates) that also works with the Voice Diary web app; searchable labels and statistics.
6. **Voice timers:** "tea in 10 minutes", "pomodoro", or a quick-timer chip; short timers count down live.
7. **Calendar reminders:** "tomorrow 5 pm", "on Friday evening", "15 October 2027 at 6 am", with repeats every day, on weekdays, on chosen days or yearly (birthdays at 6:30 AM).
8. **Gentle alerts:** a 5-second chime with your phone's alarm sound at the volume you choose, then a quiet note; long-press any reminder to edit or delete it.
9. **Voice that works anywhere:** Android speech by default, on-device whisper.cpp when offline, plus filler-word removal (um, uh…) and a personal dictionary you can teach by voice.
10. **Made to fit you:** light and dark themes, tabs that order themselves by how often you use them, and layouts that work on phones and tablets.

**Install:** download `LogiBook-1.0.apk` from the GitHub release and open it (allow your browser or Files app to install apps). It updates over earlier builds without losing data.

## Development builds (before 1.0)

These test builds were shown in the app as 1.0–1.18 at the time.

### 0.18
- About's GitHub link opens these release notes.

### 0.17
- About refreshed: full author name, GitHub Releases link, "Made with ❤️ Claude".

### 0.16
- **Light and dark themes:** Settings → Appearance lets you pick System (follows your phone), Light or Dark.

### 0.15
- Timer voice no longer gives up after a few seconds with "Didn't catch that": it keeps listening for up to 12 seconds, tolerates short pauses, and keeps words it already heard.

### 0.14
- **Voice clean-up:** filler words like "um", "uh" and "hmm" are removed from everything you dictate; edit the list in Settings.
- **Personal dictionary:** teach LogiBook words it keeps mishearing, by voice or by typing; corrections apply to every transcript.
- **Whisper microphone:** mic volume slider and noise suppression.

### 0.13
- Dictation goes in at the cursor, so you can add a sentence between two others (or replace selected text).

### 0.12
- Diary search with nothing typed shows as many recent notes as fit the screen.

### 0.11
- Dictation stops by itself after 30 seconds without hearing any words.

### 0.10
- New note opens listening without the keyboard; speak the title or the note; Save and Cancel moved to the top.

### 0.9
- Only timers under an hour show a ticking countdown; longer ones show when they ring.

### 0.8
- Diary backups include `created`, `updated` and `synced` dates for every note.

### 0.7
- App names in HourGlass are readable even for uninstalled apps.

### 0.6
- Tabs order themselves by how often you use them, and the app opens on your favourite.
- Simpler, centred About.

### 0.5
- About links to the source code on GitHub. README screenshots.

### 0.4
- Reminders set for a date or time always show when they ring, not a countdown.

### 0.3
- **Calendar reminders:** dates, weekdays and "in 3 days"; repeats every day, on weekdays, on chosen days or yearly (birthdays at 6:30 AM).
- Confirmation card for far-off reminders, Scheduled list by month, long-press to edit or delete.

### 0.2
- Diary settings: labels, statistics and JSON backup/restore compatible with the Voice Diary web app.
- Reminder volume; reminders chime for 5 seconds and stop by themselves.
- Android speech by default with whisper as the offline fallback. New flat hourglass icon.

### 0.1
- Three tabs: HourGlass, Voice Diary and Timer, with on-device whisper.cpp voice input.

### 0.0
- First version: private, on-device screen-time tracker.
