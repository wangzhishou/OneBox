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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePauseBars
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSkipPrevious
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSkipNext
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMovie
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRepeat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRepeatOne
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShuffle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavoriteFilled
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMusicNote

/**
 * 媒体页自己的图标集（24dp 网格）。
 *
 * 上一首/下一首、全屏、分享、收藏这些控件在小尺寸下笔画粗细和视觉重心不太对，
 * 这里按 Material 官方 24dp 网格手写/收录常用路径，只在本模块使用。
 *
 * 播放/暂停不再走 Material 的实心三角/双竖条，改为全站收口的
 * `Icons.Outlined.LinePlay` / `Icons.Outlined.LinePauseBars`（线框图集里的播放
 * 三角与暂停条），跟聊天、提示词、短视频卡片的播放键保持同一套笔画。
 * `Icon(tint=...)` 依然负责着色。
 */
private fun materialIcon(
    name: String,
    pathData: String,
    fillType: PathFillType = PathFillType.NonZero,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).addPath(
    pathData = PathParser().parsePathString(pathData).toNodes(),
    pathFillType = fillType,
    fill = SolidColor(Color.Black),
).build()

// ── 播放控制 ─────────────────────────────────────────────────────────────

internal val MediaPlayIcon: ImageVector
    get() = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePlay

internal val MediaPauseIcon: ImageVector
    get() = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePauseBars

internal val MediaSkipPreviousIcon: ImageVector
    get() = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSkipPrevious

internal val MediaSkipNextIcon: ImageVector
    get() = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSkipNext

internal val MediaFullscreenIcon: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    materialIcon(
        "MediaFullscreen",
        "M7 14H5v5h5v-2H7v-3zm-2-4h2V7h3V5H5v5zm12 7h-3v2h5v-5h-2v3zM14 5v2h3v3h2V5h-5z",
    )
}

internal val MediaFullscreenExitIcon: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    materialIcon(
        "MediaFullscreenExit",
        "M5 16h3v3h2v-5H5v2zm3-8H5v2h5V5H8v3zm6 11h2v-3h3v-2h-5v5zm2-11V5h-2v5h5V8h-3z",
    )
}

// ── 操作 ─────────────────────────────────────────────────────────────────

internal val MediaFavoriteIcon: ImageVector
    get() = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFavoriteFilled

internal val MediaFavoriteBorderIcon: ImageVector
    get() = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFavorite

internal val MediaShareIcon: ImageVector
    get() = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShare

internal val MediaInfoIcon: ImageVector
    get() = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineInfo

internal val MediaOpenInNewIcon: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    materialIcon(
        "MediaOpenInNew",
        "M19 19H5V5h7V3H5c-1.11 0-2 .9-2 2v14c0 1.1.89 2 2 2h14c1.1 0 2-.9 2-2v-7h-2v7z" +
            "M14 3v2h3.59l-9.83 9.83 1.41 1.41L19 6.41V10h2V3h-7z",
    )
}

internal val MediaMoreIcon: ImageVector
    get() = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMore

internal val MediaAddIcon: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    materialIcon("MediaAdd", "M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z")
}

// ── 媒体类型 / 列表 ───────────────────────────────────────────────────────

internal val MediaMovieIcon: ImageVector
    get() = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMovie

internal val MediaMusicIcon: ImageVector
    get() = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMusicNote

internal val MediaVideoLibraryIcon: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    materialIcon(
        "MediaVideoLibrary",
        "M4 6H2v14c0 1.1.9 2 2 2h14v-2H4V6zm16-4H8c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12" +
            "c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm-8 12.5v-9l6 4.5-6 4.5z",
    )
}

internal val MediaLibraryMusicIcon: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    materialIcon(
        "MediaLibraryMusic",
        "M20 2H8c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2z" +
            "m-2 5h-3v5.5c0 1.38-1.12 2.5-2.5 2.5S10 13.88 10 12.5s1.12-2.5 2.5-2.5" +
            "c.57 0 1.08.19 1.5.51V5h4v2zM4 6H2v14c0 1.1.9 2 2 2h14v-2H4V6z",
    )
}

internal val MediaQueueIcon: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    materialIcon(
        "MediaQueue",
        "M15 6H3v2h12V6zm0 4H3v2h12v-2zM3 16h8v-2H3v2zM17 6v8.18c-.31-.11-.65-.18-1-.18" +
            "-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3V8h3V6h-5z",
    )
}

internal val MediaFolderIcon: ImageVector
    get() = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFolder

// ── 播放模式 / 其它 ───────────────────────────────────────────────────────

internal val MediaRepeatIcon: ImageVector
    get() = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRepeat

internal val MediaRepeatOneIcon: ImageVector
    get() = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRepeatOne

internal val MediaShuffleIcon: ImageVector
    get() = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShuffle

internal val MediaChevronRightIcon: ImageVector
    get() = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronRight

internal val MediaCalendarIcon: ImageVector
    get() = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCalendar
