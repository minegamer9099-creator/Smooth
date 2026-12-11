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

package com.movtery.zalithlauncher.game.download.modpack.platform.modrinth

import java.io.File

/**
 * Smooth Client: protects the game directory from unwanted `overrides/` files of Minecraft 1.16.5 packs.
 *
 * The "Simply Optimized & Up to Date" 1.16.5 `.mrpack` was inspected. Its overrides contain:
 *  - `options.txt` written by a much newer game (`version:4438`); it would replace the user's settings
 *  - `debug-profile.json` (DataVersion 4671), a feature that does not exist in 1.16.5
 *  - configs of mods that are NOT in the pack's file list (c2me, betterblockentities, immediatelyfast,
 *    moreculling, NoChatReports, servercore, vmp, badoptimizations)
 *
 * Usage: call [begin] before the overrides are extracted and [Guard.finish] afterwards.
 * Files that existed before are restored byte-for-byte; files the pack newly created are removed.
 * Only active for Minecraft 1.16.5 packs; every other pack keeps the original behaviour.
 */
internal object SmoothPackPolicy {
    private const val TARGET_MC = "1.16.5"

    private val skipFiles = listOf(
        "options.txt",
        "debug-profile.json",
        "config/badoptimizations.txt",
        "config/betterblockentities.json",
        "config/c2me.toml",
        "config/immediatelyfast.json",
        "config/moreculling.toml",
        "config/vmp.properties",
        "config/NoChatReports/NCR-Client.json",
        "config/NoChatReports/NCR-Common.json",
        "config/NoChatReports/NCR-ServerPreferences.json",
        "config/NoChatReports/README.md",
        "config/servercore/config.yml",
        "config/servercore/optimizations.yml"
    )

    class Guard internal constructor(
        private val root: File,
        private val previous: Map<String, ByteArray?>
    ) {
        fun finish() {
            previous.forEach { (path, bytes) ->
                val file = File(root, path)
                runCatching {
                    if (bytes != null) {
                        file.parentFile?.mkdirs()
                        file.writeBytes(bytes)
                    } else if (file.isFile) {
                        file.delete()
                        // remove an empty config sub-folder the pack created
                        file.parentFile?.takeIf { it != root && it.isDirectory && it.list().isNullOrEmpty() }?.delete()
                    }
                }
            }
        }
    }

    fun begin(manifest: ModrinthManifest, root: File): Guard {
        if (manifest.getGameVersion() != TARGET_MC) return Guard(root, emptyMap())
        val previous = skipFiles.associateWith { path ->
            File(root, path).takeIf { it.isFile }?.let { runCatching { it.readBytes() }.getOrNull() }
        }
        return Guard(root, previous)
    }
}
