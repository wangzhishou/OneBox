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

package com.wanbaohe.core.ui.utils.navigation

enum class LandscapeShellMode {
    Standard,
    ContentOnly
}

val Screen.landscapeShellMode: LandscapeShellMode
    get() = when (this) {
        is Screen.ImagePreview,
        is Screen.ImageViewer,
        is Screen.WebBrowser,
        Screen.Compass,
        Screen.PeriodicTable,
        Screen.ScanCode,
        is Screen.Constellation,
        is Screen.ChineseZodiac,
        Screen.MeasurementTools,
        Screen.Piano,
        is Screen.Cipher,
        Screen.NoiseGeneration,
        is Screen.ColorTools,
        is Screen.GradientMaker,
        is Screen.PdfTools,
        is Screen.Marquee,
        is Screen.Compare,
        is Screen.AsciiArt,
        Screen.Game2048,
        Screen.Minesweeper,
        Screen.Sudoku,
        Screen.Snake,
        Screen.Pinball,
        Screen.Survive30s,
        Screen.DiceRoller,
        is Screen.XiangqiRouter,
        is Screen.GomokuRouter,
        is Screen.WeiqiRouter,
        is Screen.ChessRouter,
        is Screen.BlessingWall,
        Screen.BlessingWallRecord,
        Screen.MathVisualizer,
        is Screen.Poem,
        is Screen.PoemSearch,
        is Screen.ImageStitching -> LandscapeShellMode.ContentOnly

        else -> LandscapeShellMode.Standard
    }

/**
 * 手机（compact 设备，`smallestScreenWidthDp < 600`）下锁定竖屏的页面清单。
 *
 * Pad / 大屏不锁方向，继续走原有的横屏三栏（左侧导航 + 中间内容 + 右侧 AI 助手），
 * 避免在平板上出现两侧大黑边浪费空间。与 [locksLandscapeOnCompact] 互斥。
 */
val Screen.locksPortraitOnCompact: Boolean
    get() = when (this) {
        is Screen.CameraWatermark,
        Screen.SelfieLight,
        is Screen.XiangqiRouter,
        is Screen.GomokuRouter,
        is Screen.WeiqiRouter,
        is Screen.ChessRouter,
        Screen.Pinball,
        Screen.Snake,
        Screen.Survive30s,
        Screen.Game2048,
        Screen.Sudoku,
        Screen.Minesweeper -> true

        else -> false
    }

/**
 * 手机（compact 设备，`smallestScreenWidthDp < 600`）进入时直接切到横屏的页面清单。
 * 与 [locksPortraitOnCompact] 互斥，离开页面自动恢复原方向；Pad / 大屏不锁方向。
 */
val Screen.locksLandscapeOnCompact: Boolean
    get() = when (this) {
        Screen.NoiseGeneration -> true
        is Screen.Marquee -> true

        else -> false
    }
