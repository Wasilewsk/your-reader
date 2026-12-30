package com.google.android.accessibility.talkback.scripting

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LuaScriptTest {
  private val context: Context = RuntimeEnvironment.getApplication()

  private val source =
    """
    local manifest = {
      id = 'lua-test',
      name = 'Lua test',
      version = '1.0',
      author = 'You',
      apps = { 'com.example.app' },
      permissions = { 'speech' },
    }

    sf.speak('hello from lua')
    sf.onFocus(function(item, text)
      if item.id == 'target' then
        return 'changed ' .. text
      end
    end)
    """.trimIndent()

  @Test
  fun package_readsLuaManifestAndMain() {
    val pkg = ScriptPackage.read(source.toByteArray())
    assertTrue(pkg.isLua)
    assertEquals("lua-test", pkg.manifest.id)
    assertEquals("Lua test", pkg.manifest.name)
    assertEquals("com.example.app", pkg.manifest.apps.single().packageName)
    assertNotNull(pkg.files[ScriptPackage.MAIN_LUA])
  }

  @Test
  fun preludeRunsLuaScriptAndAnswersFocusHook() {
    val calls = ArrayList<String>()
    val host =
      object : LuaEngine.Host {
        override fun call(method: String, json: String?): String? {
          calls.add(method)
          return when (method) {
            "apiVersion" -> "4"
            "locale" -> "\"en-US\""
            "i18n" -> "{\"language\":\"en-US\",\"messages\":{}}"
            "manifest" ->
              "{\"id\":\"lua-test\",\"commands\":[],\"readingControls\":[]}"
            "hooks" -> null
            else -> null
          }
        }

        override fun loadModule(name: String): ByteArray? = null

        override fun isOvertime(): Boolean = false
      }
    val prelude = context.assets.open("scripting/prelude.lua").use { it.readBytes().decodeToString() }
    val engine = LuaEngine(host)
    engine.start(prelude, 32L * 1024 * 1024)
    engine.runMain(
      source.replace("sf.onFocus", "sf.onFocus"),
      "main.lua",
    )
    assertTrue(calls.contains("speak"))
    assertTrue(calls.contains("hooks"))
    val answer =
      engine.dispatch(
        "{\"type\":\"focus\",\"data\":{\"arg\":{\"id\":\"target\"},\"text\":\"shown\"}}"
      )
    assertEquals("{\"text\":\"changed shown\"}", answer)
    engine.close()
  }
}
