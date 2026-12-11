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

import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.TitledNavKey
import com.movtery.zalithlauncher.viewmodel.ScreenBackStackViewModel
import kotlin.reflect.KClass

/** Which sidebar tab belongs to the current screen (null = a screen outside the five tabs) */
fun smoothTabOf(key: TitledNavKey?): SmoothTab? = when (key) {
    null, is NormalNavKey.LauncherMain -> SmoothTab.Home
    is NormalNavKey.SmoothSkin -> SmoothTab.Skin
    is NormalNavKey.AccountManager -> SmoothTab.Account
    is NormalNavKey.SmoothDownload -> SmoothTab.Download
    is NormalNavKey.SmoothSettings -> SmoothTab.Settings
    else -> null
}

fun smoothKeyOf(tab: SmoothTab): TitledNavKey = when (tab) {
    SmoothTab.Home -> NormalNavKey.LauncherMain
    SmoothTab.Skin -> NormalNavKey.SmoothSkin
    SmoothTab.Account -> NormalNavKey.AccountManager()
    SmoothTab.Download -> NormalNavKey.SmoothDownload
    SmoothTab.Settings -> NormalNavKey.SmoothSettings
}

/** Switches to one of the five tabs without stacking screens on top of each other. */
fun smoothNavigate(model: ScreenBackStackViewModel, key: TitledNavKey) {
    if (key is NormalNavKey.LauncherMain) {
        model.mainScreen.clearWith(key)
        return
    }
    val removes: List<KClass<*>> = model.clearBeforeNavKeys + listOf(
        NormalNavKey.SmoothSkin::class,
        NormalNavKey.SmoothDownload::class,
        NormalNavKey.SmoothSettings::class,
        NormalNavKey.AccountManager::class
    )
    model.mainScreen.removeAndNavigateTo(removes = removes, screenKey = key)
}
