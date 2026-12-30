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

import java.io.Closeable
import java.nio.ByteBuffer
import party.iroiro.luajava.JFunction
import party.iroiro.luajava.Lua
import party.iroiro.luajava.LuaException
import party.iroiro.luajava.lua54.Lua54

/**
 * One Lua script's Lua 5.4 state, through LuaJava.
 *
 * The prelude runs the script in a table of its own, without `java`, `debug`, `io`, `package` and
 * `os.execute`. Only strings and booleans cross between Java and Lua: host calls take and give JSON
 * text.
 *
 * Adapts SandFly's Lua engine to Your Reader's script host. The memory budget is checked by the
 * prelude's hook, and the time budget by [Host.isOvertime].
 */
class LuaEngine(private val host: Host) : Closeable {

  interface Host {
    /** A call from the script. Returns JSON, or null for nothing. Throws on error. */
    fun call(method: String, json: String?): String?

    /** A Lua file in the script's package, or null if there is none. */
    fun loadModule(name: String): ByteArray?

    /** Whether the script's current call has run out of time. */
    fun isOvertime(): Boolean
  }

  /** An error the script raised, or that stopped it. */
  class ScriptError(message: String, val interrupted: Boolean = false) : Exception(message)

  private var lua: Lua? = Lua54()

  private var utf8Buffer: ByteBuffer? = null

  val isClosed: Boolean
    get() = lua == null

  /** Runs the prelude, which sets up the sandbox and the `sf` API. */
  @Throws(ScriptError::class)
  fun start(prelude: String, memoryLimitBytes: Long) {
    val state = open()
    synchronized(state.mainState) {
      for (library in LIBRARIES) {
        state.openLibrary(library)
      }
      // Scripts don't get LuaJava's java module.
      state.pushNil()
      state.setGlobal("java")
      run(state, "prelude.lua") {
        loadText(state, prelude, "=prelude")
        state.push(callFunction)
        state.push(moduleFunction)
        state.push(overtimeFunction)
        state.push(false) // with_java
        state.push(memoryLimitBytes / 1024)
        state.push(nodeFieldsAnswer)
        state.push(nodeFieldsAnswer)
        state.pCall(7, 0)
      }
    }
  }

  /** Runs the script's main file. */
  @Throws(ScriptError::class)
  fun runMain(source: String, name: String) {
    callGlobal("__sf_main", name, source, name)
  }

  /** Calls the prelude's dispatcher with an event as JSON, and returns its answer, if any. */
  @Throws(ScriptError::class)
  fun dispatch(json: String): String? = callGlobal("__sf_dispatch", "dispatch", json)

  override fun close() {
    val state = lua ?: return
    lua = null
    synchronized(state.mainState) { state.close() }
  }

  private fun callGlobal(function: String, where: String, vararg args: String): String? {
    val state = open()
    synchronized(state.mainState) {
      return run(state, where) {
        val top = state.top
        state.getGlobal(function)
        for (arg in args) {
          pushText(state, arg)
        }
        state.pCall(args.size, 1)
        val result = if (state.isString(-1)) readText(state, -1) else null
        state.top = top
        result
      }
    }
  }

  private inline fun <T> run(state: Lua, where: String, block: () -> T): T {
    val top = state.top
    try {
      return block()
    } catch (e: LuaException) {
      state.top = top
      val message = e.message.orEmpty()
      throw ScriptError(message.ifEmpty { "$where failed" }, interrupted = isInterruption(message))
    }
  }

  private fun open(): Lua = lua ?: throw ScriptError("The script was unloaded")

  private val callFunction = JFunction { state ->
    val method = readText(state, 1).orEmpty()
    val json = if (state.isString(2)) readText(state, 2) else null
    try {
      val result = host.call(method, json)
      state.push(true)
      if (result == null) state.pushNil() else pushText(state, result)
    } catch (e: RuntimeException) {
      state.push(false)
      pushText(state, e.message ?: e.toString())
    }
    2
  }

  private val moduleFunction = JFunction { state ->
    val name = readText(state, 1).orEmpty()
    val bytes = host.loadModule(name)
    if (bytes == null) {
      state.pushNil()
    } else {
      state.push(ByteBuffer.allocateDirect(bytes.size).put(bytes).also { it.flip() })
    }
    1
  }

  private val overtimeFunction = JFunction { state ->
    state.push(host.isOvertime())
    1
  }

  // Items are passed as full snapshots to Your Reader scripts, so lazy item fields aren't used.
  private val nodeFieldsAnswer = JFunction { state ->
    state.push(false)
    pushText(state, "Item fields are in the item itself")
    2
  }

  private fun loadText(state: Lua, source: String, name: String) {
    state.load(utf8(source), name)
  }

  private fun utf8(text: String): ByteBuffer {
    val bytes = text.toByteArray()
    if (bytes.size > MAX_REUSED_BYTES) {
      return ByteBuffer.allocateDirect(bytes.size).put(bytes).also { it.flip() }
    }
    val kept = utf8Buffer
    val buffer =
      if (kept != null && kept.capacity() >= bytes.size) {
        kept
      } else {
        val size = maxOf(bytes.size, MIN_REUSED_BYTES, (kept?.capacity() ?: 0) * 2)
        ByteBuffer.allocateDirect(size.coerceAtMost(MAX_REUSED_BYTES)).also { utf8Buffer = it }
      }
    buffer.clear()
    buffer.put(bytes).flip()
    return buffer
  }

  private fun pushText(state: Lua, text: String) {
    if (text.all { it in '\u0001'..'\u007f' }) {
      state.push(text)
    } else {
      state.push(utf8(text))
    }
  }

  private fun readText(state: Lua, index: Int): String? {
    val buffer = state.toBuffer(index) ?: return null
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    return bytes.decodeToString()
  }

  companion object {
    private const val MIN_REUSED_BYTES = 4 * 1024
    private const val MAX_REUSED_BYTES = 64 * 1024
    const val OUT_OF_TIME = "The script ran out of time"
    const val OUT_OF_MEMORY = "The script used too much memory"
    private val LIBRARIES = listOf("base", "coroutine", "table", "string", "math", "utf8", "os", "debug")

    fun isInterruption(message: String): Boolean =
      OUT_OF_TIME in message || OUT_OF_MEMORY in message || "not enough memory" in message
  }
}
