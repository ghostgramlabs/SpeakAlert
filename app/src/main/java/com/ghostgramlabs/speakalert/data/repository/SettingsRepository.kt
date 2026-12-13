package com.ghostgramlabs.speakalert.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import com.ghostgramlabs.speakalert.util.UnnamedReminderTitle

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

private fun isExistingInstallation(context: Context): Boolean = runCatching {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    info.firstInstallTime != info.lastUpdateTime
}.getOrDefault(true)

class SettingsRepository internal constructor(
    private val dataStore: DataStore<Preferences>,
    private val cacheClockOverride: (Boolean?) -> Unit = {},
    private val existingInstallation: Boolean = true
) {
    constructor(context: Context) : this(context.dataStore, {
        com.ghostgramlabs.speakalert.util.ClockPreferences.write(context, it)
    }, existingInstallation = isExistingInstallation(context))

    companion object {
        val UNNAMED_REMINDER_TITLE = stringPreferencesKey("unnamed_reminder_title")
        val AUTO_PLAY_ENABLED = booleanPreferencesKey("auto_play_enabled")
        val AUTO_PLAY_ON_UNLOCK_ONLY = booleanPreferencesKey("auto_play_on_unlock_only")
        val SPEAK_TEXT_IF_NO_VOICE = booleanPreferencesKey("speak_text_if_no_voice")
        val PRIVATE_PLAYBACK_ENABLED = booleanPreferencesKey("private_playback_enabled")
        val DND_BYPASS_ENABLED = booleanPreferencesKey("dnd_bypass_enabled")
        val TONE_ONLY_MODE = booleanPreferencesKey("tone_only_mode")
        val TONE_ONLY_ALERT_TONE_URI = stringPreferencesKey("tone_only_alert_tone_uri")
        val DEFAULT_SNOOZE_DURATION = intPreferencesKey("default_snooze_duration")
        val DEFAULT_FOLLOW_UP_MINUTES = intPreferencesKey("default_follow_up_minutes")
        val DEFAULT_MISSED_POLICY = stringPreferencesKey("default_missed_policy") // "FIRE" or "SKIP"
        val DEBUG_LOGGING_ENABLED = booleanPreferencesKey("debug_logging_enabled")
        // Absent means "follow the device clock setting".
        val USE_24_HOUR_TIME = booleanPreferencesKey("use_24_hour_time")
        val APP_VOLUME = floatPreferencesKey("app_volume")
        val LOOP_TIMEOUT_MINUTES = intPreferencesKey("loop_timeout_minutes") // 0 = never, 1/2/5/10 minutes
        val LOOP_GAP_SECONDS = intPreferencesKey("loop_gap_seconds") // Silence between loop repeats; 0 = none

        // Quiet Time Keys
        val QUIET_TIME_ENABLED = booleanPreferencesKey("quiet_time_enabled")
        val QUIET_TIME_START_HOUR = intPreferencesKey("quiet_time_start_hour")
        val QUIET_TIME_START_MINUTE = intPreferencesKey("quiet_time_start_minute")
        val QUIET_TIME_END_HOUR = intPreferencesKey("quiet_time_end_hour")
        val QUIET_TIME_END_MINUTE = intPreferencesKey("quiet_time_end_minute")
        /** Wall-clock instant the pause ends; 0 or past means reminders are running. */
        val PAUSE_REMINDERS_UNTIL = longPreferencesKey("pause_reminders_until")
        
        val TTS_LANGUAGE_MODE = intPreferencesKey("tts_language_mode") // 0 = Auto-detect, 1 = Device language, 2 = English
        val PERSIST_UNTIL_DONE = booleanPreferencesKey("persist_until_done")
        val FOLLOW_UP_MAX_REPEATS = intPreferencesKey("follow_up_max_repeats") // How many times a follow-up check repeats before stopping
        val THEME_MODE = intPreferencesKey("theme_mode") // 0 = System, 1 = Light, 2 = Dark
        // CardButtonColor keys for Home's card buttons; absent = the app's own colors
        val CARD_DONE_COLOR = stringPreferencesKey("card_done_color")
        val CARD_DELETE_COLOR = stringPreferencesKey("card_delete_color")
        val FULL_SCREEN_ALERT_ENABLED = booleanPreferencesKey("full_screen_alert_enabled")
        val SHOW_VOICE_RECORDING_SECTION = booleanPreferencesKey("show_voice_recording_section")
        val EXPERIMENTAL_VOICE_ENHANCEMENT_ENABLED =
            booleanPreferencesKey("experimental_voice_enhancement_enabled")
        val SHOW_AUDIO_FILE_SECTION = booleanPreferencesKey("show_audio_file_section")
        val SHOW_TYPED_REMINDER_SECTION = booleanPreferencesKey("show_typed_reminder_section")
        val SHOW_SHORT_LABEL_SECTION = booleanPreferencesKey("show_short_label_section")
        val BATTERY_OPTIMIZATION_PROMPT_SHOWN = booleanPreferencesKey("battery_optimization_prompt_shown")
        val BATTERY_GUIDANCE_DISMISSED = booleanPreferencesKey("battery_guidance_dismissed")
        val LAST_WHATS_NEW_VERSION_SHOWN = stringPreferencesKey("last_whats_new_version_shown")
        /** The Add Reminder spotlight tour ran (finished or skipped); Help can show it again. */
        val ADD_REMINDER_TOUR_SHOWN = booleanPreferencesKey("add_reminder_tour_shown")
        /** The Home tour (the add button) ran; absent means "same as the Add Reminder tour". */
        val HOME_TOUR_SHOWN = booleanPreferencesKey("home_tour_shown")
        /** Play a click on every tap in the app, whatever the phone's own Touch sounds setting. */
        val TAP_SOUNDS_ENABLED = booleanPreferencesKey("tap_sounds_enabled")
        /** Vibrate hard, on repeat, while a reminder rings (for people who may not hear it). */
        val STRONG_VIBRATION_ENABLED = booleanPreferencesKey("strong_vibration_enabled")
        /** Blink the camera flashlight while a reminder rings. */
        val FLASH_ALERT_ENABLED = booleanPreferencesKey("flash_alert_enabled")
        /** "Don't show again" on the voice-enhancement tip under a new recording. */
        val VOICE_ENHANCEMENT_TIP_DISMISSED = booleanPreferencesKey("voice_enhancement_tip_dismissed")

        // In-app rating prompt tracking
        val APP_OPEN_COUNT = intPreferencesKey("app_open_count")
        val RATING_PROMPT_DECIDED = booleanPreferencesKey("rating_prompt_decided")
        val RATING_PROMPT_LAST_OPEN = intPreferencesKey("rating_prompt_last_open")
        private val REVIEW_FIRST_DELIVERY_AT = longPreferencesKey("review_first_delivery_at")
        private val REVIEW_LAST_DELIVERY_AT = longPreferencesKey("review_last_delivery_at")
        private val REVIEW_DELIVERY_DAYS = intPreferencesKey("review_delivery_days")
        private val REVIEW_LAST_PROMPT_AT = longPreferencesKey("review_last_prompt_at")
        private val REVIEW_RATED_AT = longPreferencesKey("review_rated_at")

        // Android 15 FGS Boot Guard
        val LAST_BOOT_TIMESTAMP = longPreferencesKey("last_boot_timestamp")

        const val MAX_LOOP_GAP_SECONDS = 600

        /** Everything "Reset settings to defaults" clears. Add new user-facing settings here. */
        internal val USER_SETTING_KEYS: List<Preferences.Key<*>> = listOf(
            UNNAMED_REMINDER_TITLE, AUTO_PLAY_ENABLED, AUTO_PLAY_ON_UNLOCK_ONLY, SPEAK_TEXT_IF_NO_VOICE,
            PRIVATE_PLAYBACK_ENABLED, DND_BYPASS_ENABLED, TONE_ONLY_MODE, TONE_ONLY_ALERT_TONE_URI,
            DEFAULT_SNOOZE_DURATION, DEFAULT_FOLLOW_UP_MINUTES, DEFAULT_MISSED_POLICY,
            DEBUG_LOGGING_ENABLED, USE_24_HOUR_TIME, APP_VOLUME, LOOP_TIMEOUT_MINUTES, LOOP_GAP_SECONDS,
            QUIET_TIME_ENABLED, QUIET_TIME_START_HOUR, QUIET_TIME_START_MINUTE,
            QUIET_TIME_END_HOUR, QUIET_TIME_END_MINUTE, TTS_LANGUAGE_MODE, PERSIST_UNTIL_DONE,
            FOLLOW_UP_MAX_REPEATS, THEME_MODE, CARD_DONE_COLOR, CARD_DELETE_COLOR,
            FULL_SCREEN_ALERT_ENABLED, SHOW_VOICE_RECORDING_SECTION,
            EXPERIMENTAL_VOICE_ENHANCEMENT_ENABLED, SHOW_AUDIO_FILE_SECTION,
            SHOW_TYPED_REMINDER_SECTION, SHOW_SHORT_LABEL_SECTION, TAP_SOUNDS_ENABLED,
            STRONG_VIBRATION_ENABLED, FLASH_ALERT_ENABLED
        )
    }

    val autoPlayEnabled: Flow<Boolean> = dataStore.data.map { it[AUTO_PLAY_ENABLED] ?: true }
    val unnamedReminderTitle: Flow<UnnamedReminderTitle> = flow {
        // Persist the default once, before onboarding can change the version marker.
        // Restored preferences also retain the existing-user appearance.
        dataStore.edit { prefs ->
            if (prefs[UNNAMED_REMINDER_TITLE] == null) {
                val existing = existingInstallation || prefs[LAST_WHATS_NEW_VERSION_SHOWN] != null
                prefs[UNNAMED_REMINDER_TITLE] = if (existing) {
                    UnnamedReminderTitle.CREATION_TIME.value
                } else UnnamedReminderTitle.REMINDER_TYPE.value
            }
        }
        emitAll(dataStore.data.map { UnnamedReminderTitle.fromValue(it[UNNAMED_REMINDER_TITLE]) })
    }

    suspend fun setUnnamedReminderTitle(style: UnnamedReminderTitle) {
        dataStore.edit { it[UNNAMED_REMINDER_TITLE] = style.value }
    }
    val autoPlayOnUnlockOnly: Flow<Boolean> = dataStore.data.map { it[AUTO_PLAY_ON_UNLOCK_ONLY] ?: false }
    val speakTextIfNoVoice: Flow<Boolean> = dataStore.data.map { it[SPEAK_TEXT_IF_NO_VOICE] ?: true }
    val privatePlaybackEnabled: Flow<Boolean> = dataStore.data.map { it[PRIVATE_PLAYBACK_ENABLED] ?: false }
    val dndBypassEnabled: Flow<Boolean> = dataStore.data.map { it[DND_BYPASS_ENABLED] ?: true }
    val toneOnlyMode: Flow<Boolean> = dataStore.data.map { it[TONE_ONLY_MODE] ?: false }
    val toneOnlyAlertToneUri: Flow<String?> = dataStore.data.map { it[TONE_ONLY_ALERT_TONE_URI] }
    val defaultSnoozeDuration: Flow<Int> = dataStore.data.map { it[DEFAULT_SNOOZE_DURATION] ?: 5 } // Minutes (Default 5)
    val defaultFollowUpMinutes: Flow<Int> = dataStore.data.map { it[DEFAULT_FOLLOW_UP_MINUTES] ?: 0 } // 0 = off (preserves existing behavior)
    val defaultMissedPolicy: Flow<String> = dataStore.data.map { it[DEFAULT_MISSED_POLICY] ?: "FIRE_ON_RESUME" }
    /** null until the user chooses explicitly; callers fall back to the device clock setting. */
    val use24HourTimeOverride: Flow<Boolean?> = dataStore.data.map { it[USE_24_HOUR_TIME] }

    val debugLoggingEnabled: Flow<Boolean> = dataStore.data.map { it[DEBUG_LOGGING_ENABLED] ?: false }
    val appVolume: Flow<Float> = dataStore.data.map { it[APP_VOLUME] ?: 1.0f }
    val loopTimeoutMinutes: Flow<Int> = dataStore.data.map { it[LOOP_TIMEOUT_MINUTES] ?: 10 } // Default 10 min, 0 = never
    // 0 keeps the back-to-back loop that shipped before this setting existed.
    val loopGapSeconds: Flow<Int> = dataStore.data.map { (it[LOOP_GAP_SECONDS] ?: 0).coerceIn(0, MAX_LOOP_GAP_SECONDS) }

    // Quiet Time Flows (Default: 10 PM to 7 AM)
    /**
     * When reminders are paused until, as an absolute instant.
     *
     * Absolute rather than a duration so the pause keeps ending at the moment the user chose even
     * if the app is killed, and expires on its own rather than needing anything to clear it.
     */
    val pauseRemindersUntil: Flow<Long> = dataStore.data.map { it[PAUSE_REMINDERS_UNTIL] ?: 0L }

    val quietTimeEnabled: Flow<Boolean> = dataStore.data.map { it[QUIET_TIME_ENABLED] ?: false }
    val quietTimeStartHour: Flow<Int> = dataStore.data.map { it[QUIET_TIME_START_HOUR] ?: 22 }
    val quietTimeStartMinute: Flow<Int> = dataStore.data.map { it[QUIET_TIME_START_MINUTE] ?: 0 }
    val quietTimeEndHour: Flow<Int> = dataStore.data.map { it[QUIET_TIME_END_HOUR] ?: 7 }
    val quietTimeEndMinute: Flow<Int> = dataStore.data.map { it[QUIET_TIME_END_MINUTE] ?: 0 }
    
    val ttsLanguageMode: Flow<Int> = dataStore.data.map { it[TTS_LANGUAGE_MODE] ?: 0 }
    val persistUntilDone: Flow<Boolean> = dataStore.data.map { it[PERSIST_UNTIL_DONE] ?: false }
    // 0 = repeat until marked done. That is the default because it matches the behavior shipped
    // up to 2.0.31; a finite limit is an opt-in guardrail, never a silent downgrade.
    val followUpMaxRepeats: Flow<Int> = dataStore.data.map { (it[FOLLOW_UP_MAX_REPEATS] ?: 0).coerceIn(0, 10) }
    val themeMode: Flow<Int> = dataStore.data.map { it[THEME_MODE] ?: 0 }
    val cardDoneColor: Flow<String?> = dataStore.data.map { it[CARD_DONE_COLOR] }
    val cardDeleteColor: Flow<String?> = dataStore.data.map { it[CARD_DELETE_COLOR] }

    suspend fun setCardDoneColor(key: String?) = setOrRemove(CARD_DONE_COLOR, key)
    suspend fun setCardDeleteColor(key: String?) = setOrRemove(CARD_DELETE_COLOR, key)

    private suspend fun setOrRemove(prefKey: Preferences.Key<String>, value: String?) {
        dataStore.edit {
            if (value == null) {
                it.remove(prefKey)
            } else {
                it[prefKey] = value
            }
        }
    }
    val fullScreenAlertEnabled: Flow<Boolean> = dataStore.data.map { it[FULL_SCREEN_ALERT_ENABLED] ?: false }
    val showVoiceRecordingSection: Flow<Boolean> = dataStore.data.map { it[SHOW_VOICE_RECORDING_SECTION] ?: true }
    // Software denoising uses the device codec stack and can vary by manufacturer. Keep it
    // opt-in until it has broad device coverage; reliable MIC capture is not gated by this.
    val experimentalVoiceEnhancementEnabled: Flow<Boolean> = dataStore.data.map {
        it[EXPERIMENTAL_VOICE_ENHANCEMENT_ENABLED] ?: false
    }
    val showAudioFileSection: Flow<Boolean> = dataStore.data.map { it[SHOW_AUDIO_FILE_SECTION] ?: true }
    val showTypedReminderSection: Flow<Boolean> = dataStore.data.map { it[SHOW_TYPED_REMINDER_SECTION] ?: true }
    val showShortLabelSection: Flow<Boolean> = dataStore.data.map { it[SHOW_SHORT_LABEL_SECTION] ?: true }
    val batteryOptimizationPromptShown: Flow<Boolean> = dataStore.data.map {
        it[BATTERY_OPTIMIZATION_PROMPT_SHOWN] ?: false
    }
    val batteryGuidanceDismissed: Flow<Boolean> = dataStore.data.map {
        it[BATTERY_GUIDANCE_DISMISSED] ?: false
    }

    suspend fun dismissBatteryGuidance() {
        dataStore.edit {
            it[BATTERY_GUIDANCE_DISMISSED] = true
            it[BATTERY_OPTIMIZATION_PROMPT_SHOWN] = true
        }
    }
    val lastWhatsNewVersionShown: Flow<String?> = dataStore.data.map {
        it[LAST_WHATS_NEW_VERSION_SHOWN]
    }

    val appOpenCount: Flow<Int> = dataStore.data.map { it[APP_OPEN_COUNT] ?: 0 }
    val ratingPromptDecided: Flow<Boolean> = dataStore.data.map { it[RATING_PROMPT_DECIDED] ?: false }
    val ratingPromptLastOpen: Flow<Int> = dataStore.data.map { it[RATING_PROMPT_LAST_OPEN] ?: 0 }

    suspend fun setAutoPlayEnabled(enabled: Boolean) {
        dataStore.edit { it[AUTO_PLAY_ENABLED] = enabled }
    }

    suspend fun setAutoPlayOnUnlockOnly(enabled: Boolean) {
        dataStore.edit { it[AUTO_PLAY_ON_UNLOCK_ONLY] = enabled }
    }

    suspend fun setSpeakTextIfNoVoice(enabled: Boolean) {
        dataStore.edit { it[SPEAK_TEXT_IF_NO_VOICE] = enabled }
    }

    suspend fun setPrivatePlaybackEnabled(enabled: Boolean) {
        dataStore.edit { it[PRIVATE_PLAYBACK_ENABLED] = enabled }
    }

    suspend fun setDndBypassEnabled(enabled: Boolean) {
        dataStore.edit { it[DND_BYPASS_ENABLED] = enabled }
    }

    suspend fun setToneOnlyMode(enabled: Boolean) {
        dataStore.edit { it[TONE_ONLY_MODE] = enabled }
    }

    suspend fun setToneOnlyAlertToneUri(uri: String?) {
        dataStore.edit {
            if (uri.isNullOrBlank()) {
                it.remove(TONE_ONLY_ALERT_TONE_URI)
            } else {
                it[TONE_ONLY_ALERT_TONE_URI] = uri
            }
        }
    }

    suspend fun setDefaultSnoozeDuration(minutes: Int) {
        dataStore.edit { it[DEFAULT_SNOOZE_DURATION] = minutes }
    }

    suspend fun setDefaultFollowUpMinutes(minutes: Int) {
        dataStore.edit { it[DEFAULT_FOLLOW_UP_MINUTES] = minutes.coerceIn(0, 240) }
    }

    suspend fun setDefaultMissedPolicy(policy: String) {
        dataStore.edit { it[DEFAULT_MISSED_POLICY] = policy }
    }
    
    suspend fun setDebugLoggingEnabled(enabled: Boolean) {
        dataStore.edit { it[DEBUG_LOGGING_ENABLED] = enabled }
    }

    suspend fun setUse24HourTime(enabled: Boolean) {
        dataStore.edit { it[USE_24_HOUR_TIME] = enabled }
        cacheClockOverride(enabled)
    }

    suspend fun setAppVolume(volume: Float) {
        dataStore.edit { it[APP_VOLUME] = volume }
    }
    
    suspend fun setLoopTimeoutMinutes(minutes: Int) {
        dataStore.edit { it[LOOP_TIMEOUT_MINUTES] = minutes }
    }

    suspend fun setLoopGapSeconds(seconds: Int) {
        dataStore.edit { it[LOOP_GAP_SECONDS] = seconds.coerceIn(0, MAX_LOOP_GAP_SECONDS) }
    }
    
    suspend fun setPauseRemindersUntil(until: Long) {
        dataStore.edit { it[PAUSE_REMINDERS_UNTIL] = until.coerceAtLeast(0L) }
    }

    suspend fun setQuietTimeEnabled(enabled: Boolean) {
        dataStore.edit { it[QUIET_TIME_ENABLED] = enabled }
    }
    
    suspend fun setQuietTimeStart(hour: Int, minute: Int) {
        dataStore.edit { 
            it[QUIET_TIME_START_HOUR] = hour 
            it[QUIET_TIME_START_MINUTE] = minute
        }
    }
    
    suspend fun setQuietTimeEnd(hour: Int, minute: Int) {
        dataStore.edit { 
            it[QUIET_TIME_END_HOUR] = hour 
            it[QUIET_TIME_END_MINUTE] = minute
        }
    }
    
    suspend fun setTtsLanguageMode(mode: Int) {
        dataStore.edit { it[TTS_LANGUAGE_MODE] = mode.coerceIn(0, 2) }
    }

    suspend fun setPersistUntilDone(enabled: Boolean) {
        dataStore.edit { it[PERSIST_UNTIL_DONE] = enabled }
    }

    suspend fun setFollowUpMaxRepeats(count: Int) {
        dataStore.edit { it[FOLLOW_UP_MAX_REPEATS] = count.coerceIn(0, 10) }
    }

    suspend fun setThemeMode(mode: Int) {
        dataStore.edit { it[THEME_MODE] = mode }
    }

    suspend fun setFullScreenAlertEnabled(enabled: Boolean) {
        dataStore.edit { it[FULL_SCREEN_ALERT_ENABLED] = enabled }
    }

    suspend fun setShowVoiceRecordingSection(visible: Boolean) {
        dataStore.edit { it[SHOW_VOICE_RECORDING_SECTION] = visible }
    }

    suspend fun setExperimentalVoiceEnhancementEnabled(enabled: Boolean) {
        dataStore.edit { it[EXPERIMENTAL_VOICE_ENHANCEMENT_ENABLED] = enabled }
    }

    suspend fun setShowAudioFileSection(visible: Boolean) {
        dataStore.edit { it[SHOW_AUDIO_FILE_SECTION] = visible }
    }

    suspend fun setShowTypedReminderSection(visible: Boolean) {
        dataStore.edit { it[SHOW_TYPED_REMINDER_SECTION] = visible }
    }

    suspend fun setShowShortLabelSection(visible: Boolean) {
        dataStore.edit { it[SHOW_SHORT_LABEL_SECTION] = visible }
    }

    suspend fun setBatteryOptimizationPromptShown(shown: Boolean) {
        dataStore.edit { it[BATTERY_OPTIMIZATION_PROMPT_SHOWN] = shown }
    }

    suspend fun setLastWhatsNewVersionShown(version: String) {
        dataStore.edit { it[LAST_WHATS_NEW_VERSION_SHOWN] = version }
    }

    /** Increments and returns the new app-open count. Used to pace the rating prompt. */
    suspend fun incrementAppOpenCount(): Int {
        var newCount = 0
        dataStore.edit {
            newCount = (it[APP_OPEN_COUNT] ?: 0) + 1
            it[APP_OPEN_COUNT] = newCount
        }
        return newCount
    }

    suspend fun setRatingPromptDecided(decided: Boolean) {
        dataStore.edit { it[RATING_PROMPT_DECIDED] = decided }
    }

    private fun reviewUsage(prefs: Preferences) = ReviewUsage(
        firstDeliveryAt = prefs[REVIEW_FIRST_DELIVERY_AT] ?: 0,
        lastDeliveryAt = prefs[REVIEW_LAST_DELIVERY_AT] ?: 0,
        deliveryDays = prefs[REVIEW_DELIVERY_DAYS] ?: 0,
        lastPromptAt = prefs[REVIEW_LAST_PROMPT_AT] ?: 0,
        ratedAt = prefs[REVIEW_RATED_AT] ?: 0,
        decided = prefs[RATING_PROMPT_DECIDED] ?: false
    )

    /** Records that the store listing was opened; pauses the prompt without ending it for good. */
    suspend fun setRatingPromptRated(now: Long) {
        dataStore.edit { it[REVIEW_RATED_AT] = now }
    }

    suspend fun recordReminderDelivery(now: Long) {
        dataStore.edit { prefs ->
            val usage = reviewUsage(prefs).recordDelivery(now)
            prefs[REVIEW_FIRST_DELIVERY_AT] = usage.firstDeliveryAt
            prefs[REVIEW_LAST_DELIVERY_AT] = usage.lastDeliveryAt
            prefs[REVIEW_DELIVERY_DAYS] = usage.deliveryDays
        }
    }

    /** Atomically starts the cooldown, including sheet dismissal and Maybe later. */
    suspend fun claimRatingPrompt(now: Long): Boolean {
        var claimed = false
        dataStore.edit { prefs ->
            if (reviewUsage(prefs).eligible(now)) {
                prefs[REVIEW_LAST_PROMPT_AT] = now
                claimed = true
            }
        }
        return claimed
    }

    suspend fun setRatingPromptLastOpen(openCount: Int) {
        dataStore.edit { it[RATING_PROMPT_LAST_OPEN] = openCount }
    }

    /**
     * "Reset settings to defaults": removes every choice the user makes in Settings so each one
     * falls back to the default its flow declares. App bookkeeping is kept - first-run prompts,
     * release notes, rating pacing, the boot guard - and so is an active pause, which is a
     * temporary action rather than a preference. Reminders are never touched.
     */
    suspend fun resetToDefaults() {
        dataStore.edit { prefs -> USER_SETTING_KEYS.forEach { prefs.remove(it) } }
        cacheClockOverride(null)
    }

    val addReminderTourShown: Flow<Boolean> = dataStore.data.map { it[ADD_REMINDER_TOUR_SHOWN] ?: false }

    suspend fun setAddReminderTourShown(shown: Boolean) {
        dataStore.edit { it[ADD_REMINDER_TOUR_SHOWN] = shown }
    }

    // Someone who already finished the Add Reminder tour knows where the add button is, so an
    // update does not greet existing users with a tip they no longer need.
    val homeTourShown: Flow<Boolean> = dataStore.data.map {
        it[HOME_TOUR_SHOWN] ?: it[ADD_REMINDER_TOUR_SHOWN] ?: false
    }

    suspend fun setHomeTourShown(shown: Boolean) {
        dataStore.edit { it[HOME_TOUR_SHOWN] = shown }
    }

    val tapSoundsEnabled: Flow<Boolean> = dataStore.data.map { it[TAP_SOUNDS_ENABLED] ?: false }

    suspend fun setTapSoundsEnabled(enabled: Boolean) {
        dataStore.edit { it[TAP_SOUNDS_ENABLED] = enabled }
    }

    val strongVibrationEnabled: Flow<Boolean> = dataStore.data.map { it[STRONG_VIBRATION_ENABLED] ?: false }

    suspend fun setStrongVibrationEnabled(enabled: Boolean) {
        dataStore.edit { it[STRONG_VIBRATION_ENABLED] = enabled }
    }

    val flashAlertEnabled: Flow<Boolean> = dataStore.data.map { it[FLASH_ALERT_ENABLED] ?: false }

    suspend fun setFlashAlertEnabled(enabled: Boolean) {
        dataStore.edit { it[FLASH_ALERT_ENABLED] = enabled }
    }

    val voiceEnhancementTipDismissed: Flow<Boolean> =
        dataStore.data.map { it[VOICE_ENHANCEMENT_TIP_DISMISSED] ?: false }

    suspend fun setVoiceEnhancementTipDismissed(dismissed: Boolean) {
        dataStore.edit { it[VOICE_ENHANCEMENT_TIP_DISMISSED] = dismissed }
    }

    val lastBootTimestamp: Flow<Long> = dataStore.data.map { it[LAST_BOOT_TIMESTAMP] ?: 0L }

    suspend fun setLastBootTimestamp(timestamp: Long) {
        dataStore.edit { it[LAST_BOOT_TIMESTAMP] = timestamp }
    }
}
