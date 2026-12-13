package com.ghostgramlabs.speakalert.ui.addedit

import com.ghostgramlabs.speakalert.audio.RecordingOutcome
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuietTakeTest {
    @Test
    fun noLevelAtAllIsACaptureProblemNotAQuietTake() {
        assertFalse(AddEditViewModel.isQuietTake(0))
        assertFalse(AddEditViewModel.isQuietTake(RecordingOutcome.SILENCE_PEAK_THRESHOLD - 1))
    }

    @Test
    fun softSpeechIsQuiet() {
        assertTrue(AddEditViewModel.isQuietTake(RecordingOutcome.SILENCE_PEAK_THRESHOLD))
        assertTrue(AddEditViewModel.isQuietTake(1500))
        assertTrue(AddEditViewModel.isQuietTake(AddEditViewModel.QUIET_PEAK_THRESHOLD - 1))
    }

    @Test
    fun normalSpeechIsNotQuiet() {
        assertFalse(AddEditViewModel.isQuietTake(AddEditViewModel.QUIET_PEAK_THRESHOLD))
        assertFalse(AddEditViewModel.isQuietTake(12000))
    }
}
