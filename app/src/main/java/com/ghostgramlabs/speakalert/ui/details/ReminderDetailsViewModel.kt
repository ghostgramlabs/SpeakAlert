package com.ghostgramlabs.speakalert.ui.details

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ghostgramlabs.speakalert.alarm.AlarmScheduler
import com.ghostgramlabs.speakalert.alarm.NotificationHelper
import com.ghostgramlabs.speakalert.alarm.AlertSignals
import com.ghostgramlabs.speakalert.alarm.ToneAlertPlayer
import com.ghostgramlabs.speakalert.data.model.ReminderEntity
import com.ghostgramlabs.speakalert.data.repository.ReminderRepository
import com.ghostgramlabs.speakalert.util.APP_DISPLAY_NAME
import com.ghostgramlabs.speakalert.util.ReminderAudioSource
import com.ghostgramlabs.speakalert.domain.models.MissedPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderDetailsViewModel(
    private val repository: ReminderRepository,
    private val scheduler: AlarmScheduler,
    private val settingsRepository: com.ghostgramlabs.speakalert.data.repository.SettingsRepository,
    context: Context,
    private val player: com.ghostgramlabs.speakalert.audio.AudioPlayer = com.ghostgramlabs.speakalert.audio.AndroidAudioPlayer(context),
    private val alertNotifications: com.ghostgramlabs.speakalert.alarm.ReminderAlertNotifications =
        com.ghostgramlabs.speakalert.alarm.ReminderAlertNotifications.None,
    private val missedRepository: com.ghostgramlabs.speakalert.data.repository.MissedReminderRepository? = null
) : ViewModel() {

    private val _reminder = MutableStateFlow<ReminderEntity?>(null)
    val reminder = _reminder.asStateFlow()

    /** App-wide missed-reminder default, needed to show the policy that actually applies. */
    val defaultMissedPolicy = settingsRepository.defaultMissedPolicy
        .map { com.ghostgramlabs.speakalert.domain.MissedPolicyResolver.parse(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MissedPolicy.FIRE_ON_RESUME)
    private val appContext = context
    
    private var isTtsEnabled = true
    
    init {
        viewModelScope.launch {
            settingsRepository.speakTextIfNoVoice.collect { enabled ->
                isTtsEnabled = enabled
            }
        }
    }
    
    // Player injected

    fun loadReminder(id: Long) {
        viewModelScope.launch {
            _reminder.value = repository.getReminder(id)
            // Opening the reminder (from its notification or the list) counts as having seen it.
            if (_reminder.value != null) alertNotifications.onSeen(id)
        }
    }
    
    fun deleteReminder(onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _reminder.value?.let {
                stopAudio()
                scheduler.cancel(it)
                alertNotifications.onResolved(it.id)
                // Its Missed entries go too, or the Missed tab keeps showing a deleted reminder.
                missedRepository?.deleteMissedReminderByReminderId(it.id)
                repository.deleteReminder(it)
                onDeleted()
            }
        }
    }
    
    fun toggleDone(onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val current = _reminder.value ?: return@launch
            val newCompleted = !current.isCompleted
            var updated = current.copy(
                isCompleted = newCompleted,
                completedAt = if (newCompleted) System.currentTimeMillis() else null,
                snoozeUntil = null,
                pendingFollowUpAt = null
            )
            
            if (newCompleted) {
                scheduler.cancel(current)
                alertNotifications.onResolved(current.id)
            } else {
                // When un-completing a recurring reminder with a past trigger,
                // advance to the next future occurrence to avoid instant overdue alarm
                if (updated.recurrenceType != com.ghostgramlabs.speakalert.domain.models.RecurrenceType.NONE
                    && updated.nextTriggerAt <= System.currentTimeMillis()) {
                    val nextTrigger = com.ghostgramlabs.speakalert.domain.RecurrenceUtils.computeNextTrigger(
                        updated, System.currentTimeMillis()
                    )
                    if (nextTrigger != null) {
                        updated = updated.copy(nextTriggerAt = nextTrigger)
                    }
                }
                scheduler.schedule(updated)
            }
            
            repository.updateReminder(updated)
            if (newCompleted) missedRepository?.deleteMissedReminderByReminderId(current.id)
            _reminder.value = updated
            onSaved()
        }
    }

    fun dismissReminder(context: Context, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val current = _reminder.value ?: return@launch
            stopAudio(context)
            NotificationHelper.cancelAlertNotification(context, current.id)
             
            if (current.recurrenceType == com.ghostgramlabs.speakalert.domain.models.RecurrenceType.NONE) {
                // One-time: mark as completed
                val updated = current.copy(
                    isCompleted = true,
                    completedAt = System.currentTimeMillis(),
                    snoozeUntil = null,
                    pendingFollowUpAt = null
                )
                repository.updateReminder(updated)
                scheduler.cancel(current)
                _reminder.value = updated
            } else {
                // Recurring: always clear alert transient state and keep next schedule active.
                val updated = current.copy(snoozeUntil = null, pendingFollowUpAt = null)
                repository.updateReminder(updated)
                scheduler.cancel(current)
                scheduler.schedule(updated)
                _reminder.value = updated
            }
            onSaved()
        }
    }
    
    fun playAudio() {
        val path = _reminder.value?.audioPath ?: return
        if (!ReminderAudioSource.isPlayable(appContext, path)) return
        if (ReminderAudioSource.isContentUri(path)) {
            player.playUri(android.net.Uri.parse(path))
        } else {
            player.playFile(java.io.File(path))
        }
    }

    fun playAudio(context: Context) {
        val rem = _reminder.value ?: return
        viewModelScope.launch {
            ToneAlertPlayer.stop()
            AlertSignals.stop()
            val audioPath = rem.audioPath
            val reminderText = rem.reminderText
            val title = rem.title ?: APP_DISPLAY_NAME
            val hasPlayableAudio = ReminderAudioSource.isPlayable(context, audioPath)
            val privatePlayback = settingsRepository.privatePlaybackEnabled.first()

            if (hasPlayableAudio) {
                 com.ghostgramlabs.speakalert.service.ReminderPlaybackService.start(
                    context, rem.id, title, audioPath, null, privatePlayback = privatePlayback
                )
            } else if (!reminderText.isNullOrBlank()) {
                 // Manual playback stays available even if automatic spoken text is off.
                 com.ghostgramlabs.speakalert.service.ReminderPlaybackService.start(
                    context, rem.id, title, null, reminderText, privatePlayback = privatePlayback
                )
            }
        }
    }
    
    fun stopAudio(context: Context) {
        // Stop any local preview player path.
        player.stop()
        ToneAlertPlayer.stop()
        AlertSignals.stop()
        // Stop foreground service playback path (used by details/home playback).
        com.ghostgramlabs.speakalert.service.ReminderPlaybackService.stop(context)
    }
    
    /**
     * Start autoplay using the foreground service (plays audio or TTS).
     * Call this when opening from notification with autoplay=true.
     */
    fun startAutoplay(context: android.content.Context) {
        val rem = _reminder.value ?: return
        viewModelScope.launch {
            ToneAlertPlayer.stop()
            AlertSignals.stop()
            val audioPath = rem.audioPath
            val reminderText = rem.reminderText
            val title = rem.title ?: APP_DISPLAY_NAME
            val hasPlayableAudio = ReminderAudioSource.isPlayable(context, audioPath)
            val privatePlayback = settingsRepository.privatePlaybackEnabled.first()
            
            // Use foreground service for autoplay
            if (hasPlayableAudio) {
                com.ghostgramlabs.speakalert.service.ReminderPlaybackService.start(
                    context, rem.id, title, audioPath, null, privatePlayback = privatePlayback
                )
            } else if (!reminderText.isNullOrBlank() && isTtsEnabled) {
                com.ghostgramlabs.speakalert.service.ReminderPlaybackService.start(
                    context, rem.id, title, null, reminderText, privatePlayback = privatePlayback
                )
            }
        }
    }
    
    fun stopAudio() {
        player.stop()
    }
    
    fun updateRecurrence(model: com.ghostgramlabs.speakalert.domain.models.RecurrenceModel?) {
        viewModelScope.launch {
            val current = _reminder.value ?: return@launch
            
            // 1. Cancel existing alarm
            scheduler.cancel(current)
            
            // 2. Prepare serialization
            val newType = if (model == null) {
                com.ghostgramlabs.speakalert.domain.models.RecurrenceType.NONE
            } else {
                when (model) {
                    is com.ghostgramlabs.speakalert.domain.models.RecurrenceModel.Daily -> com.ghostgramlabs.speakalert.domain.models.RecurrenceType.DAILY
                    is com.ghostgramlabs.speakalert.domain.models.RecurrenceModel.Weekly -> com.ghostgramlabs.speakalert.domain.models.RecurrenceType.WEEKLY
                    is com.ghostgramlabs.speakalert.domain.models.RecurrenceModel.Monthly -> com.ghostgramlabs.speakalert.domain.models.RecurrenceType.MONTHLY
                    is com.ghostgramlabs.speakalert.domain.models.RecurrenceModel.Yearly -> com.ghostgramlabs.speakalert.domain.models.RecurrenceType.YEARLY
                    is com.ghostgramlabs.speakalert.domain.models.RecurrenceModel.Custom -> com.ghostgramlabs.speakalert.domain.models.RecurrenceType.CUSTOM
                }
            }
            
            val newJson = if (model != null) com.ghostgramlabs.speakalert.domain.RecurrenceUtils.toJson(model) else null
            
            // 3. Compute next trigger
            // We temporarily update the entity to use the utility
            val tempEntity = current.copy(
                recurrenceType = newType,
                recurrenceJson = newJson
            )
            
            // If changing to NONE, we keep the existing nextTriggerAt unless it's in the past?
            // If changing FROM None TO Recurring, we need to compute next.
            // computeNextTrigger usually computes the *subsequent* trigger.
            // If we are just editing properties, maybe we just want to ensure the next trigger is valid.
            
            val now = System.currentTimeMillis()
            val alignmentBase = if (current.nextTriggerAt > now) current.nextTriggerAt - 1L else now

            val nextTrigger = if (newType == com.ghostgramlabs.speakalert.domain.models.RecurrenceType.NONE) {
                 // Keep current if valid? Or should we reset?
                 // If it was repeating, it had a nextTrigger. Changing to None means "Fire this one, then stop".
                 current.nextTriggerAt
             } else {
                 com.ghostgramlabs.speakalert.domain.RecurrenceUtils.computeNextTrigger(tempEntity, alignmentBase)
             }
            
            // 4. Update Entity
            val finalEntity = tempEntity.copy(
                nextTriggerAt = nextTrigger ?: 0L,
                isCompleted = nextTrigger == null
            )
            
            repository.updateReminder(finalEntity)
            
            // 5. Schedule new
            // Note: if NONE, we still verify schedule logic (it will fire once)
            // But scheduler works? Yes.
            if (nextTrigger != null && !finalEntity.isCompleted) {
                scheduler.schedule(finalEntity)
            }
            
            
            _reminder.value = finalEntity
        }
    }

    /**
     * A date or time picked straight on the details screen. Repeating reminders are aligned to
     * their rule from the picked moment, the same way the editor aligns them on save: a time
     * that has already passed today moves to the next occurrence instead of being refused.
     */
    fun updateTriggerTime(timestamp: Long) {
        val current = _reminder.value ?: return
        val aligned = if (current.recurrenceType != com.ghostgramlabs.speakalert.domain.models.RecurrenceType.NONE) {
            val now = System.currentTimeMillis()
            com.ghostgramlabs.speakalert.domain.RecurrenceUtils.computeNextTrigger(
                current.copy(nextTriggerAt = timestamp),
                if (timestamp > now) timestamp - 1L else now
            )
        } else {
            null
        }
        reschedule(aligned ?: timestamp)
    }

    fun reschedule(timestamp: Long, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val current = _reminder.value ?: return@launch
            
            // Ensure timestamp is in the future
            val finalTime = if (timestamp <= System.currentTimeMillis()) {
                System.currentTimeMillis() + 60_000 // Fallback: 1 minute from now
            } else {
                timestamp
            }
            
            // Un-complete and update trigger time
            // IMPORTANT: Clear lastFiredAt so it shows up in "Today" list if applicable
            val updated = current.copy(
                isCompleted = false,
                completedAt = null,
                lastFiredAt = null,
                nextTriggerAt = finalTime,
                snoozeUntil = null,
                pendingFollowUpAt = null
            )
            
            repository.updateReminder(updated)
            scheduler.cancel(current)
            alertNotifications.onResolved(current.id)
            scheduler.schedule(updated)
            // A new time settles the missed occurrence, so the reminder leaves the Missed tab.
            missedRepository?.deleteMissedReminderByReminderId(current.id)
            _reminder.value = updated
            onSaved()
        }
    }
    
    fun markAsMissed(playAudio: Boolean) {
        viewModelScope.launch {
            val current = _reminder.value ?: return@launch
            
            // Un-complete but DO NOT reschedule (keep past time)
            // This effectively puts it in "Missed" state (past deadline, not completed)
            val updated = current.copy(
                isCompleted = false,
                completedAt = null
                // nexTriggerAt remains as is (in the past)
            )
            
            repository.updateReminder(updated)
            // IMPORTANT: Do NOT call scheduler.schedule() because time is past.
            // We don't want immediate firing/notification.
            
            _reminder.value = updated
            
            if (playAudio) {
                playAudio()
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        player.stop()
    }
}
