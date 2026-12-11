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

import android.os.StatFs
import com.movtery.zalithlauncher.path.PathManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Smooth Client: storage statistics and safe cleanup.
 * Cleanup only touches launcher TEMPORARY directories and `*.part` files. It never touches
 * saves, mods, versions, libraries, assets, runtimes or any other required game / user data.
 */
object SmoothStorage {
    data class Usage(
        val gameBytes: Long,
        val runtimeBytes: Long,
        val tempBytes: Long,
        val freeBytes: Long,
        val totalBytes: Long
    )

    private val _cached = MutableStateFlow<Usage?>(null)
    /** Last measurement. The game directory is only scanned on demand (never in the background). */
    val cached: StateFlow<Usage?> = _cached.asStateFlow()

    /** Cheap: one StatFs call, no directory scan */
    fun freeBytes(): Long = StatFs(PathManager.DIR_FILES_PRIVATE.absolutePath).availableBytes

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    /** Directories that only hold temporary download / import data */
    private fun tempDirs(): List<File> = listOf(
        PathManager.DIR_CACHE_GAME_DOWNLOADER,
        PathManager.DIR_CACHE_MODPACK_DOWNLOADER,
        PathManager.DIR_IMAGE_CACHE
    )

    private fun partFiles(): List<File> {
        val mods = SmoothConfig.findVersion()?.let { SmoothMods.modsDir(it.getGameDir()) } ?: return emptyList()
        return mods.listFiles { f -> f.isFile && f.name.endsWith(".part") }?.toList() ?: emptyList()
    }

    suspend fun measure(): Usage = withContext(Dispatchers.IO) {
        val home = SmoothConfig.gameHome()
        val runtimes = PathManager.DIR_MULTIRT
        val runtimeBytes = dirSize(runtimes)
        val insideHome = runtimes.absolutePath.startsWith(home.absolutePath)
        val gameBytes = dirSize(home) - if (insideHome) runtimeBytes else 0L
        val tempBytes = tempDirs().sumOf { dirSize(it) } + partFiles().sumOf { it.length() }
        val stat = StatFs(PathManager.DIR_FILES_PRIVATE.absolutePath)
        Usage(
            gameBytes = gameBytes.coerceAtLeast(0L),
            runtimeBytes = runtimeBytes,
            tempBytes = tempBytes,
            freeBytes = stat.availableBytes,
            totalBytes = stat.totalBytes
        ).also { _cached.value = it }
    }

    /** @return freed bytes, or -1 when an installation is running (nothing was deleted) */
    suspend fun clearTemp(): Long = withContext(Dispatchers.IO) {
        if (SmoothInstaller.installer.value != null || SmoothModpack.running.value) return@withContext -1L
        var freed = 0L
        tempDirs().forEach { dir ->
            dir.listFiles()?.forEach { child ->
                freed += if (child.isDirectory) dirSize(child) else child.length()
                child.deleteRecursively()
            }
        }
        partFiles().forEach { f ->
            freed += f.length()
            f.delete()
        }
        freed
    }
}
