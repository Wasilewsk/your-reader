package com.google.android.accessibility.utils.output

import android.text.SpannableString
import android.text.Spanned
import android.text.style.URLSpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SymbolDictionaryTest {
  @Test
  fun exactText_replacesSymbolsAnywhere() {
    val entries = listOf(SpeechDictionary.Entry("$", "dollar", false, false))
    assertEquals("5dollar", SymbolDictionary.applyForTests("5$", entries, "").toString())
  }

  @Test
  fun entries_applyInOrder() {
    val entries =
      listOf(
        SpeechDictionary.Entry("->", "to", false, false),
        SpeechDictionary.Entry("to", "toward", false, false),
      )
    assertEquals("toward", SymbolDictionary.applyForTests("->", entries, "").toString())
  }

  @Test
  fun appScoping_onlyAppliesInItsApp() {
    val entries =
      listOf(SpeechDictionary.Entry("#", "number", false, false, "com.app"))
    assertNull(SymbolDictionary.applyForTests("#", entries, "com.other"))
    assertEquals(
      "number",
      SymbolDictionary.applyForTests("#", entries, "com.app").toString(),
    )
  }

  @Test
  fun emptyFind_isIgnored() {
    val entries = listOf(SpeechDictionary.Entry("", "none", false, false))
    assertNull(SymbolDictionary.applyForTests("text", entries, ""))
  }

  @Test
  fun noMatch_returnsNull() {
    val entries = listOf(SpeechDictionary.Entry("#", "number", false, false))
    assertNull(SymbolDictionary.applyForTests("text", entries, ""))
  }

  @Test
  fun spans_areKeptAroundReplacedSymbol() {
    val text = SpannableString("Use # here")
    text.setSpan(URLSpan("https://example.com"), 0, 3, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    val entries = listOf(SpeechDictionary.Entry("#", "number", false, false))
    val result = SymbolDictionary.applyForTests(text, entries, "")
    assertEquals("Use number here", result.toString())
    val spanned = result as Spanned
    assertEquals(1, spanned.getSpans(0, spanned.length, URLSpan::class.java).size)
  }
}
