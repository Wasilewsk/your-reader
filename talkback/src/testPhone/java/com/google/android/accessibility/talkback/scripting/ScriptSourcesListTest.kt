/*
 * Copyright 2026 Your Reader contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */

package com.google.android.accessibility.talkback.scripting

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScriptSourcesListTest {
  private val context: Context = RuntimeEnvironment.getApplication()
  private val default = ScriptSource.parse("github.com/trypsynth/backtalk-scripts")!!
  private val sandfly = ScriptSource.parse("github.com/aaron-gh/sandfly-scripts")!!
  private val other = ScriptSource.parse("github.com/a/b")!!

  private fun addresses(kind: SourceKind = SourceKind.SCRIPTS) =
    ScriptSources.all(context, kind).map { it.address }

  @Test
  fun scriptSourcesStartWithYourReaderScripts() {
    assertEquals(listOf(default.address, sandfly.address), addresses())
  }

  @Test
  fun soundThemeSourcesStartWithYourReaderThemes() {
    assertEquals(
      listOf(
        "https://github.com/trypsynth/backtalk-themes",
        "https://github.com/Wasilewsk/audex-themes/tree/main/themes",
        "https://github.com/aaron-gh/sandfly-themes",
      ),
      addresses(SourceKind.SOUND_THEMES),
    )
  }

  @Test
  fun aRemovedThemeSourceStaysRemovedAndLeavesScriptSourcesAlone() {
    val themes = ScriptSource.parse("github.com/trypsynth/backtalk-themes")!!
    val audex = ScriptSource.parse("github.com/Wasilewsk/audex-themes/tree/main/themes")!!

    ScriptSources.remove(context, themes, SourceKind.SOUND_THEMES)
    assertEquals(
      listOf(audex.address, "https://github.com/aaron-gh/sandfly-themes"),
      addresses(SourceKind.SOUND_THEMES),
    )

    ScriptSources.remove(context, audex, SourceKind.SOUND_THEMES)
    assertEquals(
      listOf("https://github.com/aaron-gh/sandfly-themes"),
      addresses(SourceKind.SOUND_THEMES),
    )

    val sandfly = ScriptSource.parse("github.com/aaron-gh/sandfly-themes")!!
    ScriptSources.remove(context, sandfly, SourceKind.SOUND_THEMES)
    assertEquals(emptyList<String>(), addresses(SourceKind.SOUND_THEMES))
    assertEquals(listOf(default.address, this.sandfly.address), addresses())
  }

  @Test
  fun addingAnotherSourceKeepsTheDefault() {
    assertTrue(ScriptSources.add(context, other))

    assertEquals(listOf(default.address, sandfly.address, other.address), addresses())
  }

  @Test
  fun theDefaultCountsAsAlreadyAdded() {
    assertFalse(ScriptSources.add(context, default))
    assertFalse(ScriptSources.add(context, sandfly))
  }

  @Test
  fun aRemovedDefaultStaysRemoved() {
    ScriptSources.remove(context, default)

    assertEquals(listOf(sandfly.address), addresses())
  }

  @Test
  fun aSavedListDoesNotGetTheDefault() {
    ScriptSources.remove(context, default)
    ScriptSources.add(context, other)

    assertEquals(listOf(sandfly.address, other.address), addresses())
  }
}
