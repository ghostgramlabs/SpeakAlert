package com.ghostgramlabs.speakalert.ui.home

import com.ghostgramlabs.speakalert.alarm.AlarmScheduler
import com.ghostgramlabs.speakalert.data.model.MissedReminderEntity
import com.ghostgramlabs.speakalert.data.model.ReminderEntity
import com.ghostgramlabs.speakalert.data.repository.MissedReminderRepository
import com.ghostgramlabs.speakalert.data.repository.ReminderRepository
import com.ghostgramlabs.speakalert.data.repository.SettingsRepository
import com.ghostgramlabs.speakalert.domain.models.RecurrenceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.mockito.kotlin.any
import org.mockito.kotlin.never

/**
 * A dismissed missed reminder must not stay active and past due, or BootRescheduleWorker
 * (which selects `isCompleted = 0 AND nextTriggerAt > 0`) re-detects it and re-notifies
 * after every reboot.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DismissMissedReminderTest {
    @Test
    fun `dismissing old inbox row preserves a rescheduled one-time reminder`() = runTest {
        val oldTime = System.currentTimeMillis() - 3_600_000L
        val reminder = ReminderEntity(id = 1, nextTriggerAt = oldTime + 7_200_000L)
        whenever(repository.getReminder(1)).thenReturn(reminder)
        viewModel.dismissMissedReminder(MissedReminderEntity(
            id = 99, reminderId = 1, title = "Old occurrence", scheduledTime = oldTime
        ))
        advanceUntilIdle()
        verify(missedRepository).deleteMissedReminderById(99)
        verify(repository, never()).updateReminder(any())
        verify(scheduler, never()).cancel(any())
        verify(scheduler, never()).schedule(any(), any())
    }

    @Test
    fun `dismissing a missed snooze restores the next regular alarm`() = runTest {
        val now = System.currentTimeMillis()
        val reminder = ReminderEntity(id = 2, recurrenceType = RecurrenceType.DAILY,
            nextTriggerAt = now + 86_400_000L, snoozeUntil = now - 60_000L)
        whenever(repository.getReminder(2)).thenReturn(reminder)
        viewModel.dismissMissedReminder(MissedReminderEntity(
            id = 98, reminderId = 2, title = "Missed snooze", scheduledTime = reminder.snoozeUntil!!
        ))
        advanceUntilIdle()
        val restored = reminder.copy(snoozeUntil = null, pendingFollowUpAt = null)
        verify(repository).updateReminder(restored)
        verify(scheduler).cancel(reminder)
        verify(scheduler).schedule(restored)
    }

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: ReminderRepository
    private lateinit var missedRepository: MissedReminderRepository
    private lateinit var scheduler: AlarmScheduler
    private lateinit var viewModel: HomeViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        repository = mock()
        missedRepository = mock()
        scheduler = mock()
        val settings: SettingsRepository = mock()
        whenever(settings.speakTextIfNoVoice).thenReturn(MutableStateFlow(true))
        whenever(repository.getAllRemindersStream()).thenReturn(MutableStateFlow(emptyList()))
        whenever(missedRepository.allMissedReminders).thenReturn(MutableStateFlow(emptyList()))
        viewModel = HomeViewModel(repository, missedRepository, scheduler, settings)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `dismissing a missed one-time reminder completes it so it is not re-detected`() = runTest {
        val pastDue = System.currentTimeMillis() - 3_600_000L
        val reminder = ReminderEntity(
            id = 1L,
            title = "Pay bill",
            nextTriggerAt = pastDue,
            isCompleted = false,
            recurrenceType = RecurrenceType.NONE
        )
        whenever(repository.getReminder(1L)).thenReturn(reminder)

        viewModel.dismissMissedReminder(
            MissedReminderEntity(id = 99L, reminderId = 1L, title = "Pay bill", scheduledTime = pastDue)
        )
        advanceUntilIdle()

        verify(missedRepository).deleteMissedReminderById(99L)
        verify(scheduler).cancel(reminder)

        val saved = argumentCaptor<ReminderEntity>()
        verify(repository).updateReminder(saved.capture())
        assertTrue("dismissed one-time reminder must be completed", saved.firstValue.isCompleted)
    }

    @Test
    fun `dismissing a missed recurring reminder advances it to a future occurrence`() = runTest {
        val now = System.currentTimeMillis()
        val pastDue = now - 3_600_000L
        val reminder = ReminderEntity(
            id = 2L,
            title = "Pills",
            nextTriggerAt = pastDue,
            isCompleted = false,
            recurrenceType = RecurrenceType.DAILY
        )
        whenever(repository.getReminder(2L)).thenReturn(reminder)

        viewModel.dismissMissedReminder(
            MissedReminderEntity(id = 77L, reminderId = 2L, title = "Pills", scheduledTime = pastDue)
        )
        advanceUntilIdle()

        verify(missedRepository).deleteMissedReminderById(77L)

        val saved = argumentCaptor<ReminderEntity>()
        verify(repository).updateReminder(saved.capture())
        val updated = saved.firstValue
        assertEquals("recurring reminder must stay active", false, updated.isCompleted)
        assertTrue(
            "next trigger must be in the future, got ${updated.nextTriggerAt} vs $now",
            updated.nextTriggerAt > now
        )
    }

    @Test
    fun `dismissing a follow-up miss completes the overdue one-time reminder`() = runTest {
        // The row holds the follow-up's time, not the reminder's: this used to drop only the
        // row and leave the reminder active, so every restart reported it missed again.
        val now = System.currentTimeMillis()
        val reminder = ReminderEntity(id = 3, nextTriggerAt = now - 3_600_000L)
        whenever(repository.getReminder(3)).thenReturn(reminder)
        viewModel.dismissMissedReminder(MissedReminderEntity(
            id = 97, reminderId = 3, title = "Follow-up", scheduledTime = now - 600_000L
        ))
        advanceUntilIdle()
        val saved = argumentCaptor<ReminderEntity>()
        verify(repository).updateReminder(saved.capture())
        assertTrue(saved.firstValue.isCompleted)
        verify(missedRepository).deleteMissedReminderByReminderId(3)
    }

    @Test
    fun `deleting a reminder removes its missed entries`() = runTest {
        val reminder = ReminderEntity(id = 4, nextTriggerAt = System.currentTimeMillis() - 60_000L)
        viewModel.deleteReminder(reminder)
        advanceUntilIdle()
        verify(missedRepository).deleteMissedReminderByReminderId(4)
        verify(repository).deleteReminder(reminder)
    }

    @Test
    fun `entries of deleted or finished one-time reminders are stale`() {
        val entry = MissedReminderEntity(id = 1, reminderId = 5, title = "x", scheduledTime = 0)
        assertTrue(isStaleMissedEntry(entry, emptyList()))
        assertTrue(isStaleMissedEntry(entry, listOf(ReminderEntity(id = 5, nextTriggerAt = 0, isCompleted = true))))
        assertFalse(isStaleMissedEntry(entry, listOf(ReminderEntity(id = 5, nextTriggerAt = 0))))
        assertFalse(isStaleMissedEntry(entry, listOf(
            ReminderEntity(id = 5, nextTriggerAt = 0, isCompleted = true, recurrenceType = RecurrenceType.DAILY)
        )))
    }
}
