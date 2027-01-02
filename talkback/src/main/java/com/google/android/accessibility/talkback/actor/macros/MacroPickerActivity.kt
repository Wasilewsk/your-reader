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

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.android.accessibility.talkback.R

/** Lists the macros so a gesture or shortcut can pick one to run. */
class MacroPickerActivity : Activity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    title = getString(R.string.macro_picker_title)
    val density = resources.displayMetrics.density
    val padding = (16 * density).toInt()
    val scroll = ScrollView(this)
    val root = LinearLayout(this)
    root.orientation = LinearLayout.VERTICAL
    root.setPadding(padding, padding, padding, padding)
    scroll.addView(
      root,
      ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT,
      ),
    )

    val heading = TextView(this)
    heading.text = getString(R.string.macro_picker_title)
    heading.textSize = 22f
    heading.setPadding(0, 0, 0, padding / 2)
    root.addView(heading)

    val macros = Macros.read(this)
    if (macros.isEmpty()) {
      val empty = TextView(this)
      empty.text = getString(R.string.macro_picker_empty)
      empty.textSize = 16f
      empty.setPadding(0, padding / 2, 0, padding / 2)
      root.addView(empty)
    } else {
      for (macro in macros) {
        val button = Button(this)
        button.text = macro.name
        button.contentDescription = getString(R.string.macro_run_named, macro.name)
        button.gravity = Gravity.CENTER_VERTICAL or Gravity.START
        button.setOnClickListener {
          MacroRunner.run(this, macro.id)
          finish()
        }
        root.addView(
          button,
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          ),
        )
      }
    }

    if (MacroRunner.isRunning()) {
      val stop = Button(this)
      stop.text = getString(R.string.macro_stop)
      stop.contentDescription = getString(R.string.macro_stop)
      stop.setOnClickListener {
        MacroRunner.stop()
        Toast.makeText(this, R.string.macro_stopped, Toast.LENGTH_SHORT).show()
        finish()
      }
      root.addView(
        stop,
        LinearLayout.LayoutParams(
          LinearLayout.LayoutParams.MATCH_PARENT,
          LinearLayout.LayoutParams.WRAP_CONTENT,
        ),
      )
    }

    val cancel = Button(this)
    cancel.text = getString(android.R.string.cancel)
    cancel.contentDescription = getString(android.R.string.cancel)
    cancel.setOnClickListener { finish() }
    root.addView(
      cancel,
      LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT,
      ),
    )

    setContentView(scroll)
  }
}
