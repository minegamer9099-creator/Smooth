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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.coroutine.TaskStage
import com.movtery.zalithlauncher.coroutine.TitledTask
import com.movtery.zalithlauncher.game.multirt.RuntimesManager
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.ui.resolveAndroidString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Smooth Client download page. Shows ONLY the four required components, the optional modpack and the local mods.
 */
@Composable
fun SmoothDownloadScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val versions by VersionsManager.versions.collectAsState()
    val installer by SmoothInstaller.installer.collectAsState()
    val installError by SmoothInstaller.error.collectAsState()
    val modpackRunning by SmoothModpack.running.collectAsState()
    val modpackProgress by SmoothModpack.progress.collectAsState()
    val modpackResult by SmoothModpack.result.collectAsState()

    val version = remember(versions) { versions.firstOrNull { it.getVersionName() == SmoothConfig.VERSION_NAME && it.isValid() } }
    val gameInstalled = version != null
    val javaInstalled = remember(versions, installer) { RuntimesManager.getExactJreName(SmoothConfig.JAVA_MAJOR) != null }
    val gameDir: File? = version?.getGameDir()

    var online by remember { mutableStateOf(isOnline(context)) }
    var modsRefresh by remember { mutableIntStateOf(0) }
    var pendingRemove by remember { mutableStateOf<SmoothMods.ModInfo?>(null) }

    val fabricInstalled by produceState(false, gameInstalled) {
        value = withContext(Dispatchers.IO) {
            if (!gameInstalled) false else runCatching {
                File(File(File(com.movtery.zalithlauncher.game.path.getVersionsHome()), SmoothConfig.VERSION_NAME), "${SmoothConfig.VERSION_NAME}.json")
                    .readText().contains("fabric-loader")
            }.getOrDefault(false)
        }
    }

    val missingPack by produceState(emptyList<SmoothModpack.Entry>(), gameDir, modpackRunning, modsRefresh) {
        value = withContext(Dispatchers.IO) {
            if (gameDir == null) emptyList() else runCatching { SmoothModpack.missingEntries(context, gameDir) }.getOrDefault(emptyList())
        }
    }
    val packTotal = remember { runCatching { SmoothModpack.loadEntries(context) }.getOrDefault(emptyList()) }

    val mods by produceState(emptyList<SmoothMods.ModInfo>(), gameDir, modpackRunning, modsRefresh) {
        value = withContext(Dispatchers.IO) {
            if (gameDir == null) emptyList() else runCatching { SmoothMods.list(gameDir) }.getOrDefault(emptyList())
        }
    }

    val pickMod = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && gameDir != null) {
            scope.launch {
                val message = withContext(Dispatchers.IO) { SmoothMods.importFrom(context, uri, gameDir) }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                modsRefresh++
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SmoothColors.Bg)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Download", color = SmoothColors.Text, fontSize = 26.sp, fontWeight = FontWeight.Black)
        Text(
            "Only what Minecraft ${SmoothConfig.MC_VERSION} needs. Existing verified files are reused, never downloaded twice.",
            color = SmoothColors.TextDim, fontSize = 12.sp
        )
        Text(
            "Free storage: ${formatBytes(SmoothStorage.freeBytes())}",
            color = SmoothColors.TextDim, fontSize = 12.sp
        )

        if (!online) {
            NoticeCard("No internet connection. Downloads need internet; the launcher and already installed worlds still work offline.") {
                TextButton(onClick = { online = isOnline(context) }) { Text("Check again", color = SmoothColors.Purple) }
            }
        }
        installError?.let { NoticeCard("Installation failed: $it", error = true) {} }

        // 1) Minecraft
        ComponentCard(
            title = "Minecraft ${SmoothConfig.MC_VERSION}",
            detail = "Client, libraries and assets (size is reported while downloading)",
            status = when {
                installer != null -> "Installing…"
                gameInstalled -> "Installed"
                else -> "Not installed"
            },
            ok = gameInstalled
        ) {
            if (installer != null) {
                OutlinedButton(onClick = { SmoothInstaller.cancel() }) { Text("Cancel", color = SmoothColors.Text) }
            } else if (!gameInstalled) {
                Button(
                    onClick = {
                        online = isOnline(context)
                        if (online) SmoothInstaller.installGame(context)
                    },
                    enabled = online,
                    colors = ButtonDefaults.buttonColors(containerColor = SmoothColors.Purple)
                ) { Text(if (online) "Install" else "Needs internet") }
            }
        }
        // 2) Fabric
        ComponentCard(
            title = "Fabric Loader ${SmoothConfig.FABRIC_VERSION}",
            detail = "Installed together with Minecraft; Fabric API comes with the optional modpack",
            status = when {
                installer != null -> "Installing…"
                fabricInstalled -> "Installed"
                else -> "Not installed"
            },
            ok = fabricInstalled
        ) {}
        // 3) Java
        ComponentCard(
            title = "Java ${SmoothConfig.JAVA_MAJOR} Runtime",
            detail = "Only one runtime. Bundled with the app and unpacked on first start (no download needed)",
            status = if (javaInstalled) "Installed" else "Not unpacked yet",
            ok = javaInstalled
        ) {}
        // 4) Renderer
        ComponentCard(
            title = "Krypton Wrapper Renderer",
            detail = "Default renderer, included in the app (libng_gl4es.so, about 6.5 MB)",
            status = "Included",
            ok = true
        ) {}

        installer?.let { TaskList(it.tasksFlow.collectAsState().value) }

        // Optional modpack
        Spacer(Modifier.height(6.dp))
        Text("Optional modpack", color = SmoothColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        val packBytes = missingPack.sumOf { it.size }
        ComponentCard(
            title = "Simply Optimized & Up to Date",
            detail = "${packTotal.size} Fabric mods for ${SmoothConfig.MC_VERSION} (Sodium, Lithium, FerriteCore, ModernFix, …). " +
                if (missingPack.isEmpty() && gameInstalled) "Everything is already present." else "To download: ${formatBytes(packBytes)} (${missingPack.size} files).",
            status = when {
                modpackRunning -> "Installing ${modpackProgress.done}/${modpackProgress.total}"
                !gameInstalled -> "Install the game first"
                missingPack.isEmpty() -> "Installed"
                else -> "Optional"
            },
            ok = gameInstalled && missingPack.isEmpty()
        ) {
            if (modpackRunning) {
                OutlinedButton(onClick = { SmoothModpack.cancel() }) { Text("Cancel", color = SmoothColors.Text) }
            } else if (gameInstalled && missingPack.isNotEmpty()) {
                Button(
                    onClick = {
                        online = isOnline(context)
                        if (online && gameDir != null) SmoothModpack.install(context, gameDir)
                    },
                    enabled = online,
                    colors = ButtonDefaults.buttonColors(containerColor = SmoothColors.Purple)
                ) { Text(if (online) "Install modpack" else "Needs internet") }
            }
        }
        if (modpackRunning) {
            val fraction = if (modpackProgress.total == 0) 0f else modpackProgress.done.toFloat() / modpackProgress.total
            LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth(), color = SmoothColors.Purple)
            Text(modpackProgress.current, color = SmoothColors.TextDim, fontSize = 11.sp)
        }
        modpackResult?.let { Text(it, color = SmoothColors.TextDim, fontSize = 12.sp) }

        // Local mods
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mods (${mods.size})", color = SmoothColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { pickMod.launch(arrayOf("*/*")) }, enabled = gameInstalled) {
                Text("Add mod (.jar)", color = SmoothColors.Text)
            }
        }
        if (!gameInstalled) {
            Text("Install the game to manage mods.", color = SmoothColors.TextDim, fontSize = 12.sp)
        } else if (mods.isEmpty()) {
            Text("No mods installed. Only Fabric mods for Minecraft ${SmoothConfig.MC_VERSION} work.", color = SmoothColors.TextDim, fontSize = 12.sp)
        }
        mods.forEach { mod ->
            SmoothCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = mod.name + (mod.version?.let { "  $it" } ?: ""),
                            color = SmoothColors.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1
                        )
                        Text(mod.file.name, color = SmoothColors.TextDim, fontSize = 11.sp, maxLines = 1)
                        mod.warnings.forEach { Text("⚠ $it", color = SmoothColors.Warn, fontSize = 11.sp) }
                    }
                    TextButton(onClick = { pendingRemove = mod }) { Text("Remove", color = SmoothColors.Error) }
                }
            }
        }
    }

    pendingRemove?.let { mod ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            title = { Text("Remove mod?") },
            text = { Text("${mod.file.name} will be deleted from the mods folder.") },
            confirmButton = {
                TextButton(onClick = {
                    gameDir?.let { SmoothMods.remove(it, mod.file) }
                    pendingRemove = null
                    modsRefresh++
                }) { Text("Remove", color = SmoothColors.Error) }
            },
            dismissButton = { TextButton(onClick = { pendingRemove = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ComponentCard(
    title: String,
    detail: String,
    status: String,
    ok: Boolean,
    action: @Composable () -> Unit
) {
    SmoothCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = SmoothColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(detail, color = SmoothColors.TextDim, fontSize = 12.sp)
                Text(status, color = if (ok) SmoothColors.Green else SmoothColors.Purple, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            action()
        }
    }
}

@Composable
private fun NoticeCard(text: String, error: Boolean = false, action: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background((if (error) SmoothColors.Error else SmoothColors.Warn).copy(alpha = 0.15f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = SmoothColors.Text, fontSize = 12.sp, modifier = Modifier.weight(1f))
        action()
    }
}

@Composable
private fun TaskList(tasks: List<TitledTask>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tasks.forEach { TaskLine(it) }
    }
}

@Composable
private fun TaskLine(titled: TitledTask) {
    val stage by titled.task.stage.collectAsState()
    val progress by titled.task.progress.collectAsState()
    val rate by titled.task.rateBytesPerSec.collectAsState()
    if (stage != TaskStage.RUNNING) return
    Column(Modifier.fillMaxWidth()) {
        Text(resolveAndroidString(titled.title).text, color = SmoothColors.Text, fontSize = 12.sp, maxLines = 1)
        if (progress < 0f) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = SmoothColors.Purple, trackColor = Color(0x22FFFFFF))
        } else {
            LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(), color = SmoothColors.Purple, trackColor = Color(0x22FFFFFF))
        }
        rate?.let { Text("${formatBytes(it)}/s", color = SmoothColors.TextDim, fontSize = 10.sp) }
    }
}
