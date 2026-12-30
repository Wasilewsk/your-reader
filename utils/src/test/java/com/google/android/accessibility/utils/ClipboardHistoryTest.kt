package com.google.android.accessibility.utils

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClipboardHistoryTest {
  private val context get() = RuntimeEnvironment.getApplication()

  @Before
  fun setUp() {
    ClipboardHistory.setMaxEntries(context, ClipboardHistory.DEFAULT_MAX)
    ClipboardHistory.clear(context)
  }

  @After
  fun tearDown() {
    ClipboardHistory.clear(context)
    ClipboardHistory.setMaxEntries(context, ClipboardHistory.DEFAULT_MAX)
  }

  @Test
  fun recordKeepsNewestFirstAndDeduplicates() {
    ClipboardHistory.record(context, "one")
    ClipboardHistory.record(context, "two")
    ClipboardHistory.record(context, "one")
    assertEquals(listOf("one", "two"), ClipboardHistory.entries(context))
  }

  @Test
  fun recordIgnoresBlankText() {
    ClipboardHistory.record(context, "   ")
    ClipboardHistory.record(context, null)
    assertTrue(ClipboardHistory.entries(context).isEmpty())
  }

  @Test
  fun recordTrimsLongTextWithoutSplittingSurrogatePair() {
    val prefix = "a".repeat(ClipboardHistory.MAX_LENGTH - 1)
    ClipboardHistory.record(context, prefix + "\uD83D\uDE00")
    val entry = ClipboardHistory.entries(context).single()
    assertEquals(ClipboardHistory.MAX_LENGTH - 1, entry.length)
  }

  @Test
  fun maxEntriesLimitsHistoryAndTrimsAtOnce() {
    ClipboardHistory.setMaxEntries(context, 3)
    for (i in 1..5) {
      ClipboardHistory.record(context, "entry $i")
    }
    assertEquals(listOf("entry 5", "entry 4", "entry 3"), ClipboardHistory.entries(context))

    ClipboardHistory.setMaxEntries(context, 1)
    assertEquals(listOf("entry 5"), ClipboardHistory.entries(context))
  }

  @Test
  fun maxEntriesIsClamped() {
    ClipboardHistory.setMaxEntries(context, 0)
    assertEquals(1, ClipboardHistory.maxEntries(context))
    ClipboardHistory.setMaxEntries(context, 10_000)
    assertEquals(ClipboardHistory.MAX_ALLOWED, ClipboardHistory.maxEntries(context))
  }

  @Test
  fun removeAtAndClearWork() {
    ClipboardHistory.record(context, "one")
    ClipboardHistory.record(context, "two")
    ClipboardHistory.removeAt(context, 1)
    assertEquals(listOf("two"), ClipboardHistory.entries(context))
    ClipboardHistory.removeAt(context, 5)
    assertEquals(listOf("two"), ClipboardHistory.entries(context))
    ClipboardHistory.clear(context)
    assertTrue(ClipboardHistory.entries(context).isEmpty())
  }

  @Test
  fun jsonRoundTrip() {
    val list = listOf("first", "second \"quoted\"", "third")
    assertEquals(list, ClipboardHistory.fromJson(ClipboardHistory.toJson(list)))
    assertTrue(ClipboardHistory.fromJson("not json").isEmpty())
    assertTrue(ClipboardHistory.fromJson(null).isEmpty())
  }

  @Test
  fun copyAddsTextToClipboardAndHistory() {
    assertTrue(ClipboardHistory.copy(context, "copied text"))
    assertEquals("copied text", ClipboardHistory.currentClipboardText(context))
    assertEquals(listOf("copied text"), ClipboardHistory.entries(context))
    assertFalse(ClipboardHistory.copy(context, "   "))
  }

  @Test
  fun saveCurrentClipboardWorks() {
    ClipboardHistory.copy(context, "from clipboard")
    ClipboardHistory.clear(context)
    assertTrue(ClipboardHistory.saveCurrentClipboard(context))
    assertEquals(listOf("from clipboard"), ClipboardHistory.entries(context))
  }
}
