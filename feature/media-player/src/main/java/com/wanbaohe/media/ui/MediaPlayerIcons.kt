/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.media.ui

import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavoriteFilled
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFitScreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMovie
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMusicLibrary
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMusicNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOpenInBrowser
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePauseBars
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRepeat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRepeatOne
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShuffle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSkipNext
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSkipPrevious
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVideoLibrary
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewList
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomOutMap
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * 媒体页图标集（24dp 网格）。
 *
 * 全部收口到项目统一的 Line 细线图标：播放/暂停复用 `LinePlay` / `LinePauseBars`，
 * 库页加号复用自定义 `Add`，全屏用 `LineZoomOutMap` / `LineFitScreen`；
 * 模块内不再保留手写 Material path。
 *
 * `Icon(tint=...)` 依然负责着色。
 */

// ── 播放控制 ─────────────────────────────────────────────────────────────

internal val MediaPlayIcon: ImageVector
    get() = Icons.Outlined.LinePlay

internal val MediaPauseIcon: ImageVector
    get() = Icons.Outlined.LinePauseBars

internal val MediaSkipPreviousIcon: ImageVector
    get() = Icons.Outlined.LineSkipPrevious

internal val MediaSkipNextIcon: ImageVector
    get() = Icons.Outlined.LineSkipNext

internal val MediaFullscreenIcon: ImageVector
    get() = Icons.Outlined.LineZoomOutMap

internal val MediaFullscreenExitIcon: ImageVector
    get() = Icons.Outlined.LineFitScreen

// ── 操作 ─────────────────────────────────────────────────────────────────

internal val MediaFavoriteIcon: ImageVector
    get() = Icons.Outlined.LineFavoriteFilled

internal val MediaFavoriteBorderIcon: ImageVector
    get() = Icons.Outlined.LineFavorite

internal val MediaShareIcon: ImageVector
    get() = Icons.Outlined.LineShare

internal val MediaInfoIcon: ImageVector
    get() = Icons.Outlined.LineInfo

internal val MediaOpenInNewIcon: ImageVector
    get() = Icons.Outlined.LineOpenInBrowser

internal val MediaMoreIcon: ImageVector
    get() = Icons.Outlined.LineMore

internal val MediaAddIcon: ImageVector
    get() = Icons.Outlined.Add

// ── 媒体类型 / 列表 ───────────────────────────────────────────────────────

internal val MediaMovieIcon: ImageVector
    get() = Icons.Outlined.LineMovie

internal val MediaMusicIcon: ImageVector
    get() = Icons.Outlined.LineMusicNote

internal val MediaVideoLibraryIcon: ImageVector
    get() = Icons.Outlined.LineVideoLibrary

internal val MediaLibraryMusicIcon: ImageVector
    get() = Icons.Outlined.LineMusicLibrary

internal val MediaQueueIcon: ImageVector
    get() = Icons.Outlined.LineViewList

internal val MediaFolderIcon: ImageVector
    get() = Icons.Outlined.LineFolder

// ── 播放模式 / 其它 ───────────────────────────────────────────────────────

internal val MediaRepeatIcon: ImageVector
    get() = Icons.Outlined.LineRepeat

internal val MediaRepeatOneIcon: ImageVector
    get() = Icons.Outlined.LineRepeatOne

internal val MediaShuffleIcon: ImageVector
    get() = Icons.Outlined.LineShuffle

internal val MediaChevronRightIcon: ImageVector
    get() = Icons.Outlined.LineKeyboardArrowRight

internal val MediaCalendarIcon: ImageVector
    get() = Icons.Outlined.LineCalendar
