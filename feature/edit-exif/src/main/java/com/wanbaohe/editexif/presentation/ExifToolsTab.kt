/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package com.wanbaohe.editexif.presentation

import com.wanbaohe.core.ui.utils.navigation.Screen

enum class ExifToolsTab(val index: Int) {
    EDIT(Screen.EditExif.TAB_EDIT),
    DELETE(Screen.EditExif.TAB_DELETE);

    companion object {
        fun fromIndex(index: Int): ExifToolsTab =
            entries.firstOrNull { it.index == index } ?: EDIT
    }
}
