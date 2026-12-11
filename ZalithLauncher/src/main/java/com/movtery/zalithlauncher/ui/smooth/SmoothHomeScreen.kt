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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.isLocalAccount
import com.movtery.zalithlauncher.game.account.wardrobe.SkinModelType
import com.movtery.zalithlauncher.game.multirt.RuntimesManager
import com.movtery.zalithlauncher.game.renderer.Renderers
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionsManager

/**
 * Smooth Client home screen: skin preview, fixed version indicators, renderer, PLAY button, small storage line.
 */
@Composable
fun SmoothHomeScreen(
    onPlay: (Version) -> Unit,
    onOpenDownload: () -> Unit,
    onOpenAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    val account by AccountsManager.currentAccountFlow.collectAsState()
    val versions by VersionsManager.versions.collectAsState()
    val installer by SmoothInstaller.installer.collectAsState()
    val storage by SmoothStorage.cached.collectAsState()

    val version = remember(versions) { versions.firstOrNull { it.getVersionName() == SmoothConfig.VERSION_NAME && it.isValid() } }
    val javaReady = remember(versions, installer) { RuntimesManager.getExactJreName(SmoothConfig.JAVA_MAJOR) != null }
    val rendererName = remember { runCatching { Renderers.getCurrentRenderer().getRendererName() }.getOrDefault("Krypton Wrapper") }
    val freeBytes = remember(versions, installer) { SmoothStorage.freeBytes() }

    val playLabel = when {
        installer != null -> "INSTALLING…"
        version == null -> "INSTALL"
        else -> "PLAY"
    }
    val status = when {
        installer != null -> "Installing Minecraft ${SmoothConfig.MC_VERSION} + Fabric…"
        version == null -> "Not installed yet. Tap INSTALL to open the Download page."
        !javaReady -> "Java ${SmoothConfig.JAVA_MAJOR} runtime is not ready yet."
        account == null -> "Add an account to play (offline accounts work without internet)."
        else -> "Ready to play."
    }

    Box(modifier.fillMaxSize()) {
        PixelBackground()
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SmoothCard(Modifier.width(190.dp).fillMaxHeight()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SkinPreview(
                        skinFile = account?.takeIf { it.hasSkinFile }?.getSkinFile(),
                        slim = account?.skinModelType == SkinModelType.ALEX,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = account?.username ?: "No account",
                        color = SmoothColors.Text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1
                    )
                    Text(
                        text = when {
                            account == null -> "Tap Account to add one"
                            account?.isLocalAccount() == true -> "Offline account"
                            else -> "Online account"
                        },
                        color = SmoothColors.TextDim,
                        fontSize = 12.sp
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("MINECRAFT JAVA EDITION", color = SmoothColors.TextDim, fontSize = 12.sp, letterSpacing = 2.sp)
                    Text("Smooth Client", color = SmoothColors.Text, fontSize = 34.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InfoChip("Minecraft ${SmoothConfig.MC_VERSION}")
                        InfoChip("Fabric Loader ${SmoothConfig.FABRIC_VERSION}")
                        InfoChip("Renderer: $rendererName")
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(status, color = SmoothColors.TextDim, fontSize = 13.sp)
                }

                Column(horizontalAlignment = Alignment.Start) {
                    Button(
                        onClick = {
                            when {
                                installer != null -> Unit
                                version == null -> onOpenDownload()
                                account == null -> onOpenAccount()
                                else -> onPlay(version)
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SmoothColors.Green,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.width(280.dp).height(64.dp)
                    ) {
                        Text(playLabel, fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp, textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = buildString {
                            append("Free: ").append(formatBytes(freeBytes))
                            storage?.let { append("   •   Game: ").append(formatBytes(it.gameBytes + it.runtimeBytes)) }
                        },
                        color = SmoothColors.TextDim,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoChip(text: String) {
    Box(
        modifier = Modifier
            .background(SmoothColors.Purple.copy(alpha = 0.18f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(text, color = SmoothColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

/** Static Minecraft-style block skyline. Drawn once, no animation, almost no GPU cost. */
@Composable
private fun PixelBackground() {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(
            Brush.verticalGradient(
                listOf(Color(0xFF050507), Color(0xFF150C2B), Color(0xFF2A1650))
            )
        )
        val block = 28.dp.toPx()
        val cols = (size.width / block).toInt() + 1
        for (c in 0 until cols) {
            val rows = 2 + ((c * 7919) % 5) / 2
            for (r in 0 until rows) {
                val color = if (r == rows - 1) Color(0xFF2E7D32).copy(alpha = 0.55f) else Color(0xFF4E342E).copy(alpha = 0.5f)
                drawRect(
                    color = color,
                    topLeft = Offset(c * block, size.height - (r + 1) * block),
                    size = Size(block - 2f, block - 2f)
                )
            }
        }
    }
}
