/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.t8rin.imagetoolbox.core.settings.domain.model

import com.wanbaohe.settings.CardColorMode
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageScaleMode
import com.t8rin.imagetoolbox.core.domain.image.model.Preset
import com.t8rin.imagetoolbox.core.domain.image.model.Preset.Percentage
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.image.model.ResizeType
import com.t8rin.imagetoolbox.core.domain.model.ColorModel
import com.t8rin.imagetoolbox.core.domain.model.ColorPalette
import com.t8rin.imagetoolbox.core.domain.model.DomainAspectRatio
import com.t8rin.imagetoolbox.core.domain.model.HashingType
import com.t8rin.imagetoolbox.core.domain.model.SystemBarsVisibility

data class SettingsState(
    val nightMode: NightMode,
    val isDynamicColors: Boolean,
    val allowChangeColorByImage: Boolean,
    val emojisCount: Int,
    val isAmoledMode: Boolean,
    val appColorTuple: String,
    val borderWidth: Float,
    val presets: List<Preset>,
    val aspectRatios: List<DomainAspectRatio>,
    val fabAlignment: Int,
    val selectedEmoji: Int?,
    val picturePickerModeInt: Int,
    val clearCacheOnLaunch: Boolean,
    val showUpdateDialogOnStartup: Boolean,
    val itemListStyle: ItemListStyle,
    val cardColorMode: CardColorMode,
    val compactHomeShortcuts: Boolean,
    val groupOptionsByTypes: Boolean,
    val screenList: List<Int>,
    val colorTupleList: String?,
    val addSequenceNumber: Boolean,
    val saveFolderUri: String?,
    val filenamePrefix: String,
    val addSizeInFilename: Boolean,
    val addOriginalFilename: Boolean,
    val randomizeFilename: Boolean,
    val font: DomainFontFamily,
    val fontScale: Float?,
    val allowCollectCrashlytics: Boolean,
    val allowCollectAnalytics: Boolean,
    val allowBetas: Boolean,
    val drawContainerShadows: Boolean,
    val appOpenCount: Int,
    val lockDrawOrientation: Boolean,
    val themeContrastLevel: Double,
    val themeStyle: Int,
    val isInvertThemeColors: Boolean,
    val screensSearchEnabled: Boolean,
    val copyToClipboardMode: CopyToClipboardMode,
    val hapticsStrength: Int,
    val overwriteFiles: Boolean,
    val filenameSuffix: String,
    val defaultImageScaleMode: ImageScaleMode,
    val magnifierEnabled: Boolean,
    val exifWidgetInitialState: Boolean,
    val screenListWithMaxBrightnessEnforcement: List<Int>,
    val isConfettiEnabled: Boolean,
    val isSecureMode: Boolean,
    val useRandomEmojis: Boolean,
    val iconShape: Int?,
    val useEmojiAsPrimaryColor: Boolean,
    val dragHandleWidth: Int,
    val confettiType: Int,
    val allowAutoClipboardPaste: Boolean,
    val confettiColorHarmonizer: ColorHarmonizer,
    val confettiHarmonizationLevel: Float,
    val skipImagePicking: Boolean,
    val generatePreviews: Boolean,
    val showSettingsInLandscape: Boolean,
    val useFullscreenSettings: Boolean,
    val switchType: SwitchType,
    val defaultDrawLineWidth: Float,
    val oneTimeSaveLocations: List<OneTimeSaveLocation>,
    val openEditInsteadOfPreview: Boolean,
    val canEnterPresetsByTextField: Boolean,
    val donateDialogOpenCount: Int,
    val colorBlindType: Int?,
    val favoriteScreenList: List<Int>,
    val isLinkPreviewEnabled: Boolean,
    val defaultDrawColor: ColorModel,
    val defaultDrawPathMode: Int,
    val addTimestampToFilename: Boolean,
    val useFormattedFilenameTimestamp: Boolean,
    val defaultResizeType: ResizeType,
    val systemBarsVisibility: SystemBarsVisibility,
    val isSystemBarsVisibleBySwipe: Boolean,
    val isCompactSelectorsLayout: Boolean,
    val mainScreenTitle: String,
    val isCenterAlignDialogButtons: Boolean,
    val fastSettingsSide: FastSettingsSide,
    val settingGroupsInitialVisibility: Map<Int, Boolean>,
    val hashingTypeForFilename: HashingType?,
    val customFonts: List<DomainFontFamily.Custom>,
    val enableToolExitConfirmation: Boolean,
    val recentColors: List<ColorModel>,
    val backgroundForNoAlphaImageFormats: ColorModel,
    val addPresetInfoToFilename: Boolean,
    val addImageScaleModeInfoToFilename: Boolean,
    val allowSkipIfLarger: Boolean,
    val customAsciiGradients: Set<String>,
    val isScreenSelectionLauncherMode: Boolean,
    val isTelegramGroupOpened: Boolean,
    val initialOcrMode: Int,
    val spotHealMode: Int,
    val snowfallMode: SnowfallMode,
    val defaultImageFormat: ImageFormat?,
    val defaultQuality: Quality,
    val isGlassmorphismEnabled: Boolean,
    val isLiquidGlassEnabled: Boolean,
    val isMeshGradientBackgroundEnabled: Boolean,
    val customBackgroundImageUri: String?,
    val gradientBackgroundStyle: GradientBackgroundStyle,
    val customBackgroundOverlayAlpha: Float,
    val activeThemeId: String,
    val glassBaseAlpha: Float,
    val glassBorderAlpha: Float,
    val shapesType: ShapeType,
    val flingType: FlingType,
    val filenameBehavior: FilenameBehavior,
    val enableBackgroundColorForAlphaFormats: Boolean,
    /** 色彩规范版本 ordinal: 0 = 2021 原版, 1 = 2025(Material 3 Expressive 更饱和配色) */
    val themeColorSpec: Int = 0,
    /** 是否启用 MaterialExpressiveTheme(表达性动效与形状) */
    val isExpressiveTheme: Boolean = false,
    /** 用户自己调的一组组颜色(调色板),JSON 持久化,见 [ColorPalette.encode] */
    val customPalettes: List<ColorPalette> = emptyList(),
    /** 上次选中的调色板 id;下次打开选色面板/色彩工具仍落在这一组。null = 取第一组 */
    val selectedPaletteId: String? = null
) {

    companion object {
        /**
         * 全局字体缩放合法区间（对齐 Android 14+ 与 Material 3 无障碍规范 0.85..2.0；
         * 步长 0.05，共 23 档并精确命中 1.0「默认/跟随系统」）。
         */
        const val MIN_FONT_SCALE: Float = 0.85f
        const val MAX_FONT_SCALE: Float = 2.0f
        val FONT_SCALE_RANGE: ClosedFloatingPointRange<Float> = MIN_FONT_SCALE..MAX_FONT_SCALE
        const val FONT_SCALE_SLIDER_STEPS: Int = 22

        fun coerceFontScale(scale: Float): Float = scale.coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE)

        val Default by lazy {
            val theme = AppThemePreset.Default
            SettingsState(
                nightMode = theme.nightMode,
                isDynamicColors = theme.isDynamicColors,
                allowChangeColorByImage = true,
                emojisCount = 1,
                isAmoledMode = false,
                appColorTuple = theme.colorTupleString,
                borderWidth = -1f,
                presets = List(6) { Percentage(100 - it * 10) },
                fabAlignment = 1,
                selectedEmoji = 0,
                picturePickerModeInt = 0,
                clearCacheOnLaunch = false,
                showUpdateDialogOnStartup = true,
                itemListStyle = ItemListStyle.Columns,
                cardColorMode = CardColorMode.Cycle,
                compactHomeShortcuts = true,
                groupOptionsByTypes = true,
                screenList = emptyList(),
                colorTupleList = null,
                addSequenceNumber = true,
                saveFolderUri = null,
                filenamePrefix = "OneBox",
                addSizeInFilename = false,
                addOriginalFilename = false,
                randomizeFilename = false,
                font = DomainFontFamily.System,
                // null = 跟随系统字体缩放(与字体滑杆的"默认"档语义一致);
                // 之前默认 1f 会导致首启跟随系统、第二次启动起被强制 1.0 的漂移
                fontScale = null,
                allowCollectCrashlytics = true,
                allowCollectAnalytics = true,
                allowBetas = true,
                drawContainerShadows = theme.drawContainerShadows,
                appOpenCount = 0,
                aspectRatios = DomainAspectRatio.defaultList,
                lockDrawOrientation = false,
                themeContrastLevel = 0.0,
                themeStyle = 0,
                themeColorSpec = 0,
                isExpressiveTheme = false,
                isInvertThemeColors = false,
                screensSearchEnabled = false,
                hapticsStrength = 1,
                overwriteFiles = false,
                filenameSuffix = "",
                defaultImageScaleMode = ImageScaleMode.Default,
                copyToClipboardMode = CopyToClipboardMode.Disabled,
                magnifierEnabled = false,
                exifWidgetInitialState = false,
                screenListWithMaxBrightnessEnforcement = emptyList(),
                isConfettiEnabled = true,
                isSecureMode = false,
                useRandomEmojis = false,
                iconShape = 0,
                useEmojiAsPrimaryColor = false,
                dragHandleWidth = 64,
                confettiType = 0,
                allowAutoClipboardPaste = false,
                confettiColorHarmonizer = ColorHarmonizer.Primary,
                confettiHarmonizationLevel = 0.5f,
                skipImagePicking = false,
                generatePreviews = true,
                showSettingsInLandscape = true,
                useFullscreenSettings = false,
                switchType = SwitchType.LiquidGlass,
                defaultDrawLineWidth = 20f,
                oneTimeSaveLocations = emptyList(),
                openEditInsteadOfPreview = false,
                canEnterPresetsByTextField = false,
                donateDialogOpenCount = 0,
                colorBlindType = null,
                favoriteScreenList = emptyList(),
                isLinkPreviewEnabled = true,
                defaultDrawColor = ColorModel(-0x1000000),
                defaultDrawPathMode = 0,
                addTimestampToFilename = true,
                useFormattedFilenameTimestamp = true,
                defaultResizeType = ResizeType.Explicit,
                systemBarsVisibility = SystemBarsVisibility.Auto,
                isSystemBarsVisibleBySwipe = true,
                isCompactSelectorsLayout = false,
                mainScreenTitle = "",
                isCenterAlignDialogButtons = false,
                fastSettingsSide = FastSettingsSide.CenterEnd,
                settingGroupsInitialVisibility = emptyMap(),
                hashingTypeForFilename = null,
                customFonts = emptyList(),
                enableToolExitConfirmation = true,
                recentColors = emptyList(),
                customPalettes = emptyList(),
                selectedPaletteId = null,
                backgroundForNoAlphaImageFormats = ColorModel(-0x1000000),
                addPresetInfoToFilename = false,
                addImageScaleModeInfoToFilename = false,
                allowSkipIfLarger = false,
                customAsciiGradients = emptySet(),
                isScreenSelectionLauncherMode = false,
                isTelegramGroupOpened = false,
                initialOcrMode = 1,
                spotHealMode = 0,
                snowfallMode = SnowfallMode.Auto,
                defaultImageFormat = null,
                defaultQuality = Quality.Base(),
                // 玻璃透明默认关闭: 它是全局重特效(每个玻璃容器各一次背景采样/模糊),
                // 中低端机上是首屏与滑动掉帧的主要来源。首启给实心 M3 界面,
                // 想要玻璃观感的用户在 主题设置 → 玻璃效果 里主动打开。
                isGlassmorphismEnabled = theme.isGlassmorphismEnabled,
                isLiquidGlassEnabled = theme.isLiquidGlassEnabled,
                isMeshGradientBackgroundEnabled = theme.isMeshGradientBackgroundEnabled,
                customBackgroundImageUri = theme.customBackgroundImageUri,
                gradientBackgroundStyle = theme.gradientBackgroundStyle,
                customBackgroundOverlayAlpha = 0.4f,
                activeThemeId = theme.id,
                glassBaseAlpha = theme.glassBaseAlpha,
                glassBorderAlpha = theme.glassBorderAlpha,
                shapesType = ShapeType.Rounded(),
                flingType = FlingType.DEFAULT,
                enableBackgroundColorForAlphaFormats = false,
                filenameBehavior = FilenameBehavior.None(),
            )
        }
    }

}
enum class ItemListStyle { Grid, Capsule, Columns }
