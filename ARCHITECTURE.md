# SpeakAlert architecture

This guide explains how SpeakAlert is put together, so you can find your way around before
changing it. For build steps see the [README](README.md); for how to submit changes see
[CONTRIBUTING.md](CONTRIBUTING.md).

## Overview

SpeakAlert is a single-module Android app (`:app`) written in Kotlin.

| Concern | Technology |
| --- | --- |
| UI | Jetpack Compose, Material 3, Navigation Compose |
| State | MVVM: one `ViewModel` per screen, exposing Kotlin `Flow`s |
| Storage | Room (reminders, missed inbox), DataStore Preferences (settings) |
| Scheduling | `AlarmManager` exact alarms, WorkManager for boot rescheduling |
| Playback | Media3 ExoPlayer for recordings, Android `TextToSpeech` for text |
| Widgets | `AppWidgetProvider` with `RemoteViews` |

There is no network layer. Reminders, recordings and settings never leave the device, except
through a backup file the user exports themselves.

Dependencies are wired by hand, without a DI framework. `VoiceReminderApp` creates an
`AppContainerImpl` ([data/AppContainer.kt](app/src/main/java/com/ghostgramlabs/speakalert/data/AppContainer.kt)),
which lazily builds the repositories and the `AlarmScheduler`. ViewModels get them through
`AppViewModelProvider`; receivers and services reach them via
`(context.applicationContext as VoiceReminderApp).container`.

## Packages

All paths are under `app/src/main/java/com/ghostgramlabs/speakalert/`.

| Package | Responsibility |
| --- | --- |
| `alarm/` | Scheduling and firing reminders: `AlarmScheduler`, `ReminderAlarmReceiver`, follow-up alarms, notification actions, boot handling, notification channels and the `AlertChannelHealth` check of them (shown in Settings > Reminder check), tone-only player (silent during a phone call, via `util/PhoneCallState`) |
| `audio/` | Recording (`AudioRecorder`), clean-up and enhancement of recordings (`VoiceProcessor`, `AudioEnhancer`), in-app preview playback |
| `data/` | Room database and DAOs, entities, repositories, `SettingsRepository` (DataStore), backup/restore |
| `domain/` | Recurrence model and maths (`RecurrenceUtils`): next occurrence, end rules, summaries |
| `service/` | `ReminderPlaybackService`, the foreground service that speaks a reminder, plus playback timeouts and TTS guards |
| `ui/` | Compose screens: `home`, `addedit`, `details`, `alert` (full-screen lock-screen alert), `settings`, shared `components`, `theme`, `navigation` |
| `widget/` | Quick Reminder and Upcoming Reminders home-screen widgets |
| `util/` | Helpers: dates and time formats, locale, battery-optimisation support, private audio routing, Wear OS detection, logging |

## Data model

The database (`AppDatabase`) has two tables.

Missed entries (`missed_reminders`) are not linked to `reminders` by a foreign key, so whatever
deletes a reminder also deletes its entries (`deleteMissedReminderByReminderId`), and Home hides
and clears entries whose reminder is gone or is a completed one-time reminder
(`isStaleMissedEntry`). `BootRescheduleWorker` reports an overdue one-time reminder only once:
when `lastFiredAt` is at or after its trigger time, it has already fired or been reported.

**`reminders`** ([ReminderEntity](app/src/main/java/com/ghostgramlabs/speakalert/data/model/ReminderEntity.kt)) holds one row per reminder:

- Content: `title`, `reminderText` (spoken by TTS), `audioPath` (a recording or a chosen audio file)
- Timing: `nextTriggerAt` is the next scheduled occurrence. `snoozeUntil`, when set, takes
  priority and is cleared when the snoozed alarm fires, so the recurrence resumes from
  `nextTriggerAt`.
- Recurrence: `recurrenceType` (`NONE`, `DAILY`, `WEEKLY`, `MONTHLY`, `YEARLY`, `CUSTOM`) plus
  `recurrenceJson`, a serialised `RecurrenceModel` with the interval, weekdays, end rule and
  missed policy. Monthly rules use days of the month, the last day, or a weekday by position
  (`DAY_OF_WEEK`: first to fourth or last, such as the last Thursday). New fields are added with
  defaults, so stored JSON needs no database migration. The localized "Last Thursday" phrase
  reads ordinals per grammatical gender from each locale's `weekday_gender` array.
- State: `isCompleted`, `completedAt`, `lastFiredAt`
- Follow-up check: `followUpCheckMinutes`, `pendingFollowUpAt`, `followUpFireCount`

**`missed_reminders`** ([MissedReminderEntity](app/src/main/java/com/ghostgramlabs/speakalert/data/model/MissedReminderEntity.kt))
is the Missed inbox: one row each time an occurrence was not delivered on time.

Schema changes need a new `Migration` in `AppDatabase` and a version bump. The database falls
back to a destructive rebuild when no migration path exists, which would wipe users' reminders,
so always add the migration.

Settings (playback, quiet hours, snooze length, language, theme and so on) live in DataStore
and are read through `SettingsRepository`. Colors for Home's card buttons are stored as
`CardButtonColor` keys and provided to the UI through `LocalCardActionColors`, resolved to the
light or dark shade in `MainActivity`. "Allow snooze" is the exception: it lives in
SharedPreferences (`SnoozePreferences`), like Extra-reliable reminders, because the notifications
and the lock-screen alert that hide Snooze are built synchronously. "Week starts on"
(`WeekStartPreferences`) is stored the same way; a chosen day makes `shouldUseSystemDatePicker`
pick the platform date dialog, the only one whose first weekday can be set.

Every in-app time picker goes through `AppTimePickerDialog`. A full-width button under the picker
switches between the clock dial (`TimePicker`) and scroll wheels (`WheelTimePicker`), because the
dial's numbers sit close together and are easy to mis-tap. The choice is kept in
SharedPreferences (`TimeEntryPreferences`) and is also the "Time picker" option in Settings >
Language & appearance, so "Reset settings to defaults" returns it to the clock. Where the window
is too short for the dial only the wheels show (three rows), with no switch. Material's
`TimeInput` text fields are deliberately not used: in material3 1.1 a tap does not select a filled
field, Backspace jumps fields and out-of-range digits are silently dropped. `WheelTimePicker` is a
snapping `LazyColumn` per wheel (hour and minute loop) using the locale's digits (`NumberFormat`)
and AM/PM words (`DateFormatSymbols`), with AM/PM first where the locale's pattern starts with it
(Japanese, Korean, Chinese); each wheel is one TalkBack-adjustable control. Locales with
non-Latin digits use the platform clock dialog (`shouldUseSystemDateTimePickers`), whose dial can
show those digits; with wheels chosen, `SystemTimePickerDialog` shows `AppTimePickerDialog` in
wheels-only mode instead, and its button switches back to the platform clock.

The dialog's saved `hour`/`minute` are the only source of truth. The dial's `TimePickerState` is
rebuilt from them whenever the dial appears and copies each change back, so a time survives a
rotation that swaps dial for wheels (portrait to landscape). The dialog is capped at 560dp wide:
uncapped, the full-width wheel band makes the window as wide as the display, and in landscape on
a phone with a camera hole Android shifts that window sideways, off the screen edge. The flags
that open date and time pickers use `rememberSaveable`, so an open picker survives rotation.
Home's reschedule chain is the exception: it holds a `ReminderEntity`, which cannot be saved.

"Reset settings to defaults" (Settings, Backup & restore) calls
`SettingsRepository.resetToDefaults()`, which removes the keys in `USER_SETTING_KEYS` so every
flow falls back to its declared default, then resets the SharedPreferences settings above and,
if Extra-reliable reminders was on, reschedules reminders without it. App bookkeeping (first-run
prompts, release notes, rating pacing, boot guard), an active pause, the app language and
reminders are kept. Add any new user-facing DataStore key to `USER_SETTING_KEYS`.

## Life of a reminder

```
 Add/Edit screen ──save──▶ ReminderRepository (Room)
                                │
                                ▼
                    AlarmScheduler.schedule()
              AlarmManager.setExactAndAllowWhileIdle
                                │  at trigger time
                                ▼
                     ReminderAlarmReceiver
     ┌──────────────┬───────────┴────────────┬───────────────────┐
     ▼              ▼                        ▼                   ▼
 quiet hours /   late recurring         on time              follow-up
 paused          (missed policy)                             check due
 → Missed inbox  → Missed inbox,     → notification and     → re-alert,
                   + "missed" notice   ReminderPlaybackService   schedule next
                                       (voice or TTS) or         check
                                       ToneAlertPlayer
                                │
                                ▼
          advance recurrence (RecurrenceUtils) and schedule the next alarm
```

### 1. Scheduling

`AndroidAlarmScheduler` sets an exact `RTC_WAKEUP` alarm whose `PendingIntent` targets
`ReminderAlarmReceiver`, using the reminder ID as the request code. If the user has denied the
exact-alarm permission (Android 12+), it falls back to an inexact alarm. Follow-up checks use a
separate request-code range (`FollowUpAlarmScheduler`), so they never replace the main alarm.

### 2. Firing

[ReminderAlarmReceiver](app/src/main/java/com/ghostgramlabs/speakalert/alarm/ReminderAlarmReceiver.kt)
holds most of the delivery rules. In order, it:

1. Loads the reminder and ignores duplicate fires for an occurrence that already fired.
2. Checks quiet hours and the user's temporary pause. A suppressed reminder goes to the Missed
   inbox, and its recurrence still advances.
3. Decides whether the alarm is late. The grace window is 60 seconds for minute or hour
   intervals and 5 minutes for calendar repeats; one-time reminders are always shown. A late
   recurring reminder follows its missed policy, which `MissedPolicyResolver` works out (a stored
   `SKIP_TO_NEXT` is often just the model default, so the app-wide default can override it).
   Both policies log the occurrence to the Missed inbox; `FIRE_ON_RESUME` also shows a
   "missed" notification. The boot worker and the details screen use the same resolver.
4. On time: posts the notification (full-screen when the system allows it) and either starts
   `ReminderPlaybackService` for voice or TTS autoplay, or starts `ToneAlertPlayer` in tone-only
   mode.
5. Advances the recurrence with `RecurrenceUtils`, or ends it when its end rule is met, and
   schedules the next alarm. One-time reminders stay active until the user taps Done or
   Dismiss.
6. Schedules the next follow-up check if one is configured.

The full-screen alert (`ReminderAlertActivity`, shown when "Lock-screen full-screen alert" is on
and Android grants full-screen access) stacks bell, words and buttons in portrait. The bell's
rings are sized to the space left, so they stay circles. In landscape below 480dp of height it
uses two panes instead: the words on the left, the buttons on the right, and no bell. Stacked,
the words were squeezed into a strip that showed only the dateline.

Notification buttons (Done, Snooze, Play, Stop) are handled by `ReminderActionReceiver`.
When the user deals with a reminder in the app instead, `ReminderAlertNotifications` clears its
alert: on Done or delete (`onResolved`), on opening it or Home coming to the front (`onSeen`,
`onAppOpened`; skipped while it is still sounding or with "Keep notification until done"), and on
saving an edit (`onRescheduled`). Cancelling from code never fires the delete intent, so none of
these marks anything Done.

### 3. Playback

[ReminderPlaybackService](app/src/main/java/com/ghostgramlabs/speakalert/service/ReminderPlaybackService.kt)
is a `mediaPlayback` foreground service. It plays the recording with ExoPlayer or speaks the
text with TTS, optionally looping until a timeout, and requests transient audio focus. Between
loop repeats, [LoopGap](app/src/main/java/com/ghostgramlabs/speakalert/service/LoopGap.kt) waits
the "Pause between repeats" setting (0 = back-to-back); a new request, replay or stop cancels the
pending repeat, and audio focus is held through the pause. Tone-only alerts ignore it. By default
it uses the alarm stream. With private playback on, it uses the media stream, or the earpiece
(voice-call stream) when the proximity sensor says the phone is at the user's ear.

All `TextToSpeech` calls run on a dedicated single thread. The engine can block for seconds,
and calling it on the main thread caused ANRs.

The voice is picked per reminder from `TtsLanguageSupport.candidateLocales` (text language,
device language, English, ordered by the "Spoken language" setting). An engine can report a
language as available and select a default voice whose data was never downloaded (Google's
engine does this for Japanese), then fail at synthesis. A failed utterance is therefore retried
with another voice of the same language from `TtsLanguageSupport.nextVoice` (up to three
offline voices, then one network voice), then with the next candidate language, then the
engine's own default. The engine's "not installed" voice flag only orders that list; it is not
reliable enough to exclude a voice. If nothing can speak, `ToneAlertPlayer` sounds the alarm
tone for a minute so the reminder is still heard; private playback skips the tone. The same
`speechUnavailable()` path covers a phone with no working engine at all (initialisation fails,
or never completes within 20 s), which budget phones and some regional builds ship with; those
cases used to stop the service silently. Previews have no reminder id and just stop.

`TtsVoiceCheck` answers the same question ahead of time: it synthesises one word to a file,
silently, with the default voice and then the alternatives, and reports working / alternative
voice / not working / no engine. Settings shows it for the "Spoken language" choice
(`SpokenVoiceCheck`). The reminder editor runs it too (`TypedReminderVoiceWarning`) for a typed
reminder that will be read aloud (no recording or audio file attached), in the language the
service would pick for that text, rechecked when that language changes and when the screen
resumes. It shows nothing while checking or when the voice works; otherwise it explains that the
reminder will sound the alarm tone and suggests recording instead. Its download button sends
`ACTION_INSTALL_TTS_DATA` to the engine, falling back to the system text-to-speech settings;
with no engine at all it opens Google's free speech engine (`com.google.android.tts`) on Play.

### 4. Reboot and clock changes

Alarms do not survive a reboot. `BootReceiver` handles `BOOT_COMPLETED` and `TIMEZONE_CHANGED`
by enqueuing `BootRescheduleWorker`. It does not listen for a clock change (`TIME_SET`) on
purpose: RTC alarms follow the wall clock, so Android re-evaluates them itself and rings any that
became due; the worker would report those as missed at the same moment, and phones send
`TIME_SET` for every automatic network-time correction. (Older versions declared a
`TIME_CHANGED` action in the manifest, which is not a real broadcast and never fired.) Android 15 forbids starting a
`mediaPlayback` foreground service from a boot broadcast, so the worker:

- reschedules future reminders normally, and
- handles reminders that came due while the phone was off inline: it adds them to the Missed
  inbox and schedules their next occurrence instead of firing them immediately.

On Android 15+, the receiver also skips autoplay for the first two minutes after boot.

## Backup format

`ReminderBackupManager` exports active reminders to a ZIP file containing `backup.json` (enums
stored by name so the format survives refactors) and an `audio/` entry per recording. On import,
past one-time reminders are skipped, past recurring ones are moved to their next occurrence, and
exact duplicates of existing reminders are skipped. Keep the format backwards compatible: older
backups must still import.

## Localisation

User-facing text belongs in `res/values/strings.xml`, with translations in `res/values-<code>/`
(currently ar, bn, de, el, es, fr, in (Indonesian), hi, ja, ml, pt-rBR, ru, ta, te, tr, vi). Arabic is right-to-left; use
`RtlMirror` and start/end rather than left/right. The in-app language picker uses
`AppCompatDelegate.setApplicationLocales`.

The spotlight tours (`ui/components/SpotlightTour.kt`): Home's one-step tip on the add button,
and the Add Reminder tour. Both keep their text in
`res/values*/tour.xml`. A screen tags elements with `Modifier.spotlightTarget(state, key)`, and
`SpotlightTour` dims the screen, cuts out the current target, scrolls it into view and points at it.
Mark the scrolling container with `Modifier.spotlightViewport(state, scrollState)` (before
`verticalScroll`) so each target is centred, leaving room for the tip card. Targets record their
unclipped position (`positionInRoot` + size): `boundsInRoot` is clipped to the screen, so a target
below the fold would report an empty box. The ring is clamped to the visible area inside the
system bars.
Steps whose target is not composed (a section hidden in Settings) are skipped. Whether each has
run is the `home_tour_shown` and `add_reminder_tour_shown` preferences: app bookkeeping, so
"Reset settings" keeps them, and Help turns both back off to show the tours again. An absent
`home_tour_shown` falls back to `add_reminder_tour_shown`, so people who already used the app
are not shown the Home tip after an update.

Help (`HelpDialog`): eight questions (`help_q1..8_title/_body`), one open at a time, each
scrolled into view when opened. Every Settings section, setting, button and tab named in an
answer is passed in as a format argument from its own string (`set_section_ringing`,
`set_tone_only`, `notif_action_done`, `home_filter_missed`, …), so the answer always matches
the label on screen in every language and follows any rename.

Voice-enhancement tip: with enhancement off, every take shows `QuietRecordingHintCard`, which
can switch the enhancement on for the next take. `AddEditViewModel` keeps the loudest level
polled during a take; a peak that is real but under `QUIET_PEAK_THRESHOLD` (3000 of 32767) gets
the firmer "sounds quiet" wording, which ignores "Don't show again"
(`voice_enhancement_tip_dismissed`). A take with no level at all is a capture problem, not a
quiet one.

Alert signals (`alarm/AlertSignals.kt`): strong vibration (alarm usage) and a blinking torch.
`ReminderAlarmReceiver` starts them when the alert notification is posted, whatever plays; they
stop wherever `ToneAlertPlayer.stop()` is called for a user action (Done, Snooze, Silence,
playing or opening the reminder), but not when `ReminderPlaybackService.start` stops the tone,
since autoplay calls that. A time limit (the loop timeout, at most 10 minutes) ends them.

Tap sounds (`util/TapSound.kt`): Compose buttons never play the system click the way classic
views do, so `Modifier.tapSounds()` watches taps without consuming them and clicks when a child
consumed the finger's lift and nothing was dragged. Dialogs, sheets and menus are separate
windows, so each new `ModalBottomSheet`, `AlertDialog`, `DatePickerDialog`, `DropdownMenu` or
`Dialog` needs `Modifier.tapSounds()` on its own content, as the app's root `Surface` has. It
uses `AudioManager.playSoundEffect(FX_KEY_CLICK, volume)`, which follows the in-app switch
rather than the phone's Touch sounds setting.

## Testing

Unit tests in `app/src/test` run on the JVM with JUnit 4, Mockito and coroutines-test, and
mirror the main package layout. Recurrence maths, missed-reminder rules, playback timeouts and
backup import are the most heavily tested areas; add tests there when you change them.

```bash
./gradlew testDebugUnitTest
```

Alarm timing, notifications and audio routing depend on the device and Android version, and
JVM tests cannot cover them. Run the manual checks in
[docs/REMINDER_RELIABILITY_TEST_PLAN.md](docs/REMINDER_RELIABILITY_TEST_PLAN.md) before a release.

## Debugging

`FileLogger` traces the alarm path (scheduling, firing, missed decisions, playback) and can
write the trace to a log file in Downloads. Debug builds also expose extra options in Settings
(`BuildConfig.SHOW_DEBUG_OPTIONS`).

## Other directories

| Path | Contents |
| --- | --- |
| `docs/` | The product website, published by GitHub Pages at ghostgramlabs.com/SpeakAlert |
| `store/` | Play Store listing text, screenshots, icons and promo material. `store/play-listing/<Play language code>/` holds the title, short and full description for each of the 18 store languages, with target search terms in `keywords.json` |
| `tools/icon/` | `make_icon.py`, which generates every launcher, store and website icon |
| `tools/store/` | Scripts that compose store screenshots and the promo video from raw captures. `play_listing.py` checks the store listings (length limits, keywords), compares them with Google Play, and uploads them through the Google Play Developer API (a dry run unless `--commit` is passed). `compose_play_screenshots.py` builds the English Play screenshots (`store/screenshots-play/en-US`) from emulator captures in `store/screenshots-raw-play` (phone frame on a gradient, heading from the captions file). `localize_screenshots.py` redraws the heading of the live English Play screenshots (`store/screenshots-play/en-US`) in every store language from `store/screenshot-captions.json` and uploads them |
