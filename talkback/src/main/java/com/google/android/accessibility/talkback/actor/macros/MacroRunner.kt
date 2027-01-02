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

package com.google.android.accessibility.talkback.actor.macros

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.google.android.accessibility.talkback.R
import com.google.android.accessibility.talkback.TalkBackService
import com.google.android.accessibility.talkback.utils.ClipboardUtils
import com.google.android.accessibility.utils.Performance
import com.google.android.accessibility.utils.output.FeedbackItem
import com.google.android.accessibility.utils.output.SpeechController

/**
 * Runs one macro at a time, one step after another on the main thread. Looking for an item waits
 * a little for it to appear. Any error stops the macro and says which step failed. Starting a
 * macro stops the one that is running.
 */
object MacroRunner {
  private const val MAX_STEPS = 500
  private const val MAX_RUN_MS = 5 * 60 * 1000L
  private const val STEP_GAP_MS = 180L
  private const val POLL_MS = 200L
  private const val MAX_NODES = 5_000

  private val handler = Handler(Looper.getMainLooper())
  private var token = 0
  private var current: Run? = null

  private class Run(
    val macro: Macros.Macro,
    val startedAt: Long,
    val token: Int,
  )

  /** Runs the macro with [macroId]. Returns false if there is no such macro or Your Reader is off. */
  @JvmStatic
  fun run(context: Context, macroId: String): Boolean {
    val app = context.applicationContext
    val macro = Macros.read(app).firstOrNull { it.id == macroId }
    if (macro == null) {
      announce(app, app.getString(R.string.macro_not_found))
      return false
    }
    val service = TalkBackService.getInstance()
    if (service == null) {
      Toast.makeText(app, R.string.macro_needs_your_reader, Toast.LENGTH_LONG).show()
      return false
    }
    stopInternal()
    val myToken = ++token
    current = Run(macro, SystemClock.uptimeMillis(), myToken)
    announce(app, app.getString(R.string.macro_started, macro.name))
    handler.postDelayed({ execute(app, myToken, 0) }, 300L)
    return true
  }

  /** Stops the macro that is running, if any. */
  @JvmStatic
  fun stop() {
    stopInternal()
  }

  @JvmStatic fun isRunning(): Boolean = current != null

  @JvmStatic fun runningId(): String? = current?.macro?.id

  private fun stopInternal() {
    token++
    current = null
    handler.removeCallbacksAndMessages(null)
  }

  private fun execute(context: Context, runToken: Int, index: Int) {
    if (runToken != token) {
      return
    }
    val run = current ?: return
    if (index >= run.macro.steps.size) {
      finish(context, runToken, context.getString(R.string.macro_finished, run.macro.name))
      return
    }
    if (index > MAX_STEPS || SystemClock.uptimeMillis() - run.startedAt > MAX_RUN_MS) {
      finish(context, runToken, context.getString(R.string.macro_too_long, run.macro.name))
      return
    }
    val step = run.macro.steps[index]
    when (step.type) {
      Macros.StepType.WAIT -> {
        val wait = Macros.clampWait(step.number)
        handler.postDelayed({ execute(context, runToken, index + 1) }, wait)
      }
      Macros.StepType.TAP_ITEM -> pollTap(context, runToken, step, index, 0L)
      Macros.StepType.TYPE_TEXT -> {
        val error = typeText(context, step)
        if (error == null) next(context, runToken, index) else fail(context, runToken, index, error)
      }
      Macros.StepType.OPEN_APP -> {
        val error = openApp(context, step)
        if (error == null) next(context, runToken, index) else fail(context, runToken, index, error)
      }
      Macros.StepType.SYSTEM_COMMAND -> {
        val error = systemCommand(context, step)
        if (error == null) next(context, runToken, index) else fail(context, runToken, index, error)
      }
      Macros.StepType.SPEAK -> {
        announce(context, step.text)
        next(context, runToken, index)
      }
      Macros.StepType.COPY_TEXT -> {
        if (step.text.isEmpty()) {
          fail(context, runToken, index, context.getString(R.string.macro_error_empty_text))
        } else {
          ClipboardUtils.copyToClipboard(context, step.text)
          next(context, runToken, index)
        }
      }
      Macros.StepType.VIBRATE -> {
        val error = vibrate(context, step)
        if (error == null) next(context, runToken, index) else fail(context, runToken, index, error)
      }
      Macros.StepType.SHOW_MESSAGE -> {
        val text = step.text.ifEmpty { context.getString(R.string.macro_default_message) }
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        announce(context, text)
        next(context, runToken, index)
      }
    }
  }

  private fun currentTimeMillis(): Long = SystemClock.uptimeMillis()

  private fun next(context: Context, runToken: Int, index: Int) {
    if (runToken != token) {
      return
    }
    handler.postDelayed({ execute(context, runToken, index + 1) }, STEP_GAP_MS)
  }

  private fun fail(context: Context, runToken: Int, index: Int, reason: String) {
    if (runToken != token) {
      return
    }
    val impossible = index + 1
    finish(
      context,
      runToken,
      context.getString(R.string.macro_step_failed, impossible, reason),
    )
  }

  private fun finish(context: Context, runToken: Int, message: String) {
    if (runToken != token) {
      return
    }
    current = null
    token++
    announce(context, message)
  }

  private fun pollTap(
    context: Context,
    runToken: Int,
    step: Macros.MacroStep,
    index: Int,
    deadline: Long,
  ) {
    if (runToken != token) {
      return
    }
    val service = TalkBackService.getInstance()
    if (service == null) {
      fail(context, runToken, index, context.getString(R.string.macro_needs_your_reader))
      return
    }
    val label = step.text.trim()
    if (label.isEmpty()) {
      fail(context, runToken, index, context.getString(R.string.macro_error_no_label))
      return
    }
    val timeout = Macros.clampTapTimeout(step.number)
    val end = if (deadline == 0L) currentTimeMillis() + timeout else deadline
    val root = try {
      service.rootInActiveWindow
    } catch (e: RuntimeException) {
      null
    }
    val node = findNode(root, label, step.flag)
    if (node != null) {
      val action =
        if (step.flag2) AccessibilityNodeInfo.ACTION_LONG_CLICK else AccessibilityNodeInfo.ACTION_CLICK
      val worked = try {
        node.performAction(action)
      } catch (e: RuntimeException) {
        false
      }
      if (worked) {
        next(context, runToken, index)
      } else {
        fail(context, runToken, index, context.getString(R.string.macro_error_tap_failed, label))
      }
      return
    }
    if (currentTimeMillis() >= end) {
      fail(context, runToken, index, context.getString(R.string.macro_error_not_found, label))
      return
    }
    handler.postDelayed(
      { pollTap(context, runToken, step, index, end) },
      POLL_MS,
    )
  }

  private fun findNode(
    root: AccessibilityNodeInfo?,
    label: String,
    exact: Boolean,
  ): AccessibilityNodeInfo? {
    if (root == null) {
      return null
    }
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    var visited = 0
    while (queue.isNotEmpty() && visited < MAX_NODES) {
      val node = queue.removeFirst()
      visited++
      if (matches(node, label, exact)) {
        return clickableTarget(node)
      }
      val count = try {
        node.childCount
      } catch (e: RuntimeException) {
        0
      }
      for (i in 0 until count) {
        val child = try {
          node.getChild(i)
        } catch (e: RuntimeException) {
          null
        }
        if (child != null) {
          queue.add(child)
        }
      }
    }
    return null
  }

  private fun matches(node: AccessibilityNodeInfo, label: String, exact: Boolean): Boolean {
    val text = try {
      node.text?.toString()?.trim().orEmpty()
    } catch (e: RuntimeException) {
      ""
    }
    val description = try {
      node.contentDescription?.toString()?.trim().orEmpty()
    } catch (e: RuntimeException) {
      ""
    }
    return matchesValue(text, label, exact) || matchesValue(description, label, exact)
  }

  private fun matchesValue(value: String, label: String, exact: Boolean): Boolean {
    if (value.isEmpty()) {
      return false
    }
    return if (exact) {
      value.equals(label, ignoreCase = true)
    } else {
      value.contains(label, ignoreCase = true)
    }
  }

  private fun clickableTarget(node: AccessibilityNodeInfo): AccessibilityNodeInfo {
    var current: AccessibilityNodeInfo? = node
    var depth = 0
    while (current != null && depth < 6) {
      if (current.isClickable || current.isLongClickable) {
        return current
      }
      current = try {
        current.parent
      } catch (e: RuntimeException) {
        null
      }
      depth++
    }
    return node
  }

  private fun typeText(context: Context, step: Macros.MacroStep): String? {
    val service = TalkBackService.getInstance()
      ?: return context.getString(R.string.macro_needs_your_reader)
    val root = try {
      service.rootInActiveWindow
    } catch (e: RuntimeException) {
      null
    }
    val node = focusedEditable(root) ?: editableNode(root)
      ?: return context.getString(R.string.macro_error_no_text_field)
    val existing = try {
      node.text?.toString().orEmpty()
    } catch (e: RuntimeException) {
      ""
    }
    val newText = if (step.flag) existing + step.text else step.text
    val arguments = Bundle()
    arguments.putCharSequence(
      AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
      newText,
    )
    val worked = try {
      node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
    } catch (e: RuntimeException) {
      false
    }
    return if (worked) null else context.getString(R.string.macro_error_type_failed)
  }

  private fun focusedEditable(root: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
    val focused = try {
      root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
    } catch (e: RuntimeException) {
      null
    }
    return if (focused != null && (focused.isEditable || focused.className == "android.widget.EditText")) {
      focused
    } else {
      null
    }
  }

  private fun editableNode(root: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
    if (root == null) {
      return null
    }
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    var visited = 0
    while (queue.isNotEmpty() && visited < MAX_NODES) {
      val node = queue.removeFirst()
      visited++
      val editable = try {
        node.isEditable ||
          node.className?.toString() == "android.widget.EditText"
      } catch (e: RuntimeException) {
        false
      }
      if (editable) {
        return node
      }
      val count = try {
        node.childCount
      } catch (e: RuntimeException) {
        0
      }
      for (i in 0 until count) {
        val child = try {
          node.getChild(i)
        } catch (e: RuntimeException) {
          null
        }
        if (child != null) {
          queue.add(child)
        }
      }
    }
    return null
  }

  private fun openApp(context: Context, step: Macros.MacroStep): String? {
    val packageName = step.text.trim()
    if (packageName.isEmpty()) {
      return context.getString(R.string.macro_error_no_app)
    }
    val intent = try {
      context.packageManager.getLaunchIntentForPackage(packageName)
    } catch (e: RuntimeException) {
      null
    } ?: return context.getString(
      R.string.macro_error_app_not_found,
      step.secondary.ifEmpty { packageName },
    )
    intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
      context.startActivity(intent)
      null
    } catch (e: RuntimeException) {
      context.getString(R.string.macro_error_app_not_found, step.secondary.ifEmpty { packageName })
    }
  }

  private fun systemCommand(context: Context, step: Macros.MacroStep): String? {
    val service = TalkBackService.getInstance()
      ?: return context.getString(R.string.macro_needs_your_reader)
    val command = Macros.SystemCommand.fromKey(step.secondary)
      ?: return context.getString(R.string.macro_error_bad_command)
    val action = when (command) {
      Macros.SystemCommand.BACK -> AccessibilityService.GLOBAL_ACTION_BACK
      Macros.SystemCommand.HOME -> AccessibilityService.GLOBAL_ACTION_HOME
      Macros.SystemCommand.RECENTS -> AccessibilityService.GLOBAL_ACTION_RECENTS
      Macros.SystemCommand.NOTIFICATIONS -> AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
      Macros.SystemCommand.QUICK_SETTINGS -> AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS
      Macros.SystemCommand.LOCK_SCREEN -> AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN
      Macros.SystemCommand.SCROLL_FORWARD,
      Macros.SystemCommand.SCROLL_BACKWARD -> -1
    }
    if (action != -1) {
      val worked = try {
        service.performGlobalAction(action)
      } catch (e: RuntimeException) {
        false
      }
      return if (worked) null else context.getString(R.string.macro_error_command_failed)
    }
    val metrics = context.resources.displayMetrics
    val width = metrics.widthPixels.toFloat()
    val height = metrics.heightPixels.toFloat()
    if (width <= 0f || height <= 0f) {
      return context.getString(R.string.macro_error_command_failed)
    }
    val path = Path()
    if (command == Macros.SystemCommand.SCROLL_FORWARD) {
      path.moveTo(width * 0.5f, height * 0.75f)
      path.lineTo(width * 0.5f, height * 0.25f)
    } else {
      path.moveTo(width * 0.5f, height * 0.25f)
      path.lineTo(width * 0.5f, height * 0.75f)
    }
    val gesture = GestureDescription.Builder()
      .addStroke(GestureDescription.StrokeDescription(path, 0L, 300L))
      .build()
    val worked = try {
      service.dispatchGesture(gesture, null, null)
    } catch (e: RuntimeException) {
      false
    }
    return if (worked) null else context.getString(R.string.macro_error_command_failed)
  }

  private fun vibrate(context: Context, step: Macros.MacroStep): String? {
    val millis = Macros.clampVibrate(step.number)
    return try {
      val vibrator = context.getSystemService(Vibrator::class.java)
      if (vibrator == null || !vibrator.hasVibrator()) {
        context.getString(R.string.macro_error_no_vibrator)
      } else {
        vibrator.vibrate(VibrationEffect.createOneShot(millis, VibrationEffect.DEFAULT_AMPLITUDE))
        null
      }
    } catch (e: RuntimeException) {
      context.getString(R.string.macro_error_vibrate_failed)
    }
  }

  private fun announce(context: Context, message: String) {
    val service = TalkBackService.getInstance()
    if (service == null) {
      Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
      return
    }
    try {
      service.getSpeechController().speak(
        message,
        Performance.EVENT_ID_UNTRACKED,
        SpeechController.SpeakOptions.create()
          .setQueueMode(SpeechController.QUEUE_MODE_INTERRUPT)
          .setFlags(FeedbackItem.FLAG_NO_HISTORY or FeedbackItem.FLAG_FORCE_FEEDBACK_ALL),
      )
    } catch (e: RuntimeException) {
      Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
  }
}
