package com.google.android.accessibility.utils.output

import android.view.accessibility.AccessibilityEvent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SpeechHistoryTest {
  @After
  fun tearDown() {
    SpeechHistory.stop()
    SpeechHistory.setPaused(false)
  }

  @Test
  fun recordsNewestFirstAndSkipsDuplicates() {
    SpeechHistory.start()
    SpeechHistory.record("first")
    SpeechHistory.record("second")
    SpeechHistory.record("second")
    assertEquals(listOf("second", "first"), SpeechHistory.entries())
  }

  @Test
  fun stopClearsHistory() {
    SpeechHistory.start()
    SpeechHistory.record("spoken")
    SpeechHistory.stop()
    assertTrue(SpeechHistory.entries().isEmpty())
  }

  @Test
  fun pausedDoesNotRecord() {
    SpeechHistory.start()
    SpeechHistory.setPaused(true)
    SpeechHistory.record("hidden")
    SpeechHistory.setPaused(false)
    assertTrue(SpeechHistory.entries().isEmpty())
  }

  @Test
  fun passwordFocusDoesNotRecord() {
    SpeechHistory.start()
    SpeechHistory.onAccessibilityFocusSet(true, 1)
    SpeechHistory.record("secret")
    assertTrue(SpeechHistory.entries().isEmpty())
    SpeechHistory.onAccessibilityFocusSet(false, 2)
    SpeechHistory.record("public")
    assertEquals(listOf("public"), SpeechHistory.entries())
  }

  @Test
  fun focusEventsTrackPasswordFields() {
    SpeechHistory.start()
    SpeechHistory.onEvent(
      AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED,
      true,
      1,
    )
    SpeechHistory.record("secret")
    assertTrue(SpeechHistory.entries().isEmpty())
    SpeechHistory.onEvent(
      AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED,
      false,
      2,
    )
    SpeechHistory.record("public")
    assertEquals(listOf("public"), SpeechHistory.entries())
  }
}
