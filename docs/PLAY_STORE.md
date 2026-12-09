# Google Play: listing text and Console answers

Copy-paste material for the Play Console. App ID: `com.ycla.logibook` (permanent).

## Before the first upload

1. Upload key created (`~/keys/logibook-upload.jks`, `upload.*` lines in `local.properties`), backed up off this machine.
2. Signed bundle: `./gradlew bundlePlay` → `app/build/outputs/bundle/play/app-play.aab`.
3. Privacy policy pushed to GitHub, so this URL works:
   `https://github.com/mrprajesh/logibook/blob/main/PRIVACY.md`

## Create app

| Field | Answer |
|---|---|
| App name | LogiBook |
| Default language | English (United States) – en-US |
| App or game | App |
| Free or paid | Free (this can't be changed to paid later) |
| Declarations | Tick Developer Program Policies and US export laws |

## Store listing (Grow users → Store presence → Main store listing)

**App name** (max 30): `LogiBook`

**Short description** (max 80):

> Private screen time, voice diary and voice reminders. Nothing leaves your phone.

**Full description** (max 4000):

> LogiBook is a private, on-device logbook: see where your screen time goes, keep a voice diary,
> and set timers and reminders just by speaking. There are no accounts, no ads and no tracking, and
> the app has no internet permission, so your data stays on your phone.
>
> HOURGLASS: SCREEN TIME
> • Day, week or month view with a top-10 apps chart, daily bars, unlocks and app opens
> • Readable app names, even for apps you have uninstalled
>
> VOICE DIARY
> • Tap the big mic and talk; notes get automatic titles and labels
> • Say "label work" or type #tags; search ranks your labels first
> • Dictate at the cursor to add a sentence anywhere; say "save note" to finish
> • Back up and restore your diary as a file you control
>
> VOICE TIMERS AND REMINDERS
> • "Tea in 10 minutes", "pomodoro", or one tap on a quick timer
> • Calendar reminders: "tomorrow 5 pm", "on Friday evening", "15 October at 6 am"
> • Repeats every day, on weekdays, on chosen days or yearly (great for birthdays)
> • A gentle 5-second chime with your alarm sound, then a quiet note
>
> VOICE THAT WORKS ANYWHERE
> • Android speech by default, or fully offline speech with on-device whisper.cpp
> • Removes filler words (um, uh…) and learns your personal dictionary
>
> PRIVATE BY DESIGN
> • No internet permission, no cloud, no accounts, no ads
> • Cloud backup turned off; your data lives only in the app's private storage
> • Open source: github.com/mrprajesh/logibook

**Graphics** (files in `docs/play/`):

| Asset | Requirement | File |
|---|---|---|
| App icon | 512 × 512 PNG | `docs/play/icon-512.png` |
| Feature graphic | 1024 × 500 PNG/JPG | `docs/play/feature-graphic.png` |
| Phone screenshots | 2–8, aspect ratio at most 2:1 | `docs/play/phone-*.png` |
| 7" and 10" tablet screenshots | Optional, but needed to be featured for tablets | Take later, after the tablet layout fix |

**Category:** Productivity. **Tags:** Productivity, Personal journal (pick what the Console offers).
**Contact details:** an email address is required and shown publicly. Use one you're happy to publish.
Website (optional): `https://github.com/mrprajesh/logibook`

## App content (Policy and programs → App content)

| Section | Answer |
|---|---|
| Privacy policy | `https://github.com/mrprajesh/logibook/blob/main/PRIVACY.md` |
| App access | All functionality is available without any access restrictions |
| Ads | No, my app does not contain ads |
| Content rating | Category: Utility, Productivity, Communication, or Other. Answer No to violence, sexuality, language, drugs and gambling. User-generated content shared with others: No (the diary is private). Expected rating: Everyone / PEGI 3 |
| Target audience | 18 and over (avoids the Families policy requirements) |
| News app | No |
| COVID-19 contact tracing | My app is not a publicly available contact tracing or status app |
| Data safety | See below |
| Government app | No |
| Financial features | My app doesn't provide any financial features |
| Health | My app does not have any health features |
| Advertising ID | No (the app does not use it, and the permission is not in the manifest) |

### Data safety

- Does your app collect or share any of the required user data types? **No**.
  LogiBook has no internet permission, so nothing is transmitted off the device. Play defines
  "collect" as sending data off the device, and data processed only on the device doesn't count.
- The form then skips the encryption and deletion questions, or marks them not applicable.
- Android speech recognition is a system service provided by the phone, not by LogiBook. The
  privacy policy explains it.

### Sensitive permissions (Console asks when the bundle is uploaded)

**Exact alarms (`USE_EXACT_ALARM`)**: choose the core-functionality option for alarms, timers
or calendar reminders. Suggested text:

> LogiBook's Timer tab is a voice timer and calendar-reminder app. Users set countdown timers
> ("tea in 10 minutes") and dated reminders ("tomorrow 5 pm", yearly birthdays) that must ring at
> the exact minute, including in Doze. This is a core, user-facing feature.

**Foreground service (media playback)**: suggested text:

> When a timer or reminder fires, a short foreground service plays the user's alarm sound for
> about 5 seconds so the chime is not cut off by the system, then stops. It runs only while the
> alert is ringing and shows a notification with a Silence action.

Play may ask for a video link that shows this happening. Record the screen while a 1-minute timer
rings, upload it to YouTube as **Unlisted**, and paste the link.

**Usage access (`PACKAGE_USAGE_STATS`)**: no Console form today. The app explains it on first
launch, and the user turns it on in Android settings.

## Testing tracks

- **Internal testing** (start here): up to 100 testers by email, available within minutes, no
  full review. Testing → Internal testing → Create new release → upload `app-play.aab` → add
  release notes → Save → Review → Start rollout. Then on the Testers tab, create an email list,
  and send testers the opt-in link.
- **Play App Signing**: on the first upload, accept "Google-generated app signing key". Your
  upload key stays with you. If it's ever lost, Google can reset it.
- **Production access for a new personal account**: needs a closed test with at least 12 testers
  who stay opted in for 14 days in a row. After that, apply for production in the Dashboard.

## Release notes for the first test build (max 500 characters)

> First Google Play test build. Screen time, voice diary and voice timers and reminders, all on
> your device. Please try a voice note, a 1-minute timer and a reminder for tomorrow, and report
> anything odd.
