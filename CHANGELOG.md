# Changelog

User-facing changes to SpeakAlert, newest first. Version numbers match the Google Play release
(`versionName` in `app/build.gradle.kts`).

## 2.0.60 - 2026-12-15

- The app is now in Latvian (Latviešu), asked for by a user: every screen, the Quick start, the
  tour and Help. Choose it in Settings > Language & appearance, or let it follow the phone. The
  Play listing is in Latvian too. Translations are machine-drafted and not yet checked by a
  native speaker.
- What's new has one card for people coming from 2.0.59: the new language.
- New Play Store screenshots of the current app (alert screen, Home, the editor, monthly
  "last Thursday" repeats, Missed, strong vibration and flash settings, the widget and the
  notification), with headings in all 18 store languages.

## 2.0.59 - 2026-12-13

- The first time you open the app, a tip points at the add button on Home, so the Add Reminder
  tour is easy to find. People who already used the app do not see it. Help > "Replay tips"
  shows both again.
- New: Settings > Language & appearance > Tap sounds plays a click when you tap a button or
  option (suggested by a user). Off by default; silent when the phone is on silent or vibrate.
- After you record, a tip under the recorder says "Experimental voice enhancement" can make
  recordings louder and clearer, names where it is in Settings, and can turn it on in place.
  A recording that came out quiet says so more firmly. Shown only while the enhancement is off;
  the everyday tip has "Don't show again".
- New, for people who may not hear a reminder (Settings > When a reminder rings, each off by
  default): "Strong vibration" vibrates hard on repeat, and "Flash the light" blinks the camera
  flashlight, until Done, Snooze or Silence (at most 10 minutes). Each previews for 3 seconds
  when turned on.
- Help is simpler: 18 long sections are now 8 plain questions ("How do I make a reminder?",
  "My reminder was late, silent or missed. What can I do?", …). Tap one to open its short
  answer; only one is open at a time. Answers name the exact Settings section for each option,
  and cover the new hearing options. Old technical notes were removed.
- Quick start now says to tap the mic button on Home (it said "+", which is not on screen).
- On a new reminder, tapping the words "Tap to record a voice reminder" starts recording too, not
  only the round mic.
- The "Voice enhancement is on" note is smaller: a close mark beside the text instead of its own row.

## 2.0.58 - 2026-12-10

- Typed reminders warn when the phone cannot read them aloud. If there is no voice for the
  message's language, or no text-to-speech at all (common on budget phones), a note under the
  message says so, offers a button to download the voice or get Google's free speech engine,
  and suggests recording your voice instead. Before, the only hint was deep in Settings.
- A typed reminder on a phone with no working text-to-speech now sounds the alarm tone instead
  of staying silent. The tone already played when a voice failed; a missing or broken speech
  engine stopped without any sound.

## 2.0.57 - 2026-12-09

- The lock-screen alert works in landscape. Turned sideways, it showed only "Text reminder" and
  the time: the reminder's own words were scrolled out of sight, and the rings around the bell
  were squashed into ovals. Landscape now puts the words, in large type, beside the buttons.
  In portrait the rings stay round on short screens too.
- 2.0.56 never reached Google Play, so this is the release that brings it (and 2.0.54 and
  2.0.55) to Play users.

## 2.0.56 - 2026-12-09

- The time picker can show scroll wheels for hour, minute and AM/PM instead of the clock dial,
  whose numbers sit close together and made it easy to pick the wrong time (suggested by a user).
  A large "Use scroll wheels instead" / "Use the clock instead" button in the picker switches
  between them, and Settings > Language & appearance > Time picker sets the same choice. It is
  remembered until changed. The wheels snap to exact values, show each language's own digits and
  AM/PM words (Arabic, Bengali, Japanese and so on), and follow the 24-hour setting. Short screens
  such as landscape show the wheels instead of Material's typed fields, which could ignore digits
  or silently turn minute 60 into 0.
- Turning the phone no longer closes an open date or time picker. Before, every picker except
  Home's reschedule closed on rotation and the time being chosen was lost. Now the picker stays
  open with that time, and a time set on the clock carries over to the wheels shown in landscape
  and back.
- The time picker no longer runs off the edge of the screen in landscape on phones with a camera
  hole (seen on Android 16). It is capped at the standard dialog width and stays centred.
- The What's new sheet introduces the scroll wheels. Play users are still on 2.0.53, so it
  keeps the "Deleted reminders stay gone" card, and the release notes still list the 2.0.54 and
  2.0.55 changes.

## 2.0.55 - 2026-12-08

- The New reminder tour highlights each step properly. "Choose when" ran under the navigation
  bar and covered the whole schedule card, and the ring around Save went past the screen edges.
  Steps further down the page were measured as empty while still off screen, so the tour could
  not scroll to them. Each step is now centred on screen with room for its tip, "Choose when"
  points at just date, time and repeat, and the ring always stays inside the visible screen.
- The first Google Play release since 2.0.53: it also brings everything in 2.0.54 below.
- Removed a clock-change entry from the manifest that never matched a real broadcast. Android
  already rings alarms that a clock change makes due; listening for it as well would have
  reported those reminders as missed while they rang. No change in behaviour.

## 2.0.54 - 2026-12-08

- Fixed one-time reminders coming back after you deleted or dismissed them. Three gaps added up:
  deleting a reminder left its Missed entries behind, and the Missed tab listed them anyway;
  tapping ✕ on a missed snooze or follow-up only hid the entry, leaving the reminder active and
  overdue; and the check that runs after a restart or clock change (which some phones do several
  times a day) reported such a reminder as missed again each time, notification included. Deleting
  now removes its Missed entries, ✕ marks an overdue one-time reminder done, the check reports a
  miss once, and leftover entries from earlier versions are cleared.
- Smaller and faster: the release build no longer keeps all of Compose, Media3 and Gson from
  being optimised, which cut the app's code by 44%. Play flagged the old rules for memory use and
  slow starts on phones with 3-4 GB of RAM.
- Edge-to-edge without deprecated APIs: the app no longer sets status and navigation bar colors,
  which Android 15 ignores, and uses a newer `enableEdgeToEdge()` (androidx.activity 1.10.1).
- What's new, for people updating from 2.0.53, describes the fix above.

## 2.0.53 - 2026-12-08


- The first time you add a reminder, a short tour dims the screen and points at each part in turn:
  record your voice, choose an audio file, or type a message for the phone to read out loud, then
  pick the time and save. Skip ends it at any step. Help > "Show the New reminder tour" brings it
  back the next time you add a reminder. Sections hidden in Settings > Reminder form are left out,
  and the typed-message tip says how to turn on spoken text when it is off. In all 17 languages.
- What's new describes the tour for people updating from 2.0.52.

## 2.0.52 - 2026-11-22

- SpeakAlert can be installed on tablets, desktops and TVs without a microphone: the microphone is
  now marked optional, because typed and audio-file reminders work without one.

(2.0.51, build 72, was uploaded to Play but replaced by this build before release; its changes
below ship in 2.0.52.)

## 2.0.51 - 2026-11-22 (not released)

- Settings > Help & about links to the privacy policy and terms of use, which open on
  ghostgramlabs.com, as Google Play's User Data policy asks. What's new says so in all 17
  languages; nothing else changed.

## 2.0.50 - 2026-11-20

- What's new now covers what changed since 2.0.48, the production release: no alarm tone during
  phone calls, Reminder check finding hidden notification categories, and the fix below, in all
  17 languages with each one's own Settings names.
- Fixed changing a repeating reminder's time on its details screen to a time already gone by
  today. It said to pick a time in the future and refused, although the editor accepted the same
  time. It now starts at the next occurrence (a daily 11:00 set at 11:05 rings tomorrow at 11:00),
  as in the editor. One-time reminders still need a time in the future.

## 2.0.49 - 2026-11-19

- The alarm tone no longer rings during a phone call. Spoken reminders already stayed quiet
  during a call; a tone-only reminder now does the same and only posts its notification, which
  still vibrates. This applies to every way the tone can start (on time, catching up after a
  missed alarm, after a restart).
- Reminder check now looks at the notification categories reminders are actually posted to.
  Android, and phones such as Realme, OPPO and Xiaomi, can switch one category off on its own;
  the reminder then still rang but showed nothing, with no banner and nothing on the lock
  screen, while the check said notifications were on. It now warns when the category in use is
  switched off (under Required), will not pop up on screen, or is hidden on the lock screen,
  names the category, and Fix opens that category's settings. Before Android 13 it also notices
  when all of the app's notifications are off. In all 17 languages.

## 2.0.48 - 2026-11-14

- What's new now covers everything since 2.0.45, the production release: the four 2.0.46
  items plus Allow snooze, the voice check, Week starts on, Reset settings to defaults and the
  five new languages, in all 17 languages with each one's own Settings names.
- New "Reset settings to defaults" in Settings, Backup & restore. After a confirmation it puts
  every setting back to how it was when the app was installed. Reminders, recordings, the app
  language and phone permissions are kept, and so is a pause that is running.
- Fixed a reminder draft being lost when the app was recreated (for example after a theme or
  display change) while the editor had been opened from the quick-add widget or a notification:
  the launch was replayed and replaced the restored editor.
- Improved translated voice-check messages and corrected outdated help paths. Fixed French
  plural validation and polished Japanese and Turkish wording.
- Unsaved reminder edits and the exit warning now survive activity recreation. Editing a
  reminder preserves its original creation time.
- Japanese reminders containing both kanji and kana now select a Japanese voice even when
  kanji outnumber kana. Voice checks ignore late callbacks and isolate temporary audio files;
  each new reminder playback starts with a fresh voice retry history.

- New voice check in Settings, When a reminder rings, under Spoken language. It tests whether
  the phone can really speak the language reminders are read in and says so: working, using
  another voice because the default one failed, or not available. When there is a
  problem, "Download voices" opens the speech engine's voice download screen and "Check again"
  re-tests; the check also re-runs when you come back to the app.

- Fixed a spoken reminder going silent when the speech engine's default voice for a language
  had no voice data, seen with Japanese on Google's engine: it reported Japanese as available,
  picked a voice that was never downloaded, and failed. The app now tries the language's other
  voices (offline first, then an online one), so the reminder is still read in that language.
  Only if none works does it move on to the next language. If synthesis still fails after the
  retries, the alarm tone sounds for up to a minute, except in private listening mode, which
  stays quiet. Engine initialization failures do not use this tone fallback.

## 2.0.47 - 2026-11-13

- Five new app languages, for 17 in all: German (Deutsch), French (Français), Indonesian
  (Bahasa Indonesia), Turkish (Türkçe) and Japanese (日本語). Choose one in Settings, Language &
  appearance, or let the app follow the phone's language. German uses the informal "du"; French
  uses "vous", Indonesian "Anda", Turkish the polite "siz" form and Japanese the polite
  です/ます style.
- Dates now follow each language's own order instead of the American one everywhere: German
  shows "Fr., 13. Nov. 2026" and Spanish "vie, 13 nov 2026", where both used to put the month
  first. English is unchanged. The word joining a date and a time ("at") is now translated too;
  it was English in every language on the reminder card, the details screen and the repeat
  sheet.
- A repeat's end date on the reminder card shows the full year ("Nov 13, 2026") instead of a
  two-digit one ("Nov 13 '26").
- New "Week starts on" choice in Settings, Language & appearance: System, Mon, Sun or Sat. A
  chosen day sets the first column of the date picker. Material's date picker cannot be told
  its first weekday, so with a day chosen the app shows the phone's own date picker instead;
  "System" keeps the Material picker and the region's week start.
- The phone's own date picker, used for a chosen week start and for languages with their own
  digits, now uses the app's color in light and dark theme instead of the platform teal.
- Fixed the date picker opening on the wrong day in the evening in time zones west of UTC (and
  early morning east of it) on the reminder details screen, Home's reschedule, and the combined
  date and time dialog. On details and Home it also refused today's date at those hours.
- New "Allow snooze" switch in Settings, Snooze & follow-up, on by default. Turned off, reminder
  notifications, the speaking notification and the lock-screen alert no longer offer Snooze, so
  Done is the only way past a reminder, and the snooze length setting is hidden. Asked for by a
  user who kept snoozing instead of doing the task.

## 2.0.46 - 2026-10-31

- The "What's new" sheet lists the four changes below that users asked for.
- Fixed a crash on some phones (seen on an Oppo with Android 10) when a reminder stopped while
  the phone's speech engine was still starting up. The engine now connects only for spoken
  reminders, is never shut down mid-connect, and a spoken reminder whose engine never starts
  gives up after 20 seconds instead of waiting silently.
- Choose your own colors for the Done and Delete (Stop recurring) buttons on Home's reminder
  cards: Settings, Language & appearance, Reminder card buttons. Eight colors plus the app
  default, each with a readable shade in dark theme, and a preview as you pick.
- A reminder's notification now clears when you open the app after it rings, and when you edit
  and save the reminder. Before, it only cleared when you tapped the notification itself. One that
  is still sounding stays, so its Silence and Stop buttons remain. With "Keep notification until
  done" on, opening the app leaves it as before; saving an edit still clears it, since the edit
  replaces the time it was about.
- Monthly repeats can now fall on a weekday by its place in the month: the first, second, third,
  fourth or last Monday to Sunday, such as "Last Thursday of each month". Choose Repeat, then
  Monthly, then "Day of week". It starts from the reminder's own date (Saturday the 31st offers
  the last Saturday), and the reminder card shows the rule.
- New "Pause between repeats" setting, under "Stop continuous playback after". A looping
  reminder can now wait 5, 10 or 30 seconds, or a custom time up to 10 minutes, before it plays
  again, so a short message like "Meeting" becomes a periodic nudge instead of nonstop speech.
  The stop time still ends the loop. The default stays back-to-back; tones are not affected.

## 2.0.45 - 2026-10-24

- The "What's new" sheet describes what changed since 2.0.40, the last production release:
  Reminder check, Extra-reliable reminders, easier Settings, card buttons, and sound that stops
  when it should.
- Settings is easier to search. Every collapsed section now shows a short line saying what is
  inside, such as "App language, theme, time format", so a setting can be found without opening
  each card.
- The app language moved up, right below Reminder check, in a section renamed "Language &
  appearance" with a globe icon that is recognizable in any language. Language comes before the
  theme inside it.
- The battery prompt's buttons now say what they do: "Allow background use" (it opens Android's
  "allow in background" question) and "No thanks". The text matches the Allow choice on that
  screen and says where to change it later. In Settings, the battery line uses the same "Fix"
  button as the other checks, and the guide link reads "Reminders still late? Steps for your
  phone".
- In Reminder check, a long button label (such as "Open settings" in Malayalam) now sits under
  its line instead of squeezing the text to a word per line.
- A repeating reminder that rings late while the phone is on (battery saver, doze, a clock
  change) now also appears in the Missed tab, as it already did after a restart. Before, it only
  showed a "Missed" notification, and swiping that away lost it.
- A reminder's details now show the missed-reminder handling that actually applies. Some showed
  "Remind only at the next exact time" while the app alerted on resume.
- A repeating reminder that ends after a number of times no longer shows "0 occurrences" once
  it has finished.
- A tone-only alarm offers Silence again: first in the notification, and as "Silence now" on the
  lock-screen alert. Before, a reminder with typed text showed Replay instead, and the alert
  screen showed "Play again" while the tone was still ringing.
- The lock-screen alert also shows "Silence now" when the voice started playing a moment before
  the screen appeared; it used to miss that and offer "Play again".
- A snoozed reminder's alert shows "Snoozed" with the time it is ringing, instead of the original
  time, which made it look late.
- Tapping the "Loop playback" label in the reminder form now turns it on; only the small switch
  did. The same fix applies to Extra-reliable reminders in the battery guide.
- The audio playback notification has one Stop button (it had two, one always in English) and no
  longer shows Previous and Next.
- Widgets: each has its own name and a real preview in the widget picker, the Quick add button's
  plus sign matches the button, and "Missed", "Today" and "Tomorrow" in the reminders widget
  follow the app language. "Tomorrow" is also correct across New Year.
- Help, Quick start and What's new text no longer point to the old section names (Playback,
  Reliability, Appearance). Updated copy is translated across all 12 supported languages.

## 2.0.44 - 2026-10-22

- Settings is regrouped so it is easier to follow. A new "Reminder check" at the top lists, in
  plain words, everything that decides whether reminders ring on time: notifications, exact
  alarms, battery, alarm volume, and lock-screen and Do Not Disturb access when those are in
  use. Required permissions are separate from recommendations and optional features, so
  battery restrictions alone do not show a red failure summary. "When a reminder rings"
  starts with a sound-mode choice and shows the relevant controls while preserving preferences.
  Continuous playback duration and persistent notifications have clearer labels; less-used
  sections start collapsed. Updated copy is translated across all 12 supported languages.
- The alarm-volume line appears only when the volume is low, with a Raise button and how to turn
  it up in the phone's sound settings.
- The battery notice says the same thing everywhere: "Reminders may be late or missed" on Home
  and at first launch, "Battery saver may hold reminders back" in Settings.
- Closing the first-launch battery prompt by tapping outside it no longer counts as an answer;
  it is asked again on the next launch.

## 2.0.43 - 2026-10-22

- Public release of 2.0.42, which went to closed testing only. No further changes.

## 2.0.42 - 2026-10-21 (closed testing)

- New "Extra-reliable reminders" option in Settings > Reliability and the Battery Optimization
  Guide. Off by default; for phones whose battery saver holds reminders back until the app is
  opened. Reminders are then set like alarms, so some phones show a clock icon or an "alarm
  set" message; Home and Settings say when it is on and which reminder it applies to next.
- The Battery Optimization Guide has steps for Infinix, Tecno and itel phones.
- Settings shows the phone's alarm volume, which reminders play at, and warns when it is low,
  with a button to raise it.

## 2.0.41 - 2026-10-20

- SpeakAlert is now open source under the Apache License 2.0.
- The full-screen alert shows the reminder itself as the large, coloured headline; the app name
  is now a small label above it.
- Edit, Done and Delete buttons at the bottom of each reminder card. Deleting asks first and can
  still be undone.
- Reminder cards are more compact: "One-time" and "Daily" are no longer repeated in a separate
  box.
- The battery notice on Home is calmer and can be dismissed with "Keep current setting".
  Settings still shows whether background battery access is restricted.
- Fixed: the alert tone or spoken reminder kept playing after the reminder was marked done,
  deleted or rescheduled.
- Fixed: marking a repeating reminder done while it was ringing or snoozed also skipped its
  next occurrence.
- The Today tab says "Nothing due today" instead of "No reminders yet" when reminders are
  scheduled for later.

## 2.0.40 - 2026-10-06

- Eight new languages: Portuguese (Brazil), Russian, Vietnamese, Bengali, Telugu, Tamil, Greek
  and Malayalam, for 12 in total. Buttons now grow to fit longer translations.
- Reschedule a missed reminder from the Missed tab.
- Fixed: sound kept playing after the notification was swiped away.
- Fixed: a reminder played by itself after its time was changed.
- Fixed: a voice note kept playing while it was being edited.
- Fixed: backing up with no reminders produced an empty file.
- Fixed: wrapped chips in the Custom repeat sheet.

## 2.0.39 - 2026-09-30

- Refreshed app icon.
- Edit a reminder's date and time directly from its details screen.
- Voice reminders save immediately instead of waiting for voice enhancement.
- A reminder's notification clears once it is handled in the app.
- Back closes bottom sheets on Android 16.
- Sheets and dialogs are opaque, so the screen behind no longer shows through.
- Fixed: the notification permission prompt replaced the battery-optimisation request on first
  run.
- Fixed: a crash on devices with no file or ringtone picker; the app now explains instead.
- Fixed: freezes caused by the speech engine running on the main thread.
- Fixed: a crash in the time picker.

## 2.0.37 - 2026-09-17

- Home explains why reminders are not firing, and lets you pause reminders for a while.
- The Missed list no longer grows forever.
- Finished translations that still contained English text.

## 2.0.36 - 2026-09-16

- The full-screen alert reliably reaches the lock screen, with a rebuilt design.
- You can save while still recording, and voice normalisation no longer amplifies background
  noise.
- Configurable title for reminders saved without a name.
- 24-hour time setting that applies across the app and widgets.
- Dismissing a missed entry also resolves its reminder.
- Fixed several freezes in widgets and recording previews.

## 2.0.35 - 2026-09-10

- Reminder reliability and first-run onboarding improvements.
- Fixed silent voice recordings.

## 2.0.34 - 2026-08-13

- Android 16 support.

## Earlier versions

Releases before 2.0.34 are recorded in the git history.
