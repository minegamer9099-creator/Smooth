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

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.R

/** Smooth Client palette: black background, purple accents, green play button. */
object SmoothColors {
    val Bg = Color(0xFF050507)
    val Surface = Color(0xFF0D0A15)
    val Purple = Color(0xFF8B5CF6)
    val PurpleDark = Color(0xFF5B21B6)
    val Green = Color(0xFF22C55E)
    val GreenDark = Color(0xFF15803D)
    val Text = Color(0xFFF4F1FF)
    val TextDim = Color(0xFF9A93B5)
    val Warn = Color(0xFFF59E0B)
    val Error = Color(0xFFEF4444)
    val Border = Color(0x26FFFFFF)
}

/** Rounded translucent "glass" card (no blur: cheap to draw on low-end GPUs). */
@Composable
fun SmoothCard(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0x1AFFFFFF), Color(0x0AFFFFFF))))
            .border(1.dp, SmoothColors.Border, shape),
        content = content
    )
}

enum class SmoothTab(val label: String, val icon: Int) {
    Home("Home", R.drawable.ic_home_filled),
    Skin("Skin Settings", R.drawable.ic_checkroom),
    Account("Account", R.drawable.ic_person_filled),
    Download("Download", R.drawable.ic_download_2_filled),
    Settings("Settings", R.drawable.ic_settings_filled)
}

@Composable
fun SmoothSidebar(
    selected: SmoothTab?,
    onSelect: (SmoothTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(88.dp)
            .background(SmoothColors.Surface)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "SMOOTH",
            color = SmoothColors.Purple,
            fontWeight = FontWeight.Black,
            fontSize = 13.sp,
            letterSpacing = 2.sp
        )
        Spacer(Modifier.height(10.dp))
        SmoothTab.entries.forEach { tab ->
            SidebarItem(tab = tab, selected = tab == selected, onClick = { onSelect(tab) })
        }
    }
}

@Composable
private fun SidebarItem(tab: SmoothTab, selected: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(
        targetValue = if (selected) SmoothColors.Purple.copy(alpha = 0.22f) else Color.Transparent,
        label = "smoothSidebarItem"
    )
    val foreground = if (selected) SmoothColors.Purple else SmoothColors.TextDim
    Column(
        modifier = Modifier
            .padding(horizontal = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(tab.icon),
            contentDescription = tab.label,
            tint = foreground,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = tab.label,
            color = foreground,
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}
