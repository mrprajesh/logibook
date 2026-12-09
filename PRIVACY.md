# LogiBook privacy policy

Last updated: 9 December 2026

LogiBook is a personal logbook for Android: screen time, a voice diary, and voice timers and
reminders. It is built to keep everything on your device.

## The short version

- LogiBook does not collect, send or sell any of your data.
- The app has no internet permission, so it cannot send anything anywhere itself.
- There are no accounts, ads, analytics or tracking.
- Your data stays in the app's private storage on your device until you delete it.

## What the app stores on your device

| Data | Why | Where |
|---|---|---|
| App usage times (which apps you used, when, for how long, unlocks) | To show your screen time in HourGlass | The app's private database |
| Diary notes and labels | Your Voice Diary | The app's private database |
| Timers and reminders | To ring at the right time | The app's private database |
| Settings, filler words and personal dictionary | To remember your choices | The app's private storage |
| Speech models you import (optional) | For offline voice typing with whisper.cpp | The app's private storage |

Android's cloud backup and device-to-device transfer are turned off for LogiBook, so this data is
not copied to Google Drive or a new phone. Uninstalling the app deletes it.

## Permissions and why they are needed

- **Usage access** (`PACKAGE_USAGE_STATS`): reads app usage history from Android to show your
  screen time. You turn this on yourself in Android settings. The data is only read and stored on
  your device.
- **Microphone** (`RECORD_AUDIO`): for voice notes, timers and reminders. Audio is used only while
  you are dictating and is not saved.
- **Notifications, alarms and exact alarms**: to ring timers and reminders on time.
- **Foreground service (media playback)**: to play the reminder chime while it rings.
- **Run at startup**: to reschedule your reminders after the phone restarts.
- **Installed apps (launcher list)**: to show app names and icons in your screen-time chart.

## Voice recognition

LogiBook offers two ways to turn your speech into text:

1. **On-device whisper.cpp** (optional): runs entirely on your device. Audio never leaves it.
2. **Android speech recognition** (the default): LogiBook asks your phone's built-in speech
   service, usually provided by Google, to transcribe what you say. That service is part of
   Android, not of LogiBook. Depending on your phone and settings, it may process audio on the
   device or send it to its provider's servers, under that provider's own privacy policy. To keep
   audio fully on the device, choose "whisper only" in LogiBook's voice settings, or turn on offline
   speech recognition in your phone's settings.

## Backups you make

Diary backup files are created only when you choose to save or copy one. Where they go, such as a
folder, an email or a cloud drive, is up to you.

## Children

LogiBook is not directed at children and collects no data from anyone.

## Changes

If this policy changes, the new version will be published at this address with a new date.

## Contact

Questions or concerns: open an issue at https://github.com/mrprajesh/logibook/issues
