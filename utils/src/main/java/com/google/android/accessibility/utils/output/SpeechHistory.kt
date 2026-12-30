/*
 * Copyright 2026 Your Reader contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.android.accessibility.utils.output

import android.view.accessibility.AccessibilityEvent

/**
 * The texts Your Reader spoke lately, for the speech history. Kept in memory only, never written
 * to storage or logs, and cleared when Your Reader stops. Holds at most [MAX] texts of at most
 * [MAX_LENGTH] characters each. Speech is not recorded while a password field has accessibility
 * focus or input focus.
 */
object SpeechHistory {
  const val MAX = 100
  const val MAX_LENGTH = 2_000

  private val texts = ArrayDeque<String>()

  /** Set while Your Reader runs. */
  @Volatile private var running = false

  /** Whether accessibility focus is, or may be, on a password field. */
  @Volatile private var accessibilityFocusPassword = false

  /** Whether input focus is, or may be, on a password field. */
  @Volatile private var inputFocusPassword = false

  /** When Your Reader last set accessibility focus, in uptime. */
  @Volatile private var earlyFocusTime = 0L

  /** True while the speech history is on screen, so that reading it does not fill it. */
  @Volatile private var paused = false

  /** Starts recording speech, when Your Reader starts. */
  @JvmStatic
  fun start() {
    resetFocus()
    running = true
  }

  /** Stops recording speech and clears the history, when Your Reader stops. */
  @JvmStatic
  fun stop() {
    running = false
    resetFocus()
    clear()
  }

  private fun resetFocus() {
    accessibilityFocusPassword = false
    inputFocusPassword = false
    earlyFocusTime = 0L
  }

  /** Follows accessibility focus and input focus from [event]. Asks the app nothing. */
  @JvmStatic
  fun onAccessibilityEvent(event: AccessibilityEvent) =
    onEvent(event.eventType, event.isPassword, event.eventTime)

  @JvmStatic
  fun onEvent(type: Int, password: Boolean, eventTime: Long) {
    when (type) {
      AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED ->
        if (password) {
          accessibilityFocusPassword = true
        } else if (eventTime <= 0 || eventTime >= earlyFocusTime) {
          accessibilityFocusPassword = false
        }
      AccessibilityEvent.TYPE_VIEW_FOCUSED -> inputFocusPassword = password
      AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,
      AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED,
      AccessibilityEvent.TYPE_VIEW_TEXT_TRAVERSED_AT_MOVEMENT_GRANULARITY ->
        if (password) inputFocusPassword = true
    }
  }

  /**
   * Notes that Your Reader sets accessibility focus on a node, a password field when [password],
   * which may be spoken before the app's focus event for it arrives. [time] is in uptime.
   */
  @JvmStatic
  fun onAccessibilityFocusSet(password: Boolean, time: Long) {
    accessibilityFocusPassword = password
    earlyFocusTime = maxOf(earlyFocusTime, time)
  }

  /** Notes that accessibility focus is not known, such as when a focus action failed. */
  @JvmStatic
  fun onFocusUnknown() {
    accessibilityFocusPassword = true
  }

  /** Whether accessibility focus or input focus is, or may be, on a password field. */
  @JvmStatic
  fun isPasswordFocused(): Boolean = accessibilityFocusPassword || inputFocusPassword

  @JvmStatic
  fun setPaused(paused: Boolean) {
    this.paused = paused
  }

  /** Records the text of [item], if recording is allowed. */
  @JvmStatic
  fun record(item: FeedbackItem) {
    if (!isRecording()) return
    record(item.aggregateText)
  }

  /** Records [text], if recording is allowed. */
  @JvmStatic
  fun record(text: CharSequence?) {
    if (!text.isNullOrBlank() && isRecording()) add(text)
  }

  private fun isRecording(): Boolean = running && !paused && !isPasswordFocused()

  private fun add(text: CharSequence) {
    var entry = text.toString().trim()
    if (entry.length > MAX_LENGTH) {
      // Not between the two halves of a surrogate pair.
      val end = if (Character.isHighSurrogate(entry[MAX_LENGTH - 1])) MAX_LENGTH - 1 else MAX_LENGTH
      entry = entry.substring(0, end)
    }
    synchronized(texts) {
      // The same text again, such as from Repeat last spoken phrase, is listed once.
      if (texts.lastOrNull() == entry) return
      texts.addLast(entry)
      while (texts.size > MAX) texts.removeFirst()
    }
  }

  /** The texts, newest first. */
  @JvmStatic
  fun entries(): List<String> = synchronized(texts) { texts.reversed() }

  @JvmStatic
  fun clear() {
    synchronized(texts) { texts.clear() }
  }
}
