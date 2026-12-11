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

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.game.multirt.RuntimesManager
import com.movtery.zalithlauncher.game.renderer.Renderers
import com.movtery.zalithlauncher.setting.GameSettings
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.setting.findBestRAMAllocation
import com.movtery.zalithlauncher.utils.platform.getMaxMemoryForSettings
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Smooth Client settings: renderer info, Java info, game RAM, storage + safe cleanup, basic preferences.
 */
@Composable
fun SmoothSettingsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val rendererName = remember { runCatching { Renderers.getCurrentRenderer().getRendererName() }.getOrDefault("Krypton Wrapper") }
    val javaName = remember { RuntimesManager.getExactJreName(SmoothConfig.JAVA_MAJOR) }

    val maxRam = remember { getMaxMemoryForSettings(context).coerceAtLeast(512) }
    val recommended = remember { findBestRAMAllocation(context) }
    var ram by remember { mutableIntStateOf((GameSettings.ramAllocation.getValue() ?: recommended).coerceIn(512, maxRam)) }

    var storageRefresh by remember { mutableIntStateOf(0) }
    val usage by produceState<SmoothStorage.Usage?>(null, storageRefresh) { value = SmoothStorage.measure() }

    var anim by remember { mutableStateOf(LauncherSettings.launcherSwapAnimEnabled.getValue()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SmoothColors.Bg)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings", color = SmoothColors.Text, fontSize = 26.sp, fontWeight = FontWeight.Black)

        Section("Renderer") {
            Line("Active renderer", rendererName)
            Text(
                "Krypton Wrapper (NG-GL4ES) is the only renderer in this launcher, so there is no renderer menu.",
                color = SmoothColors.TextDim, fontSize = 12.sp
            )
        }

        Section("Java runtime") {
            Line("Runtime", javaName ?: "Java ${SmoothConfig.JAVA_MAJOR} (not unpacked yet)")
            Text("One bundled Java ${SmoothConfig.JAVA_MAJOR} runtime. No other Java version is installed.", color = SmoothColors.TextDim, fontSize = 12.sp)
        }

        Section("Game RAM") {
            Line("Allocation", "$ram MB")
            Slider(
                value = ram.toFloat(),
                onValueChange = { ram = ((it / 64f).roundToInt() * 64).coerceIn(512, maxRam) },
                onValueChangeFinished = { GameSettings.ramAllocation.save(ram) },
                valueRange = 512f..maxRam.toFloat(),
                colors = SliderDefaults.colors(thumbColor = SmoothColors.Purple, activeTrackColor = SmoothColors.Purple)
            )
            Text(
                "Recommended for this device: $recommended MB. Too much RAM makes Android close the game.",
                color = if (ram > recommended * 1.25f) SmoothColors.Warn else SmoothColors.TextDim,
                fontSize = 12.sp
            )
        }

        Section("Storage") {
            val u = usage
            if (u == null) {
                Text("Measuring…", color = SmoothColors.TextDim, fontSize = 12.sp)
            } else {
                Line("Game files (versions, libraries, assets, worlds, mods)", formatBytes(u.gameBytes))
                Line("Java runtime", formatBytes(u.runtimeBytes))
                Line("Temporary files (safe to clear)", formatBytes(u.tempBytes))
                Line("Free / total", "${formatBytes(u.freeBytes)} / ${formatBytes(u.totalBytes)}")
            }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val freed = SmoothStorage.clearTemp()
                        val text = if (freed < 0) "Wait until the running installation has finished." else "Freed ${formatBytes(freed)}."
                        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                        storageRefresh++
                    }
                }
            ) { Text("Clear temporary files", color = SmoothColors.Text) }
            Text(
                "Only temporary download and import files are removed. Worlds, mods, libraries, assets and the Java runtime are never deleted.",
                color = SmoothColors.TextDim, fontSize = 12.sp
            )
        }

        Section("Launcher") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Page switch animation", color = SmoothColors.Text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Switch(checked = anim, onCheckedChange = {
                    anim = it
                    LauncherSettings.launcherSwapAnimEnabled.save(it)
                })
            }
        }

        Text(
            "Smooth Client is based on ZalithLauncher 2 (GPLv3) by MovTery and contributors.",
            color = SmoothColors.TextDim, fontSize = 11.sp
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    SmoothCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = SmoothColors.Purple, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            content()
        }
    }
}

@Composable
private fun Line(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = SmoothColors.TextDim, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = SmoothColors.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}
