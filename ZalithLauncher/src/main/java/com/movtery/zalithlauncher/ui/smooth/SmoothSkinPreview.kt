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

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min

/**
 * Lightweight 2D front-view skin preview (no 3D engine, no extra dependency).
 * Reads a 64x64 / 64x32 skin png. [slim] selects the 3px (Alex) arms instead of 4px (Steve/classic).
 */
@Composable
fun SkinPreview(skinFile: File?, slim: Boolean, modifier: Modifier = Modifier) {
    val bitmap by produceState<ImageBitmap?>(null, skinFile, skinFile?.lastModified()) {
        value = withContext(Dispatchers.IO) {
            if (skinFile != null && skinFile.isFile) {
                runCatching { BitmapFactory.decodeFile(skinFile.absolutePath)?.asImageBitmap() }.getOrNull()
            } else null
        }
    }
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val unit = min(size.width / 16f, size.height / 32f)
            val left = (size.width - unit * 16f) / 2f
            val top = (size.height - unit * 32f) / 2f
            drawSkinFront(bitmap, slim, unit, Offset(left, top))
        }
    }
}

private fun DrawScope.part(
    skin: ImageBitmap?,
    srcX: Int, srcY: Int, srcW: Int, srcH: Int,
    dstX: Float, dstY: Float, unit: Float,
    fallback: Color
) {
    val dx = dstX.toInt()
    val dy = dstY.toInt()
    val dw = (srcW * unit).toInt().coerceAtLeast(1)
    val dh = (srcH * unit).toInt().coerceAtLeast(1)
    if (skin == null) {
        drawRect(fallback, Offset(dx.toFloat(), dy.toFloat()), Size(dw.toFloat(), dh.toFloat()))
    } else {
        drawImage(
            image = skin,
            srcOffset = IntOffset(srcX, srcY),
            srcSize = IntSize(srcW, srcH),
            dstOffset = IntOffset(dx, dy),
            dstSize = IntSize(dw, dh),
            filterQuality = FilterQuality.None
        )
    }
}

private fun DrawScope.drawSkinFront(skin: ImageBitmap?, slim: Boolean, u: Float, origin: Offset) {
    val modern = skin != null && skin.height >= 64
    val armW = if (slim) 3 else 4
    val bodyX = origin.x + 4f * u
    val skinColor = Color(0xFFC69C6D)
    val shirt = Color(0xFF8B5CF6)
    val pants = Color(0xFF3B2F6B)

    // head, then hat layer
    part(skin, 8, 8, 8, 8, bodyX, origin.y, u, skinColor)
    if (skin != null) part(skin, 40, 8, 8, 8, bodyX, origin.y, u, Color.Transparent)
    // body
    part(skin, 20, 20, 8, 12, bodyX, origin.y + 8f * u, u, shirt)
    // arms (right arm of the character is on the viewer's left)
    val armY = origin.y + 8f * u
    val rightArmX = bodyX - armW * u
    val leftArmX = bodyX + 8f * u
    part(skin, 44, 20, armW, 12, rightArmX, armY, u, skinColor)
    if (modern) part(skin, 36, 52, armW, 12, leftArmX, armY, u, skinColor)
    else part(skin, 44, 20, armW, 12, leftArmX, armY, u, skinColor)
    // legs
    val legY = origin.y + 20f * u
    part(skin, 4, 20, 4, 12, bodyX, legY, u, pants)
    if (modern) part(skin, 20, 52, 4, 12, bodyX + 4f * u, legY, u, pants)
    else part(skin, 4, 20, 4, 12, bodyX + 4f * u, legY, u, pants)
    // second layer (64x64 skins only): jacket, sleeves, pants
    if (modern && skin != null) {
        part(skin, 20, 36, 8, 12, bodyX, origin.y + 8f * u, u, Color.Transparent)
        part(skin, 44, 36, armW, 12, rightArmX, armY, u, Color.Transparent)
        part(skin, 52, 52, armW, 12, leftArmX, armY, u, Color.Transparent)
        part(skin, 4, 36, 4, 12, bodyX, legY, u, Color.Transparent)
        part(skin, 4, 52, 4, 12, bodyX + 4f * u, legY, u, Color.Transparent)
    }
}
