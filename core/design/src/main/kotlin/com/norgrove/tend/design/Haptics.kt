package com.norgrove.tend.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Tend's haptic moments, mapped to Compose's feedback types so they follow the system setting.
 * At most one per tap. No custom patterns, no sound.
 */
class TendHaptics(private val haptic: HapticFeedback) {
    fun confirm() = haptic.performHapticFeedback(HapticFeedbackType.Confirm)
    fun toggleOn() = haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
    fun toggleOff() = haptic.performHapticFeedback(HapticFeedbackType.ToggleOff)
    fun segmentTick() = haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
    fun reject() = haptic.performHapticFeedback(HapticFeedbackType.Reject)
    fun longPress() = haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    fun lightTick() = haptic.performHapticFeedback(HapticFeedbackType.ContextClick)

    /** The softer second tick, for the last anchor of the day and the comeback. */
    fun softTick() = haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
}

@Composable
fun rememberTendHaptics(): TendHaptics {
    val haptic = LocalHapticFeedback.current
    return remember(haptic) { TendHaptics(haptic) }
}
