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
import android.net.Uri
import android.provider.OpenableColumns
import com.movtery.zalithlauncher.game.version.installed.VersionFolders
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipFile

/**
 * Smooth Client: reads the installed Fabric mods of the Smooth version and produces basic compatibility warnings
 * for Minecraft 1.16.5 / Fabric / Java 8.
 */
object SmoothMods {
    data class ModInfo(
        val file: File,
        val id: String?,
        val name: String,
        val version: String?,
        val warnings: List<String>
    )

    fun modsDir(gameDir: File): File = VersionFolders.MOD.getDir(gameDir)

    fun list(gameDir: File): List<ModInfo> {
        val dir = modsDir(gameDir)
        val jars = dir.listFiles { f -> f.isFile && f.name.endsWith(".jar") }?.sortedBy { it.name.lowercase() }
            ?: return emptyList()
        val parsed = jars.map { parse(it) }
        val ids = parsed.mapNotNull { it.id }
        val duplicateIds = ids.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        val hasFabricApi = ids.any { it == "fabric" || it == "fabric-api" || it.startsWith("fabric-api") }
        return parsed.map { info ->
            val extra = mutableListOf<String>()
            if (info.id != null && info.id in duplicateIds) extra += "Duplicate mod id '${info.id}' (installed more than once)"
            if (info.needsFabricApi && !hasFabricApi) extra += "Requires Fabric API, which is not installed"
            info.info.copy(warnings = info.info.warnings + extra)
        }
    }

    private class Parsed(val info: ModInfo, val id: String?, val needsFabricApi: Boolean)

    private fun parse(file: File): Parsed {
        val warnings = mutableListOf<String>()
        try {
            ZipFile(file).use { zip ->
                val entry = zip.getEntry("fabric.mod.json")
                if (entry == null) {
                    val forge = zip.getEntry("META-INF/mods.toml") != null || zip.getEntry("mcmod.info") != null
                    warnings += if (forge) "Forge mod: not compatible with Fabric" else "Not a Fabric mod (no fabric.mod.json)"
                    return Parsed(ModInfo(file, null, file.nameWithoutExtension, null, warnings), null, false)
                }
                val json = JSONObject(zip.getInputStream(entry).bufferedReader().use { it.readText() })
                val id = json.optString("id").takeIf { it.isNotEmpty() }
                val name = json.optString("name").takeIf { it.isNotEmpty() } ?: id ?: file.nameWithoutExtension
                val version = json.optString("version").takeIf { it.isNotEmpty() }
                var needsApi = false
                val depends = json.optJSONObject("depends")
                if (depends != null) {
                    if (depends.has("minecraft") && !McVersionMatcher.matches(depends.get("minecraft"))) {
                        warnings += "Not for Minecraft ${SmoothConfig.MC_VERSION} (requires ${describe(depends.get("minecraft"))})"
                    }
                    if (depends.has("java") && !McVersionMatcher.javaSatisfied(depends.get("java"), SmoothConfig.JAVA_MAJOR)) {
                        warnings += "Needs a newer Java than the bundled Java ${SmoothConfig.JAVA_MAJOR} (requires ${describe(depends.get("java"))})"
                    }
                    needsApi = depends.has("fabric") || depends.has("fabric-api")
                }
                val environment = json.optString("environment")
                if (environment == "server") warnings += "Server-only mod (has no effect on the client)"
                return Parsed(ModInfo(file, id, name, version, warnings), id, needsApi)
            }
        } catch (e: Exception) {
            warnings += "Could not read this file (not a valid jar?)"
            return Parsed(ModInfo(file, null, file.nameWithoutExtension, null, warnings), null, false)
        }
    }

    private fun describe(value: Any): String = when (value) {
        is JSONArray -> (0 until value.length()).joinToString(" or ") { value.optString(it) }
        else -> value.toString()
    }

    /**
     * Copies a user-picked `.jar` into the mods folder (once: same name or identical size+name is skipped).
     * @return a short message for the user
     */
    fun importFrom(context: Context, uri: Uri, gameDir: File): String {
        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
            ?.substringAfterLast('/')
            ?: return "Could not read the selected file."
        if (!name.endsWith(".jar", ignoreCase = true)) return "Only .jar mod files can be added."
        val dir = modsDir(gameDir)
        dir.mkdirs()
        val target = File(dir, name)
        if (target.exists()) return "$name is already installed."
        val part = File(dir, "$name.part")
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                part.outputStream().use { input.copyTo(it) }
            } ?: return "Could not open the selected file."
            if (part.renameTo(target)) "Added $name." else "Could not save $name."
        } catch (e: Exception) {
            "Failed to add $name: ${e.message ?: e}"
        } finally {
            if (part.exists()) part.delete()
        }
    }

    /** Deletes one jar from the mods folder. Only files directly inside `mods/` can be removed. */
    fun remove(gameDir: File, file: File): Boolean {
        val dir = modsDir(gameDir).canonicalFile
        if (file.canonicalFile.parentFile != dir) return false
        return file.delete()
    }
}

/** Minimal Fabric version-range matcher against the fixed target 1.16.5 (supports >=, <=, >, <, ~, ^, =, x ranges, AND/OR). */
internal object McVersionMatcher {
    private val TARGET = intArrayOf(1, 16, 5)

    fun matches(constraint: Any): Boolean = when (constraint) {
        is JSONArray -> (0 until constraint.length()).any { matchAnd(constraint.optString(it)) }
        else -> matchAnd(constraint.toString())
    }

    /** Java requirement: satisfied when the bundled major version is inside the range (">=17" is not satisfied by 8) */
    fun javaSatisfied(constraint: Any, major: Int): Boolean {
        fun one(s: String): Boolean = s.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.all { term ->
            val n = term.dropWhile { !it.isDigit() }.takeWhile { it.isDigit() }.toIntOrNull() ?: return@all true
            when {
                term.startsWith(">=") -> major >= n
                term.startsWith(">") -> major > n
                term.startsWith("<=") -> major <= n
                term.startsWith("<") -> major < n
                else -> major == n
            }
        }
        return when (constraint) {
            is JSONArray -> (0 until constraint.length()).any { one(constraint.optString(it)) }
            else -> one(constraint.toString())
        }
    }

    private fun matchAnd(s: String): Boolean =
        s.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.all { matchTerm(it) }

    private fun parse(v: String): List<Int?> =
        v.dropWhile { !it.isDigit() && it != '*' && it != 'x' && it != 'X' }
            .split('.')
            .map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() }

    /** compares TARGET with [b]; wildcards / missing parts compare equal */
    private fun compare(b: List<Int?>): Int {
        for (i in 0 until 3) {
            val bv = b.getOrNull(i) ?: return 0
            if (TARGET[i] != bv) return TARGET[i].compareTo(bv)
        }
        return 0
    }

    private fun matchTerm(t: String): Boolean {
        if (t == "*") return true
        return when {
            t.startsWith(">=") -> compare(parse(t.substring(2))) >= 0
            t.startsWith("<=") -> compare(parse(t.substring(2))) <= 0
            t.startsWith(">") -> compare(parse(t.substring(1))) > 0
            t.startsWith("<") -> compare(parse(t.substring(1))) < 0
            t.startsWith("~") -> {
                val v = parse(t.substring(1))
                val fixed = minOf(v.size, 2)
                (0 until fixed).all { v[it] == null || v[it] == TARGET[it] } &&
                    (v.size < 3 || compare(v) >= 0)
            }
            t.startsWith("^") -> {
                val v = parse(t.substring(1))
                (v.firstOrNull() == null || v[0] == TARGET[0]) && compare(v) >= 0
            }
            t.startsWith("=") -> compare(parse(t.substring(1))) == 0
            else -> compare(parse(t)) == 0
        }
    }
}
