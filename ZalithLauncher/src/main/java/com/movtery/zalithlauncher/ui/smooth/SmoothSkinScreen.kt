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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.context.copyLocalFile
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.isLocalAccount
import com.movtery.zalithlauncher.game.account.wardrobe.SkinModelType
import com.movtery.zalithlauncher.game.account.wardrobe.SkinType
import com.movtery.zalithlauncher.game.account.wardrobe.getLocalUUIDWithSkinModel
import com.movtery.zalithlauncher.game.account.wardrobe.isSlimModel
import com.movtery.zalithlauncher.game.account.wardrobe.isValid
import com.movtery.zalithlauncher.game.account.wardrobe.validateSkinFile
import com.movtery.zalithlauncher.path.PathManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Smooth Client skin page: import a local skin png, preview it (Classic / Slim) and apply it to the offline account.
 * Uses no online skin service. Skins of online (Microsoft) accounts are managed on the Account page.
 */
@Composable
fun SmoothSkinScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val account by AccountsManager.currentAccountFlow.collectAsState()

    var pickedFile by remember { mutableStateOf<File?>(null) }
    var classicFormat by remember { mutableStateOf(false) }
    var model by remember { mutableStateOf(SkinModelType.STEVE) }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val cache = File(PathManager.DIR_IMAGE_CACHE, "skin_pick_${UUID.randomUUID()}.png")
                    context.copyLocalFile(uri, cache)
                    val type = validateSkinFile(cache)
                    if (!type.isValid()) {
                        cache.delete()
                        null
                    } else {
                        Triple(cache, type == SkinType.Classic, if (type == SkinType.DualLayer && cache.isSlimModel()) SkinModelType.ALEX else SkinModelType.STEVE)
                    }
                }.getOrNull()
            }
            busy = false
            if (result == null) {
                Toast.makeText(context, "Invalid skin. Use a 64x64 or 64x32 PNG.", Toast.LENGTH_LONG).show()
            } else {
                pickedFile?.delete()
                pickedFile = result.first
                classicFormat = result.second
                model = result.third
            }
        }
    }

    val current = account
    val canApply = current != null && current.isLocalAccount()
    val previewFile = pickedFile ?: current?.takeIf { it.hasSkinFile }?.getSkinFile()
    val slim = if (pickedFile != null) model == SkinModelType.ALEX else current?.skinModelType == SkinModelType.ALEX

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(SmoothColors.Bg)
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        SmoothCard(Modifier.width(220.dp).fillMaxHeight()) {
            Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                SkinPreview(
                    skinFile = previewFile,
                    slim = slim,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                Text(current?.username ?: "No account", color = SmoothColors.Text, fontWeight = FontWeight.Bold)
            }
        }

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Skin Settings", color = SmoothColors.Text, fontSize = 26.sp, fontWeight = FontWeight.Black)
            when {
                current == null -> Text("Add an account first (Account tab).", color = SmoothColors.TextDim, fontSize = 13.sp)
                !canApply -> Text(
                    "This is an online account. Its skin is managed on the Account page or on minecraft.net. Local skins can be applied to offline accounts.",
                    color = SmoothColors.TextDim, fontSize = 13.sp
                )
                else -> Text("Import a skin from your device and apply it to ${current?.username}.", color = SmoothColors.TextDim, fontSize = 13.sp)
            }

            OutlinedButton(onClick = { picker.launch(arrayOf("image/png")) }, enabled = canApply && !busy) {
                Text(if (busy) "Reading…" else "Import skin (.png)", color = SmoothColors.Text)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = model == SkinModelType.STEVE,
                    onClick = { model = SkinModelType.STEVE },
                    label = { Text("Classic (4px arms)") },
                    enabled = canApply
                )
                FilterChip(
                    selected = model == SkinModelType.ALEX,
                    onClick = { if (!classicFormat) model = SkinModelType.ALEX },
                    label = { Text("Slim (3px arms)") },
                    enabled = canApply && !classicFormat
                )
            }
            if (classicFormat) {
                Text("Old 64x32 skins only support the Classic model.", color = SmoothColors.Warn, fontSize = 12.sp)
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    val file = pickedFile
                    val acc = current
                    if (file != null && acc != null) {
                        scope.launch {
                            busy = true
                            val ok = withContext(Dispatchers.IO) {
                                runCatching {
                                    if (!validateSkinFile(file).isValid()) {
                                        false
                                    } else {
                                        acc.skinModelType = model
                                        acc.profileId = getLocalUUIDWithSkinModel(acc.username, model)
                                        val target = acc.getSkinFile()
                                        target.parentFile?.mkdirs()
                                        file.copyTo(target, true)
                                        file.delete()
                                        AccountsManager.suspendSaveAccount(acc)
                                        AccountsManager.refreshWardrobe()
                                        true
                                    }
                                }.getOrDefault(false)
                            }
                            busy = false
                            if (ok) {
                                pickedFile = null
                            }
                            Toast.makeText(context, if (ok) "Skin applied." else "Could not apply the skin.", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                enabled = canApply && pickedFile != null && !busy,
                colors = ButtonDefaults.buttonColors(containerColor = SmoothColors.Purple)
            ) { Text("Apply skin") }
        }
    }
}
