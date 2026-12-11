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
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.movtery.zalithlauncher.game.path.getGameHome
import com.movtery.zalithlauncher.game.path.getVersionsHome
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import java.io.File

/**
 * Smooth Client: the one fixed game configuration of this launcher.
 */
object SmoothConfig {
    const val MC_VERSION = "1.16.5"
    const val FABRIC_VERSION = "0.18.4"

    /** Name of the one and only version folder: `versions/Smooth-1.16.5` */
    const val VERSION_NAME = "Smooth-1.16.5"

    const val MODPACK_ASSET = "smooth/modpack_1.16.5.json"
    const val OVERRIDES_ASSET = "smooth/overrides"

    /** Java major version required by Minecraft 1.16.5 */
    const val JAVA_MAJOR = 8

    /** The version json exists on disk (cheap check, no directory scan) */
    fun isGameInstalled(): Boolean =
        File(File(getVersionsHome(), VERSION_NAME), "$VERSION_NAME.json").isFile

    /** The loaded, valid Smooth version (null when it is not installed yet) */
    fun findVersion(): Version? =
        VersionsManager.versions.value.firstOrNull { it.getVersionName() == VERSION_NAME && it.isValid() }

    fun gameHome(): File = File(getGameHome())
}

/** Internet check used to show a clear message before online operations. No request is made. */
fun isOnline(context: Context): Boolean {
    val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java) ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(java.util.Locale.US, "%.0f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(java.util.Locale.US, "%.1f MB", mb)
    return String.format(java.util.Locale.US, "%.2f GB", mb / 1024.0)
}
