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
import com.movtery.zalithlauncher.game.addons.modloader.fabriclike.fabric.FabricVersion
import com.movtery.zalithlauncher.game.download.game.GameDownloadInfo
import com.movtery.zalithlauncher.game.download.game.GameInstaller
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Smooth Client: installs Minecraft 1.16.5 + Fabric Loader 0.18.4 through ZalithLauncher's own [GameInstaller].
 * Lives in an object so a running install survives screen changes.
 * Fabric API is NOT installed here: the optional modpack ships its own Fabric API (no duplicates).
 */
object SmoothInstaller {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _installer = MutableStateFlow<GameInstaller?>(null)
    /** Non-null while an installation is running */
    val installer: StateFlow<GameInstaller?> = _installer.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    /** Last installation error (null when none) */
    val error: StateFlow<String?> = _error.asStateFlow()

    fun installGame(context: Context) {
        if (_installer.value != null) return
        _error.value = null
        val info = GameDownloadInfo(
            gameVersion = SmoothConfig.MC_VERSION,
            customVersionName = SmoothConfig.VERSION_NAME,
            fabric = FabricVersion(SmoothConfig.MC_VERSION, SmoothConfig.FABRIC_VERSION, true)
        )
        val installer = GameInstaller(context.applicationContext, info, scope)
        _installer.value = installer
        installer.installGame(
            onInstalled = { version ->
                _installer.value = null
                VersionsManager.refresh("[Smooth] GameInstaller.onInstalled", version)
            },
            onError = { th ->
                _installer.value = null
                _error.value = th.message ?: th.toString()
            },
            onGameAlreadyInstalled = {
                _installer.value = null
                VersionsManager.refresh("[Smooth] already installed", SmoothConfig.VERSION_NAME)
            }
        )
    }

    fun cancel() {
        _installer.value?.cancelInstall()
        _installer.value = null
    }
}
