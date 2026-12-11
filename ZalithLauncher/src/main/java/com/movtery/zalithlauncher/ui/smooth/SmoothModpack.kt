/*
 * Zalith Launcher 2 (Smooth Client modifications)
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.smooth

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Smooth Client: optional "Simply Optimized & Up to Date" (Minecraft 1.16.5) modpack installation.
 *
 * Only the pack's metadata (file list, sizes, SHA-1) is bundled in the APK (assets/smooth/modpack_1.16.5.json,
 * taken from the pack's modrinth.index.json). The mod jars are downloaded on demand, verified with SHA-1,
 * and written straight into the game's `mods` folder of the Smooth version.
 *  - a jar that already exists with the right SHA-1 is not downloaded again
 *  - a jar with identical content under another file name is treated as already installed (no duplicate)
 *  - config files from the pack are copied only when the user does not have that file yet
 *  - user worlds, options.txt and other mods are never touched
 */
object SmoothModpack {
    data class Entry(val path: String, val url: String, val size: Long, val sha1: String) {
        val fileName: String get() = path.substringAfterLast('/')
    }

    data class Progress(val done: Int, val total: Int, val current: String)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val _progress = MutableStateFlow(Progress(0, 0, ""))
    val progress: StateFlow<Progress> = _progress.asStateFlow()

    /** Result text of the last run (null while nothing happened yet) */
    private val _result = MutableStateFlow<String?>(null)
    val result: StateFlow<String?> = _result.asStateFlow()

    fun loadEntries(context: Context): List<Entry> {
        val text = context.assets.open(SmoothConfig.MODPACK_ASSET).bufferedReader().use { it.readText() }
        val files = JSONObject(text).getJSONArray("files")
        return (0 until files.length()).map { i ->
            val o = files.getJSONObject(i)
            Entry(o.getString("path"), o.getString("url"), o.getLong("size"), o.getString("sha1"))
        }
    }

    /** Entries that are not present yet (by file name or by identical content) */
    fun missingEntries(context: Context, gameDir: File): List<Entry> =
        loadEntries(context).filterNot { isPresent(it, gameDir) }

    private fun isPresent(entry: Entry, gameDir: File): Boolean {
        val target = File(gameDir, entry.path)
        if (target.isFile && target.length() == entry.size && sha1Of(target) == entry.sha1) return true
        val dir = target.parentFile ?: return false
        return dir.listFiles { f -> f.isFile && f.name.endsWith(".jar") && f.length() == entry.size }
            ?.any { sha1Of(it) == entry.sha1 } == true
    }

    fun cancel() {
        job?.cancel()
    }

    fun install(context: Context, gameDir: File) {
        if (_running.value) return
        val app = context.applicationContext
        _running.value = true
        _result.value = null
        job = scope.launch {
            var failed = 0
            var downloaded = 0
            try {
                val entries = loadEntries(app)
                _progress.value = Progress(0, entries.size, "")
                entries.forEachIndexed { index, entry ->
                    if (!isActive) return@launch
                    _progress.value = Progress(index, entries.size, entry.fileName)
                    if (isPresent(entry, gameDir)) return@forEachIndexed
                    val ok = runCatching { download(entry, File(gameDir, entry.path)) }.getOrDefault(false)
                    if (ok) downloaded++ else failed++
                }
                copyConfigs(app, gameDir)
                _progress.value = Progress(entries.size, entries.size, "")
                _result.value = if (failed == 0) {
                    "Modpack ready ($downloaded downloaded, ${entries.size - downloaded} already present)."
                } else {
                    "$failed file(s) failed. Check your internet connection and try again."
                }
            } catch (e: Exception) {
                _result.value = "Modpack installation failed: ${e.message ?: e}"
            } finally {
                _running.value = false
            }
        }
    }

    /** Downloads to a `.part` file, verifies SHA-1, then renames. The `.part` file is always cleaned up on failure. */
    private fun download(entry: Entry, target: File): Boolean {
        target.parentFile?.mkdirs()
        val part = File(target.parentFile, target.name + ".part")
        part.delete()
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(entry.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                instanceFollowRedirects = true
            }
            if (connection.responseCode !in 200..299) return false
            val digest = MessageDigest.getInstance("SHA-1")
            connection.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                }
            }
            if (toHex(digest.digest()) != entry.sha1) return false
            target.delete()
            return part.renameTo(target)
        } finally {
            connection?.disconnect()
            if (part.exists()) part.delete()
        }
    }

    /** Copies the pack's own config files, but never overwrites a file the user already has. */
    private fun copyConfigs(context: Context, gameDir: File) {
        fun walk(assetPath: String, relative: String) {
            val children = context.assets.list(assetPath) ?: return
            if (children.isEmpty()) {
                val target = File(gameDir, relative)
                if (!target.exists()) {
                    target.parentFile?.mkdirs()
                    context.assets.open(assetPath).use { input -> target.outputStream().use { input.copyTo(it) } }
                }
            } else {
                children.forEach { walk("$assetPath/$it", if (relative.isEmpty()) it else "$relative/$it") }
            }
        }
        walk(SmoothConfig.OVERRIDES_ASSET, "")
    }

    private fun sha1Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-1")
        file.inputStream().use { input ->
            val buffer = ByteArray(32 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return toHex(digest.digest())
    }

    private fun toHex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }
}
