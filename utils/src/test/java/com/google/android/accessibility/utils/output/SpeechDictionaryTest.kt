package com.google.android.accessibility.utils.output

import android.text.SpannableString
import android.text.Spanned
import android.text.style.URLSpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SpeechDictionaryTest {
  @Test
  fun wholeWord_replacesOnlyWholeWords() {
    val entries = listOf(SpeechDictionary.Entry("cat", "dog", false, true))
    assertEquals("a dog and a catalog", SpeechDictionary.applyEntries("a cat and a catalog", entries).toString())
  }

  @Test
  fun anyText_replacesInsideWordsAndIgnoresCase() {
    val entries = listOf(SpeechDictionary.Entry("ab", "XY", false, false))
    assertEquals("XYc and XY", SpeechDictionary.applyEntries("ABc and ab", entries).toString())
  }

  @Test
  fun regex_replacesWithGroups() {
    val entries = listOf(SpeechDictionary.Entry("(\\d+) kg", "$1 kilograms", true, false))
    assertEquals("5 kilograms", SpeechDictionary.applyEntries("5 kg", entries).toString())
  }

  @Test
  fun entries_applyInOrder() {
    val entries =
      listOf(
        SpeechDictionary.Entry("one", "two", false, true),
        SpeechDictionary.Entry("two", "three", false, true),
      )
    assertEquals("three", SpeechDictionary.applyEntries("one", entries).toString())
  }

  @Test
  fun emptyReplacement_removesWord() {
    val entries = listOf(SpeechDictionary.Entry("secret", "", false, true))
    assertEquals("a  word", SpeechDictionary.applyEntries("a secret word", entries).toString())
  }

  @Test
  fun noMatch_returnsNull() {
    val entries = listOf(SpeechDictionary.Entry("cat", "dog", false, true))
    assertNull(SpeechDictionary.applyEntries("a bird", entries))
  }

  @Test
  fun badRegex_isIgnored() {
    val entry = SpeechDictionary.Entry("(", "x", true, false)
    assertTrue(!entry.isValid())
    assertNull(SpeechDictionary.applyEntries("text", listOf(entry)))
  }

  @Test
  fun spans_areKeptAroundReplacedText() {
    val text = SpannableString("Read the cat now")
    text.setSpan(URLSpan("https://example.com"), 0, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    val entries = listOf(SpeechDictionary.Entry("cat", "dog", false, true))
    val result = SpeechDictionary.applyEntries(text, entries)
    assertEquals("Read the dog now", result.toString())
    val spanned = result as Spanned
    assertEquals(1, spanned.getSpans(0, spanned.length, URLSpan::class.java).size)
  }

  @Test
  fun appScoping_onlyAppliesInItsApp() {
    val entries = listOf(SpeechDictionary.Entry("cat", "dog", false, true, "com.app"))
    assertNull(SpeechDictionary.applyInternal("cat", entries, "com.other", null))
    assertEquals(
      "dog",
      SpeechDictionary.applyInternal("cat", entries, "com.app", null).toString(),
    )
  }

  @Test
  fun engineEntry_replacesAllEngineEntryForItsEngineOnly() {
    val entries =
      listOf(
        SpeechDictionary.Entry("cat", "dog", false, true),
        SpeechDictionary.Entry("cat", "bird", false, true, "", "com.engine"),
      )
    // The all-engine entry waits for the engine pass because one engine has its own entry.
    assertNull(SpeechDictionary.applyInternal("cat", entries, "", null))
    assertEquals(
      "bird",
      SpeechDictionary.applyInternal("cat", entries, "", "com.engine").toString(),
    )
    assertEquals(
      "dog",
      SpeechDictionary.applyInternal("cat", entries, "", "com.other").toString(),
    )
  }

  @Test
  fun appAndEngineScoping_combine() {
    val entries =
      listOf(SpeechDictionary.Entry("cat", "dog", false, true, "com.app", "com.engine"))
    assertNull(SpeechDictionary.applyInternal("cat", entries, "com.other", "com.engine"))
    assertNull(SpeechDictionary.applyInternal("cat", entries, "com.app", "com.other"))
    assertEquals(
      "dog",
      SpeechDictionary.applyInternal("cat", entries, "com.app", "com.engine").toString(),
    )
  }

  @Test
  fun json_roundTrip() {
    val entries =
      listOf(
        SpeechDictionary.Entry("a\"b", "c", true, false),
        SpeechDictionary.Entry("word", "", false, true, "com.app", "com.engine"),
      )
    val restored = SpeechDictionary.fromJson(SpeechDictionary.toJson(entries))
    assertEquals(2, restored.size)
    assertEquals("com.app", restored[1].app)
    assertEquals("com.engine", restored[1].engine)
    assertEquals("a\"b", restored[0].find)
    assertEquals("c", restored[0].replace)
    assertTrue(restored[0].regex)
    assertEquals("word", restored[1].find)
    assertEquals("", restored[1].replace)
    assertTrue(restored[1].wholeWord)
  }
}
