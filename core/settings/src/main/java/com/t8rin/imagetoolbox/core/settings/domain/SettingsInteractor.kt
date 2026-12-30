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

package com.t8rin.imagetoolbox.core.settings.domain

import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageScaleMode
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.image.model.ResizeType
import com.t8rin.imagetoolbox.core.domain.model.ColorModel
import com.t8rin.imagetoolbox.core.domain.model.HashingType
import com.t8rin.imagetoolbox.core.domain.model.PerformanceClass
import com.t8rin.imagetoolbox.core.domain.model.SystemBarsVisibility
import com.t8rin.imagetoolbox.core.settings.domain.model.ColorHarmonizer
import com.t8rin.imagetoolbox.core.settings.domain.model.CopyToClipboardMode
import com.t8rin.imagetoolbox.core.settings.domain.model.DomainFontFamily
import com.t8rin.imagetoolbox.core.settings.domain.model.GradientBackgroundStyle
import com.t8rin.imagetoolbox.core.settings.domain.model.AppThemePreset
import com.t8rin.imagetoolbox.core.settings.domain.model.FastSettingsSide
import com.t8rin.imagetoolbox.core.settings.domain.model.NightMode
import com.t8rin.imagetoolbox.core.settings.domain.model.SnowfallMode
import com.t8rin.imagetoolbox.core.settings.domain.model.SwitchType

interface SettingsInteractor : SimpleSettingsInteractor {

    suspend fun toggleAddSequenceNumber()

    suspend fun toggleAddOriginalFilename()

    suspend fun setEmojisCount(count: Int)

    suspend fun setImagePickerMode(mode: Int)

    suspend fun toggleAddFileSize()

    suspend fun setEmoji(emoji: Int)

    suspend fun setFilenamePrefix(name: String)

    suspend fun toggleShowUpdateDialogOnStartup()

    suspend fun setColorTuple(colorTuple: String)

    suspend fun setPresets(newPresets: List<Int>)

    suspend fun toggleDynamicColors()

    override suspend fun setBorderWidth(width: Float)

    suspend fun toggleAllowImageMonet()

    suspend fun toggleAmoledMode()

    suspend fun setNightMode(nightMode: NightMode)

    suspend fun setSaveFolderUri(uri: String?)

    suspend fun setColorTuples(colorTuples: String)

    suspend fun setAlignment(align: Int)

    suspend fun setScreenOrder(data: String)

    suspend fun toggleClearCacheOnLaunch()

    suspend fun setItemListStyle(style: ItemListStyle)

    suspend fun toggleGroupOptionsByTypes()

    suspend fun toggleRandomizeFilename()

    suspend fun createBackupFile(): ByteArray

    suspend fun restoreFromBackupFile(
        backupFileUri: String,
        onSuccess: () -> Unit,
        onFailure: (Throwable) -> Unit,
    )

    suspend fun resetSettings()

    fun createBackupFilename(): String

    suspend fun setFont(font: DomainFontFamily)

    suspend fun setFontScale(scale: Float)

    suspend fun toggleAllowCrashlytics()

    suspend fun toggleAllowAnalytics()

    suspend fun toggleAllowBetas()

    suspend fun toggleDrawContainerShadows()

    suspend fun toggleLockDrawOrientation()

    suspend fun setThemeStyle(value: Int)

    suspend fun setThemeContrast(value: Double)

    /** 设置色彩规范版本(0 = 2021 原版, 1 = 2025 / Material 3 Expressive) */
    suspend fun setThemeColorSpec(value: Int)

    /** 开关 MaterialExpressiveTheme(表达性动效与形状) */
    suspend fun setExpressiveTheme(enabled: Boolean)

    /** 一次性把配色风格 / 对比度 / 色彩规范 / 动效恢复为 SettingsState.Default */
    suspend fun resetThemeColorAndMotion()

    suspend fun toggleInvertColors()

    suspend fun toggleScreensSearchEnabled()

    suspend fun setCopyToClipboardMode(copyToClipboardMode: CopyToClipboardMode)

    suspend fun setVibrationStrength(strength: Int)

    suspend fun setFilenameSuffix(name: String)

    suspend fun setDefaultImageScaleMode(imageScaleMode: ImageScaleMode)

    suspend fun toggleExifWidgetInitialState()

    suspend fun setInitialOCRLanguageCodes(list: List<String>)

    suspend fun setScreensWithBrightnessEnforcement(data: String)

    suspend fun toggleConfettiEnabled()

    suspend fun toggleSecureMode()

    suspend fun toggleUseRandomEmojis()

    suspend fun setIconShape(iconShape: Int)

    suspend fun toggleUseEmojiAsPrimaryColor()

    suspend fun setDragHandleWidth(width: Int)

    suspend fun setConfettiType(type: Int)

    suspend fun toggleAllowAutoClipboardPaste()

    suspend fun setConfettiHarmonizer(colorHarmonizer: ColorHarmonizer)

    suspend fun setConfettiHarmonizationLevel(level: Float)

    suspend fun toggleGeneratePreviews()

    suspend fun toggleSkipImagePicking()

    suspend fun toggleShowSettingsInLandscape()

    suspend fun toggleUseFullscreenSettings()

    suspend fun setSwitchType(type: SwitchType)

    suspend fun setDefaultDrawLineWidth(value: Float)

    suspend fun toggleOpenEditInsteadOfPreview()

    suspend fun toggleCanEnterPresetsByTextField()

    suspend fun adjustPerformance(performanceClass: PerformanceClass)

    suspend fun registerDonateDialogOpen()

    suspend fun setNotShowDonateDialogAgain()

    /**
     * 累计一次「成功时刻」,应用内评分弹层的触发依据(google 渠道)。
     * 成功时刻 = 文件保存成功 / AI 回答成功落库 / 小游戏通关(见 core:ui 的 ReviewPromptTrigger)
     */
    suspend fun registerSuccessfulMoment()

    suspend fun getSuccessfulMomentCount(): Int

    /** 评分层已发起弹出的次数(旧版一次性标记 IN_APP_REVIEW_AUTO_PROMPTED 折算为已弹 1 次) */
    suspend fun getInAppReviewPromptCount(): Int

    /** 上次发起评分弹层的时间戳,无记录返回 0 */
    suspend fun getInAppReviewLastPromptAt(): Long

    /** 上次发起评分弹层失败的时间戳(用于短冷却退避,不清空成功计数),无记录返回 0 */
    suspend fun getInAppReviewLastFailedAt(): Long

    /** 记录一次评分弹层成功发起:次数 +1、记下时间、保存成功计数清零重新累计 */
    suspend fun registerInAppReviewPrompted()

    /** 记录一次评分弹层发起失败:不消耗次数、不清零成功计数,仅进入短冷却退避 */
    suspend fun registerInAppReviewFailedAttempt()

    /** 用户是否已主动点击前往评分/点星,置位后永久不再弹出引导 */
    suspend fun isInAppReviewCompleted(): Boolean

    /** 标记用户已前往评分/点星,后续不再弹出好评引导 */
    suspend fun markInAppReviewCompleted()

    suspend fun setColorBlindType(value: Int?)

    suspend fun toggleFavoriteScreen(screenId: Int)

    suspend fun toggleIsLinkPreviewEnabled()

    suspend fun setDefaultDrawColor(color: ColorModel)

    suspend fun setDefaultDrawPathMode(modeOrdinal: Int)

    suspend fun toggleAddTimestampToFilename()

    suspend fun toggleUseFormattedFilenameTimestamp()

    suspend fun registerTelegramGroupOpen()

    suspend fun setDefaultResizeType(resizeType: ResizeType)

    suspend fun setSystemBarsVisibility(systemBarsVisibility: SystemBarsVisibility)

    suspend fun toggleIsSystemBarsVisibleBySwipe()

    suspend fun setInitialOcrMode(mode: Int)

    suspend fun toggleUseCompactSelectorsLayout()

    suspend fun setMainScreenTitle(title: String)


    suspend fun toggleIsCenterAlignDialogButtons()

    suspend fun setFastSettingsSide(side: FastSettingsSide)

    suspend fun setChecksumTypeForFilename(type: HashingType?)

    suspend fun setCustomFonts(fonts: List<DomainFontFamily.Custom>)

    suspend fun importCustomFont(uri: String): DomainFontFamily.Custom?

    suspend fun removeCustomFont(font: DomainFontFamily.Custom)

    suspend fun createCustomFontsExport(): String?

    suspend fun toggleEnableToolExitConfirmation()

    suspend fun createLogsExport(): String

    suspend fun toggleAddPresetInfoToFilename()

    suspend fun toggleAddImageScaleModeInfoToFilename()

    suspend fun toggleAllowSkipIfLarger()

    suspend fun toggleIsScreenSelectionLauncherMode()

    suspend fun setSnowfallMode(snowfallMode: SnowfallMode)

    suspend fun setDefaultImageFormat(imageFormat: ImageFormat?)

    suspend fun setDefaultQuality(quality: Quality)

    suspend fun toggleGlassmorphismEnabled()

    suspend fun toggleLiquidGlassEnabled()

    suspend fun toggleMeshGradientBackgroundEnabled()

    suspend fun setCustomBackgroundImageUri(uri: String?)

    suspend fun setGradientBackgroundStyle(style: GradientBackgroundStyle)

    suspend fun setCustomBackgroundOverlayAlpha(alpha: Float)

    suspend fun setActiveThemeId(id: String)

    suspend fun setGlassBaseAlpha(alpha: Float)

    suspend fun setGlassBorderAlpha(alpha: Float)

    /**
     * 原子地应用一个 [AppThemePreset]：同时写入所有主题相关设置字段。
     *
     * @param updateActiveThemeId 为 false 时不改写 ACTIVE_THEME_ID ——
     *                            用于编辑页的实时预览, 避免预览哨兵 id 持久化
     */
    suspend fun applyThemePreset(preset: AppThemePreset, updateActiveThemeId: Boolean = true)
}

fun SettingsInteractor.toSimpleSettingsInteractor(): SimpleSettingsInteractor =
    object : SimpleSettingsInteractor by this {}