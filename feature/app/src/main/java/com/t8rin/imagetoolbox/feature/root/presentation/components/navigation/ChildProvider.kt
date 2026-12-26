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

package com.t8rin.imagetoolbox.feature.root.presentation.components.navigation

import android.net.Uri
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.ai.component.AIChatComponent
import com.shifenmiao.ai.component.AIDuelChatComponent
import com.shifenmiao.ai.component.AIHistoryCenterComponent
import com.shifenmiao.ai.component.AgentComponent
import com.shifenmiao.ai.component.AgentDetailComponent
import com.shifenmiao.ai.component.AgentJsonEditorComponent
import com.shifenmiao.ai.component.CreateAIAgentComponent
import com.shifenmiao.ai.component.TokenUsageComponent
import com.shifenmiao.ai.image.controllers.AIImageComponent
import com.shifenmiao.common.components.category.ReorderableComponent
import com.shifenmiao.common.logic.AppComponent
import com.wanbaohe.document.component.DocumentConvertTab
import com.shifenmiao.lifetime.component.LifeTimeAddCountdownComponent
import com.shifenmiao.lifetime.component.LifeTimeAddEventComponent
import com.shifenmiao.lifetime.component.LifeTimeAddMilestoneComponent
import com.shifenmiao.lifetime.component.LifeTimeComponent
import com.shifenmiao.lifetime.component.LifeTimeCountdownDetailComponent
import com.shifenmiao.lifetime.component.LifeTimeMilestoneDetailComponent
import com.shifenmiao.lifetime.component.LifeTimeSettingsComponent
import com.shifenmiao.lifetime.component.LifeTimeWelcomeComponent
import com.shifenmiao.login.viewModel.LoginComponent
import com.shifenmiao.marktodo.screenLogic.MarkTodoRouterComponent
import com.shifenmiao.marquee.screenLogic.MarqueeComponent
import com.shifenmiao.model.HomeTabKey
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.model.channel.HiddenItemFilter
import com.shifenmiao.online.component.CreateHtmlComponent
import com.shifenmiao.online.component.CreateNoteComponent
import com.shifenmiao.online.component.EditPromptComponent
import com.shifenmiao.online.component.ItemListComponent
import com.shifenmiao.online.component.NoteItemComponent
import com.shifenmiao.search.logic.SearchComponent
import com.shifenmiao.webview.WebViewComponent
import com.shifenmiao.webview.browser.BrowserComponent
import com.shifenmiao.webview.browser.BrowserHostMode
import com.wanbaohe.collagemaker.presentation.screenLogic.CollageMakerComponent
import com.wanbaohe.colortools.presentation.screenLogic.ColorToolsComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.asciiart.presentation.screenLogic.AsciiArtComponent
import com.wanbaohe.audiocoverextractor.ui.screenLogic.AudioCoverExtractorComponent
import com.wanbaohe.base64tools.presentation.screenLogic.Base64ToolsComponent
import com.t8rin.imagetoolbox.feature.checksum_tools.presentation.screenLogic.ChecksumToolsComponent
import com.t8rin.imagetoolbox.feature.cipher.presentation.screenLogic.CipherComponent
import com.t8rin.imagetoolbox.feature.compare.presentation.screenLogic.CompareComponent
import com.wanbaohe.crop.presentation.screenLogic.CropComponent
import com.wanbaohe.documentscanner.presentation.screenLogic.DocumentScannerComponent
import com.wanbaohe.draw.presentation.screenLogic.DrawComponent
import com.wanbaohe.editexif.presentation.ExifToolsTab
import com.wanbaohe.editexif.presentation.screenLogic.EditExifComponent
import com.wanbaohe.formatconversion.presentation.screenLogic.FormatConversionComponent
import com.wanbaohe.giftools.presentation.screenLogic.GifToolsComponent
import com.wanbaohe.gradientmaker.presentation.screenLogic.GradientMakerComponent
import com.wanbaohe.imagepreview.presentation.screenLogic.ImagePreviewComponent
import com.wanbaohe.imagestacking.presentation.screenLogic.ImageStackingComponent
import com.wanbaohe.imagestitch.presentation.screenLogic.ImageStitchingComponent
import com.t8rin.imagetoolbox.feature.libraries_info.presentation.screenLogic.LibrariesInfoComponent
import com.wanbaohe.limitsresize.presentation.screenLogic.LimitsResizeComponent
import com.wanbaohe.loadnetimage.presentation.screenLogic.LoadNetImageComponent
import com.wanbaohe.markuplayers.presentation.screenLogic.MarkupLayersComponent
import com.wanbaohe.meshgradients.presentation.screenLogic.MeshGradientsComponent
import com.wanbaohe.palettetools.presentation.screenLogic.PaletteToolsComponent
import com.t8rin.imagetoolbox.feature.pdf_tools.presentation.router.screenLogic.PdfRouterComponent
import com.t8rin.imagetoolbox.feature.pick_color.presentation.screenLogic.PickColorFromImageComponent
import com.wanbaohe.resizeconvert.presentation.screenLogic.ResizeAndConvertComponent
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.AsciiArt
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.AudioCoverExtractor
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.Base64Tools
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.ChecksumTools
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.Cipher
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.CollageMaker
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.ColorTools
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.Compare
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.Crop
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.DocumentScanner
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.Draw
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.EditExif
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.FormatConversion
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.GifTools
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.GradientMaker
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.ImageCutter
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.ImagePreview
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.ImageSplitting
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.ImageStacking
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.ImageStitching
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.LibrariesInfo
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.LibraryDetails
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.LimitResize
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.LoadNetImage
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.MarkupLayers
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.TextCard
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.MeshGradients
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.NoiseGeneration
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.PaletteTools
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.PdfTools
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.PickColorFromImage
import com.t8rin.logger.makeLog
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.ResizeAndConvert
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.ScanCode
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.ScanQrCode
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.SingleEdit
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.SvgMaker
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.UnitConverter
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.WallpapersExport
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.Watermarking
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.WeightResize
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.Zip
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild.ZipBrowser
import com.t8rin.imagetoolbox.feature.root.presentation.screenLogic.RootComponent
import com.wanbaohe.scanqrcode.presentation.screenLogic.ScanQrCodeComponent
import com.wanbaohe.scanqrcode.presentation.screenLogic.ScanCodeComponent
import com.t8rin.imagetoolbox.feature.settings.presentation.screenLogic.SettingsComponent
import com.wanbaohe.singleedit.presentation.screenLogic.SingleEditComponent
import com.wanbaohe.svgmaker.presentation.screenLogic.SvgMakerComponent
import com.wanbaohe.wallpapersexport.presentation.screenLogic.WallpapersExportComponent
import com.shifenmiao.app.watermarking.presentation.screenLogic.WatermarkingComponent
import com.wanbaohe.weightresize.presentation.screenLogic.WeightResizeComponent
import com.t8rin.imagetoolbox.feature.zip.presentation.screenLogic.ZipComponent
import com.wanbaohe.imagecutting.presentation.screenLogic.ImageCutterComponent
import com.wanbaohe.imagesplitting.presentation.screenLogic.ImageSplitterComponent
import com.t8rin.imagetoolbox.library_details.presentation.screenLogic.LibraryDetailsComponent
import com.wanbaohe.noisegeneration.presentation.screenLogic.NoiseGenerationComponent
import com.wanbaohe.altitude.component.AltitudeComponent
import com.wanbaohe.noisemeter.component.NoiseMeterComponent
import com.wanbaohe.ocr.component.OnDeviceOcrComponent
import com.wanbaohe.translator.component.TranslatorComponent
import com.wanbaohe.blog.logic.BlogComponent
import com.wanbaohe.blog.logic.CreateFeedbackComponent
import com.wanbaohe.bookkeeping.router.screenLogic.BookkeepingRouterComponent
import com.wanbaohe.recordcenter.router.screenLogic.RecordCenterRouterComponent
import com.wanbaohe.habittracker.router.screenLogic.HabitTrackerRouterComponent
import com.wanbaohe.calendar.router.screenLogic.CalendarRouterComponent
import com.wanbaohe.camera.watermark.presentation.screenLogic.CameraWatermarkComponent
import com.wanbaohe.selfielight.presentation.screenLogic.SelfieLightComponent
import com.wanbaohe.cloud.storage.screenLogic.CloudStorageComponent
import com.wanbaohe.compass.component.CompassComponent
import com.wanbaohe.measurement.component.MeasurementComponent
import com.wanbaohe.deadpixeltest.component.DeadPixelTestComponent
import com.wanbaohe.decisionwheel.component.DecisionWheelRouterComponent
import com.wanbaohe.passwordvault.router.screenLogic.PasswordVaultRouterComponent
import com.wanbaohe.diceroller.component.DiceRollerComponent
import com.wanbaohe.file.browser.screenLogic.FileBrowserComponent
import com.wanbaohe.file_transfer.screenLogic.FileTransferComponent
import com.wanbaohe.game2048.component.Game2048Component
import com.wanbaohe.xiangqi.router.screenLogic.XiangqiRouterComponent
import com.wanbaohe.gomoku.router.screenLogic.GomokuRouterComponent
import com.wanbaohe.chess.router.screenLogic.ChessRouterComponent
import com.wanbaohe.idphoto.presentation.screenLogic.IdPhotoComponent
import com.wanbaohe.imageviewer.screenLogic.ImageViewerComponent
import com.wanbaohe.markdown.edit.component.MarkdownEditorComponent
import com.wanbaohe.profile.viewmodel.PayComponent
import com.wanbaohe.schedule.component.ScheduleComponent
import com.wanbaohe.setting.router.AIServiceHubTab
import com.wanbaohe.setting.router.SettingsRoute
import com.wanbaohe.setting.router.screenLogic.SettingRouterComponent
import com.wanbaohe.speedtest.component.SpeedTestComponent
import com.wanbaohe.survive30s.component.Survive30sComponent
import com.wanbaohe.pinball.component.PinballComponent
import com.wanbaohe.snake.component.SnakeComponent
import com.wanbaohe.teleprompter.component.TeleprompterComponent
import com.wanbaohe.unitconverter.component.UnitConverterComponent
import javax.inject.Inject
import javax.inject.Provider

class ChildProvider @Inject constructor(

    internal val homeFactories: HomeNavigationFactories,
    internal val aiFactories: Provider<AINavigationFactories>,
    internal val imageFactories: Provider<ImageNavigationFactories>,
    private val lifeFactories: Provider<LifeNavigationFactories>,
    internal val demoScreenProvider: DemoScreenProvider,
    internal val flavorChildProviders: Set<@JvmSuppressWildcards FlavorChildProvider>,

) {
    init {
        com.t8rin.imagetoolbox.core.domain.performance.StartupTrace.mark("ChildProvider.ctor.end")
    }

    fun RootComponent.createChild(
        config: Screen,
        componentContext: ComponentContext,
        appComponent: AppComponent,
        loginComponent: LoginComponent
    ): NavigationChild {
        // 遗留/已下线的屏幕入口统一改投现行页面，避免落到最后的兜底分支：
        // - RecognizeText：本地 Tesseract 文本识别已由服务端 OCR（OcrDocument）替代
        // - FileExplorer：与 FileBrowser 重复，仅保留一个文件浏览入口
        // - Prompt / EditPrompt：提示词入口已由 NewApp 的提示词 tab 承载
        // - Settings：上游设置页已并入 Profile
        // - Main / App：旧首页壳，现由 NewApp 承载
        // 深链（onebox://screen/...）与旧内容卡 miniProgramId 都可能命中这些屏幕。
        val effectiveConfig: Screen = when (config) {
            is Screen.RecognizeText -> Screen.OcrDocument()

            // DocConvertDocument：已整合进文档转换聚合页，直达「转 Word」Tab
            is Screen.DocConvertDocument -> Screen.OcrDocument(
                initialTab = Screen.OcrDocument.TAB_TO_WORD
            )

            is Screen.FileExplorer -> Screen.FileBrowser(
                initialUri = config.screenParams?.url
                    ?.takeIf { it.isNotBlank() }
                    ?.let(Uri::parse)
            )

            is Screen.Prompt, is Screen.EditPrompt -> Screen.NewApp(HomeTabKey.PROMPT)

            is Screen.CreateAIChatPrompt -> Screen.EditPromptItem(draftId = config.draftId)

            is Screen.Settings -> Screen.Profile()

            Screen.Main, Screen.App -> Screen.NewApp()

            // Online：旧「发现」Tab 已下线，由一级「浏览器」Tab 接替
            is Screen.Online -> Screen.BrowserTab

            // Filter：独立滤镜制作页已整合进图片创作（MarkupLayers），直达滤镜 Tab
            is Screen.Filter -> Screen.MarkupLayers(
                uri = when (val type = config.type) {
                    is Screen.Filter.Type.Basic -> type.uris?.firstOrNull()
                    is Screen.Filter.Type.Masking -> type.uri
                    null -> null
                },
                initialTab = "filter",
            )

            // DeleteExif：批量清除 EXIF 已整合进 EXIF 工具聚合页（EditExif），直达「清除 EXIF」Tab
            is Screen.DeleteExif -> Screen.EditExif(
                uris = config.uris,
                initialTab = Screen.EditExif.TAB_DELETE,
            )

            else -> config
        }

        if (effectiveConfig !== config) {
            return createChild(
                config = effectiveConfig,
                componentContext = componentContext,
                appComponent = appComponent,
                loginComponent = loginComponent
            )
        }

        return when (config) {

        Screen.DataSync -> NavigationChild.DataSync(
            lifeFactories.get().dataSyncComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack
            )
        )

        Screen.BackupCenter -> NavigationChild.BackupCenter(
            lifeFactories.get().backupCenterComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onOpenCloudStorage = { navigateTo(Screen.CloudStorage()) }
            )
        )

        is Screen.ColorTools -> ColorTools(
            imageFactories.get().colorToolsComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                initialTab = config.initialTab,
                initialPaletteId = config.initialPaletteId,
                initialColor = config.initialColor
            )
        )

        Screen.EasterEgg -> NavigationChild.SettingsRouter(
            lifeFactories.get().settingRouterComponentFactory(
                componentContext = componentContext,
                route = SettingsRoute.EasterEgg,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                appComponent = null,
            )
        )

        Screen.DisplaySettings -> NavigationChild.SettingsRouter(
            lifeFactories.get().settingRouterComponentFactory(
                componentContext = componentContext,
                route = SettingsRoute.DisplaySettings,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                appComponent = appComponent,
            )
        )

        Screen.FontSettings -> NavigationChild.SettingsRouter(
            lifeFactories.get().settingRouterComponentFactory(
                componentContext = componentContext,
                route = SettingsRoute.FontSettings,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                appComponent = null,
            )
        )

        Screen.StartEntrySettings -> NavigationChild.SettingsRouter(
            lifeFactories.get().settingRouterComponentFactory(
                componentContext = componentContext,
                route = SettingsRoute.StartEntrySettings,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                appComponent = null,
            )
        )

        is Screen.Cipher -> Cipher(
            imageFactories.get().cipherComponentFactory(
                componentContext = componentContext,
                initialUri = config.uri,
                onGoBack = ::navigateBack
            )
        )

        is Screen.CollageMaker -> CollageMaker(
            imageFactories.get().collageMakerComponentFactory(
                componentContext = componentContext,
                initialUris = config.uris,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.Compare -> Compare(
            imageFactories.get().compareComponentFactory(
                componentContext = componentContext,
                initialComparableUris = config.uris
                    ?.takeIf { it.size == 2 }
                    ?.let { it[0] to it[1] },
                onGoBack = ::navigateBack
            )
        )

        is Screen.Crop -> Crop(
            imageFactories.get().cropComponentFactory(
                componentContext = componentContext,
                initialUri = config.uri,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        Screen.DocumentScanner -> DocumentScanner(
            imageFactories.get().documentScannerComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.Draw -> Draw(
            imageFactories.get().drawComponentFactory(
                componentContext = componentContext,
                initialUri = config.uri,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.FormatConversion -> FormatConversion(
            imageFactories.get().formatConversionComponentFactory(
                componentContext = componentContext,
                initialUris = config.uris,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.PaletteTools -> PaletteTools(
            imageFactories.get().paletteToolsComponentFactory(
                componentContext = componentContext,
                initialUri = config.uri,
                onGoBack = ::navigateBack
            )
        )

        is Screen.GifTools -> GifTools(
            imageFactories.get().gifToolsComponentFactory(
                componentContext = componentContext,
                initialType = config.type,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.GradientMaker -> GradientMaker(
            imageFactories.get().gradientMakerComponentFactory(
                componentContext = componentContext,
                initialUris = config.uris,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.ImagePreview -> ImagePreview(
            imageFactories.get().imagePreviewComponentFactory(
                componentContext = componentContext,
                initialUris = config.uris,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.ImageSplitting -> ImageSplitting(
            imageFactories.get().imageSplittingComponentFactory(
                componentContext = componentContext,
                initialUris = config.uri,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.ImageStacking -> ImageStacking(
            imageFactories.get().imageStackingComponentFactory(
                componentContext = componentContext,
                initialUris = config.uris,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.ImageStitching -> ImageStitching(
            imageFactories.get().imageStitchingComponentFactory(
                componentContext = componentContext,
                initialUris = config.uris,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.LimitResize -> LimitResize(
            imageFactories.get().limitResizeComponentFactory(
                componentContext = componentContext,
                initialUris = config.uris,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.LoadNetImage -> LoadNetImage(
            imageFactories.get().loadNetImageComponentFactory(
                componentContext = componentContext,
                initialUrl = config.url,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )


        Screen.NoiseGeneration -> NoiseGeneration(
            imageFactories.get().noiseGenerationComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.PdfTools -> PdfTools(
            imageFactories.get().pdfRouterComponentFactory(
                componentContext = componentContext,
                type = config.type,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.XiangqiRouter -> NavigationChild.Xiangqi(
            lifeFactories.get().xiangqiRouterComponentFactory(
                componentContext = componentContext,
                type = config.type,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.WeiqiRouter -> NavigationChild.Weiqi(
            lifeFactories.get().weiqiRouterComponentFactory(
                componentContext = componentContext,
                route = config,
                onGoBack = ::navigateBack,
            )
        )

        is Screen.GomokuRouter -> NavigationChild.Gomoku(
            lifeFactories.get().gomokuRouterComponentFactory(
                componentContext = componentContext,
                type = config.type,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.ChessRouter -> NavigationChild.Chess(
            lifeFactories.get().chessRouterComponentFactory(
                componentContext = componentContext,
                type = config.type,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.PickColorFromImage -> PickColorFromImage(
            imageFactories.get().pickColorFromImageComponentFactory(
                componentContext = componentContext,
                initialUri = config.uri,
                onGoBack = ::navigateBack
            )
        )

        is Screen.ResizeAndConvert -> ResizeAndConvert(
            imageFactories.get().resizeAndConvertComponentFactory(
                componentContext = componentContext,
                initialUris = config.uris,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        Screen.ScanCode -> ScanCode(
            imageFactories.get().scanCodeComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.ScanQrCode -> ScanQrCode(
            imageFactories.get().scanQrCodeComponentFactory(
                componentContext = componentContext,
                initialQrCodeContent = config.qrCodeContent,
                uriToAnalyze = config.uriToAnalyze,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.SingleEdit -> SingleEdit(
            imageFactories.get().singleEditComponentFactory(
                componentContext = componentContext,
                initialUri = config.uri,
                onNavigate = ::navigateTo,
                onGoBack = ::navigateBack
            )
        )

        is Screen.SvgMaker -> SvgMaker(
            imageFactories.get().svgMakerComponentFactory(
                componentContext = componentContext,
                initialUris = config.uris,
                onGoBack = ::navigateBack
            )
        )

        is Screen.Watermarking -> Watermarking(
            imageFactories.get().watermarkingComponentFactory(
                componentContext = componentContext,
                initialUris = config.uris,
                presetId = config.presetId,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.WeightResize -> WeightResize(
            imageFactories.get().weightResizeComponentFactory(
                componentContext = componentContext,
                initialUris = config.uris,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.Zip -> Zip(
            imageFactories.get().zipComponentFactory(
                componentContext = componentContext,
                initialUris = config.uris,
                onGoBack = ::navigateBack
            )
        )

        is Screen.ZipBrowser -> ZipBrowser(
            imageFactories.get().zipBrowserComponentFactory(
                componentContext = componentContext,
                sourceUri = config.uri,
                onGoBack = ::navigateBack
            )
        )

        Screen.LibrariesInfo -> LibrariesInfo(
            imageFactories.get().librariesInfoComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.MarkupLayers -> MarkupLayers(
            imageFactories.get().markupLayersComponentFactory(
                componentContext = componentContext,
                initialUri = config.uri,
                handoffId = config.handoffId,
                initialTab = config.initialTab,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.TextCard -> TextCard(
            imageFactories.get().textCardComponentFactory(
                componentContext = componentContext,
                initialText = config.initialText,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.Base64Tools -> Base64Tools(
            imageFactories.get().base64ToolsComponentFactory(
                componentContext = componentContext,
                initialUri = config.uri,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.ChecksumTools -> ChecksumTools(
            imageFactories.get().checksumToolsComponentFactory(
                componentContext = componentContext,
                initialUri = config.uri,
                onGoBack = ::navigateBack
            )
        )

        is Screen.MeshGradients -> MeshGradients(
            imageFactories.get().meshGradientsComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.EditExif -> EditExif(
            imageFactories.get().editExifComponentFactory(
                componentContext = componentContext,
                initialUri = config.uri,
                initialUris = config.uris,
                initialTab = ExifToolsTab.fromIndex(config.initialTab),
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.ImageCutter -> ImageCutter(
            imageFactories.get().imageCutterComponentFactory(
                componentContext = componentContext,
                initialUris = config.uris,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.AudioCoverExtractor -> AudioCoverExtractor(
            imageFactories.get().audioCoverExtractorComponentFactory(
                componentContext = componentContext,
                initialUris = config.uris,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.LibraryDetails -> LibraryDetails(
            imageFactories.get().libraryDetailsComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                libraryName = config.name,
                libraryDescription = config.htmlDescription
            )
        )

        is Screen.WallpapersExport -> WallpapersExport(
            imageFactories.get().wallpapersExportComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.AsciiArt -> AsciiArt(
            imageFactories.get().asciiArtComponentFactory(
                componentContext = componentContext,
                initialUri = config.uri,
                onGoBack = ::navigateBack
            )
        )


        is Screen.NewApp -> {
            NavigationChild.NewApp(
                appComponent = appComponent,
                itemListComponent = homeFactories.itemListComponentFactory(
                    componentContext = componentContext,
                    onGoBack = ::navigateBack,
                ),
                playgroundComponent = homeFactories.playgroundComponentFactory(
                    componentContext = componentContext,
                ),
                dailyHubComponentProvider = {
                    homeFactories.dailyHubFactoryHolder.get().factory(componentContext)
                },
                favoritesHubComponentProvider = {
                    homeFactories.favoritesHubFactoryHolder.get().factory(componentContext)
                },
                recentHubComponentProvider = {
                    homeFactories.recentHubFactoryHolder.get().factory(componentContext)
                },
                initialTab = config.initialTab,
            )
        }

        Screen.BrowserTab -> NavigationChild.WebBrowser(
            lifeFactories.get().browserComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                hostMode = BrowserHostMode.TAB,
                onEditBookmark = { _, draftId ->
                    navigateTo(Screen.CreateHtml(draftId = draftId))
                },
            )
        )

        is Screen.Favorites -> NavigationChild.Favorites(
            component = homeFactories.favoritesHubFactoryHolder.get().factory(
                componentContext = componentContext,
                initialScopeSlug = config.initialScope,
            ),
            onGoBack = ::navigateBack,
        )

        is Screen.RecentActivity -> NavigationChild.RecentActivity(
            component = homeFactories.recentHubFactoryHolder.get().factory(
                componentContext = componentContext,
                initialGroupSlug = config.initialGroup,
            ),
            onGoBack = ::navigateBack,
        )

        is Screen.Profile -> NavigationChild.Profile(
            settingsComponent = homeFactories.settingsComponentFactory(
                componentContext = componentContext,
                onNavigate = ::navigateToNew,
                isUpdateAvailable = isUpdateAvailable,
                onGoBack = ::navigateBack,
                initialSearchQuery = ""
            ),
            appComponent = appComponent,
            loginComponent = loginComponent
        )

        is Screen.ClearSpace -> NavigationChild.ClearSpace(
            clearSpaceComponent = homeFactories.clearSpaceComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            ),
        )

        is Screen.Marquee -> NavigationChild.Marquee(
            appComponent = appComponent,
            component = homeFactories.marqueeComponentFactory(
                componentContext = componentContext
            )
        )

        is Screen.Calendar -> NavigationChild.Calendar(
            calendarRouterComponent = lifeFactories.get().calendarRouterComponentFactory(
                componentContext = componentContext,
                initialType = config.type,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        is Screen.CalendarShare -> NavigationChild.CalendarShare(
            shareComponent = lifeFactories.get().calendarShareComponentFactory(
                componentContext = componentContext,
                year = config.year,
                month = config.month,
                day = config.day,
                onGoBack = ::navigateBack,
            )
        )

        is Screen.Schedule -> NavigationChild.Schedule(
            scheduleComponent = lifeFactories.get().scheduleComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                linkedTaskId = config.linkedTaskId,
                focusDateMillis = config.focusDateMillis,
            )
        )

        is Screen.Feedback -> NavigationChild.Feedback(
            blogComponent = homeFactories.blogComponentFactory(
                componentContext = componentContext,
                screenParams = null
            ),
            appComponent = appComponent
        )

        is Screen.WebView -> NavigationChild.WebView(
            webViewComponent = homeFactories.webViewComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                webViewParams = config.webViewParams
            )
        )

        is Screen.OpenFilePicker -> NavigationChild.OpenFilePicker(
            appComponent = appComponent,
            screen = config
        )

        is Screen.MiniProgram -> NavigationChild.MiniProgram(
            appComponent = appComponent,
            dataItem = config.dataItem
        )

        is Screen.Registration -> NavigationChild.Registration(
            appComponent = appComponent,
            loginComponent = loginComponent,
            onLoginSuccess = config.onLoginSuccess
        )

        is Screen.FullScreenSubtitles -> NavigationChild.FullScreenSubtitlesChild(
            appComponent = appComponent,
            component = homeFactories.marqueeComponentFactory(
                componentContext = componentContext
            )
        )

        is Screen.Login -> NavigationChild.Login(
            appComponent = appComponent,
            loginComponent = loginComponent,
            onLoginSuccess = config.onLoginSuccess
        )

        is Screen.AgentDetail -> NavigationChild.AgentDetail(
            appComponent = appComponent,
            agentDetailComponent = homeFactories.agentDetailComponentFactory(
                componentContext = componentContext,
                aiChatObject = config.chatObject
            )
        )

        is Screen.AgentScreen -> NavigationChild.Agent(
            appComponent = appComponent,
            agentComponent = homeFactories.agentComponentFactory(
                componentContext = componentContext,
                agent = config.agent,
                conversation = Conversation(
                    title = config.agent.title.orEmpty(),
                    prompt = config.agent.prompt.orEmpty(),
                    entryType = AIConversationEntryType.AGENT,
                    entryRefId = config.agent.id.toString(),
                )
            ),
            isPreview = config.isPreview,
        )

        is Screen.AiChatScreen -> NavigationChild.AiChatScreen(
            appComponent = appComponent,
            aiChatComponent = homeFactories.aiChatComponentFactory(
                componentContext = componentContext,
                conversation = config.conversation,
                interactionOwnerId = "screen_ai_chat_${componentContext.hashCode()}",
                ownsInteractiveRuntimeLifecycle = true
            )
        )

        is Screen.AIDuelChatScreen -> NavigationChild.AIDuelChatScreen(
            appComponent = appComponent,
            duelChatComponent = aiFactories.get().aiDuelChatComponentFactory(
                componentContext = componentContext,
                conversation = config.conversation
            )
        )

        is Screen.AITabChatScreen -> NavigationChild.AITabChatScreen(
            appComponent = appComponent,
            // 复用全局单例：流式输出在 Tab 切换期间不中断
            aiChatComponent = this.globalAIChatComponent.apply {
                // 空态引导等入口带入会话参数时，开启引导会话并预填输入框；
                // 底部 Tab 正常打开（默认参数）不影响当前会话。
                // 引导信号必须以 entryType=ASSISTANT 为准: 各引导入口(棋类 AI 创建、
                // 首页 AI 创建等)都显式携带 ASSISTANT; 而默认构造的 Conversation()
                // 是 CHAT 且 title 默认非空("AI 聊天"), 只看 title 会导致 Tab child
                // 每次重建都把进行中的会话重置(用户消息被清空成"消息内容缺失")。
                val guide = config.conversation
                if (guide.entryType == AIConversationEntryType.ASSISTANT &&
                    (guide.title.isNotBlank() || !guide.template.isNullOrBlank())
                ) {
                    startGuidedConversation(guide)
                }
            }
        )

        is Screen.AIHistoryCenter -> NavigationChild.AIHistoryCenter(
            appComponent = appComponent,
            component = aiFactories.get().aiHistoryCenterComponentFactory(
                componentContext = componentContext,
                initialFilter = config.initialFilter
            )
        )

        is Screen.Demo -> demoScreenProvider.createChild(
            appComponent = appComponent,
            componentContext = componentContext
        ) ?: throw IllegalArgumentException("Demo screen is not available in release builds")

        is Screen.AboutAIModel -> NavigationChild.AboutAIModel(
            appComponent = appComponent
        )

        is Screen.UserInfo -> NavigationChild.UserInfo(
            appComponent = appComponent,
            loginComponent = loginComponent
        )

        is Screen.LocalPersonalProfile -> NavigationChild.LocalPersonalProfile(
            appComponent = appComponent
        )

        is Screen.BuyCoffee -> NavigationChild.BuyCoffee(
            appComponent = appComponent,
            loginComponent = loginComponent,
            payComponent = homeFactories.payComponentFactory(
                componentContext = componentContext
            )
        )

        is Screen.VipLevel -> NavigationChild.VipLevel(
            appComponent = appComponent
        )

        is Screen.AboutUs -> NavigationChild.AboutUs(
            appComponent = appComponent,
            showContactUs = config.showContactUs
        )

        is Screen.Community -> NavigationChild.Community(
            appComponent = appComponent
        )

        is Screen.AIGCImage -> NavigationChild.AIGCImage(
            aiFactories.get().aiImageComponentFactory(
                componentContext = componentContext,
            ),
            appComponent = appComponent,
        )

        is Screen.Search -> NavigationChild.Search(
            searchComponent = homeFactories.searchComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
            ),
            itemListComponent = homeFactories.itemListComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
            ),
            appComponent = appComponent
        )


        is Screen.CreateFeedback -> NavigationChild.CreateFeedback(
            createFeedbackComponent = homeFactories.feedbackComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                blogType = config.blogType
            ),
            appComponent = appComponent
        )

        is Screen.BlogDetail -> NavigationChild.BlogDetail(
            blogComponent = homeFactories.blogComponentFactory(
                componentContext = componentContext,
                screenParams = config.screenParams
            ),
            appComponent = appComponent
        )

        is Screen.CreateNote -> NavigationChild.CreateNote(
            createNoteComponent = homeFactories.createNoteComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                draftId = config.draftId,
                onResult = config.onResult
            ),
            appComponent = appComponent
        )

        is Screen.CreateHtml -> NavigationChild.CreateHtml(
            createHtmlComponent = homeFactories.createHtmlComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                draftId = config.draftId,
                onResult = config.onResult
            ),
            appComponent = appComponent
        )

        is Screen.EditPromptItem -> NavigationChild.EditPromptItem(
            editPromptComponent = homeFactories.editPromptComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                draftId = config.draftId,
                onResult = config.onResult
            ),
            appComponent = appComponent
        )

        is Screen.NoteItem -> NavigationChild.NoteItem(
            noteItemComponent = homeFactories.noteItemComponentFactory(
                componentContext = componentContext,
                itemEntityParams = config.itemEntityParams,
                onResult = config.onResult
            ),
            appComponent = appComponent
        )

        is Screen.DecisionWheelScreen -> NavigationChild.DecisionWheel(
            decisionWheelComponent = homeFactories.decisionWheelRouterComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                initialWheelId = config.initialWheelId
            )
        )

        is Screen.FileTransfer -> NavigationChild.FileTransfer(
            fileTransferComponent = homeFactories.fileTransferComponentFactory(
                componentContext = componentContext,
            ),
            appComponent = appComponent
        )

        is Screen.Reorderable -> NavigationChild.Reorderable(
            reorderableComponent = homeFactories.reorderableComponentFactory(
                componentContext = componentContext,
                type = config.type
            ),
            appComponent = appComponent
        )

        is Screen.FileBrowser -> NavigationChild.FileBrowser(
            fileBrowserComponent = homeFactories.fileBrowserComponentFactory(
                componentContext = componentContext,
                initialUri = config.initialUri,
                onNavigate = ::navigateTo,
            ),
            appComponent = appComponent
        )

        is Screen.CloudStorage -> NavigationChild.CloudStorage(
            cloudStorageComponent = lifeFactories.get().cloudStorageComponentFactory(
                componentContext = componentContext,
            ),
            appComponent = appComponent
        )

        is Screen.MarkTodoRouter -> NavigationChild.MarkTodoRouter(
            markTodoRouterComponent = lifeFactories.get().markTodoRouterComponentFactory(
                componentContext = componentContext,
                type = config.type,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.PasswordVault -> NavigationChild.PasswordVault(
            passwordVaultRouterComponent = lifeFactories.get().passwordVaultRouterComponentFactory(
                componentContext = componentContext,
                initialType = config.type,
                initialTab = config.initialTab,
                pendingOtpUri = config.pendingOtpUri,
                onGoBack = ::navigateBack,
            )
        )

        is Screen.Authenticator2FA -> NavigationChild.PasswordVault(
            passwordVaultRouterComponent = lifeFactories.get().passwordVaultRouterComponentFactory(
                componentContext = componentContext,
                initialType = Screen.PasswordVault.Type.List,
                initialTab = Screen.PasswordVault.TAB_TOTP,
                pendingOtpUri = null,
                onGoBack = ::navigateBack,
            )
        )

        is Screen.A2UI -> NavigationChild.A2UI(
            a2uiComponent = lifeFactories.get().a2uiComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack
            )
        )

        is Screen.Bookkeeping -> NavigationChild.Bookkeeping(
            lifeFactories.get().bookkeepingRouterComponentFactory(
                componentContext = componentContext,
                type = config.type,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.RecordCenter -> NavigationChild.RecordCenter(
            lifeFactories.get().recordCenterRouterComponentFactory(
                componentContext = componentContext,
                type = config.type,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.HabitTracker -> NavigationChild.HabitTracker(
            lifeFactories.get().habitTrackerRouterComponentFactory(
                componentContext = componentContext,
                type = config.type,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.Notification -> NavigationChild.Notification(
            lifeFactories.get().notificationComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.HouseholdItems -> NavigationChild.HouseholdItems(
            lifeFactories.get().householdItemsComponentFactory(
                componentContext = componentContext,
                initialType = config.type,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.Period -> NavigationChild.Period(
            lifeFactories.get().periodRouterComponentFactory(
                componentContext = componentContext,
                type = config.type,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.LifeTime -> NavigationChild.LifeTime(
            lifeTimeComponent = lifeFactories.get().lifeTimeComponentFactory(
                componentContext = componentContext,
                onNavigate = { screen -> appComponent.onNavigate(screen) },
                onGoBack = { appComponent.onGoBack() }
            )
        )

        is Screen.LifeTimeSettings -> NavigationChild.LifeTimeSettings(
            lifeTimeSettingsComponent = lifeFactories.get().lifeTimeSettingsComponentFactory(
                componentContext = componentContext,
                onGoBack = { appComponent.onGoBack() }
            )
        )

        is Screen.LifeTimeAddEvent -> NavigationChild.LifeTimeAddEvent(
            lifeTimeAddEventComponent = lifeFactories.get().lifeTimeAddEventComponentFactory(
                componentContext = componentContext,
                eventId = config.eventId,
                onGoBack = { appComponent.onGoBack() }
            )
        )

        is Screen.LifeTimeAddMilestone -> NavigationChild.LifeTimeAddMilestone(
            lifeTimeAddMilestoneComponent = lifeFactories.get().lifeTimeAddMilestoneComponentFactory(
                componentContext = componentContext,
                milestoneId = config.milestoneId,
                onGoBack = { appComponent.onGoBack() }
            )
        )

        is Screen.LifeTimeMilestoneDetail -> NavigationChild.LifeTimeMilestoneDetail(
            lifeTimeMilestoneDetailComponent = lifeFactories.get().lifeTimeMilestoneDetailComponentFactory(
                componentContext = componentContext,
                milestoneId = config.milestoneId,
                onGoBack = { appComponent.onGoBack() },
                onNavigate = { screen -> appComponent.onNavigate(screen) }
            )
        )

        is Screen.LifeTimeAddCountdown -> NavigationChild.LifeTimeAddCountdown(
            lifeTimeAddCountdownComponent = lifeFactories.get().lifeTimeAddCountdownComponentFactory(
                componentContext = componentContext,
                countdownId = config.countdownId,
                onGoBack = { appComponent.onGoBack() }
            )
        )

        is Screen.LifeTimeCountdownDetail -> NavigationChild.LifeTimeCountdownDetail(
            lifeTimeCountdownDetailComponent = lifeFactories.get().lifeTimeCountdownDetailComponentFactory(
                componentContext = componentContext,
                countdownId = config.countdownId,
                onGoBack = { appComponent.onGoBack() },
                onNavigate = { screen -> appComponent.onNavigate(screen) }
            )
        )

        is Screen.LifeTimeWelcome -> NavigationChild.LifeTimeWelcome(
            lifeTimeWelcomeComponent = lifeFactories.get().lifeTimeWelcomeComponentFactory(
                componentContext = componentContext,
                onStartSetup = { appComponent.onNavigate(Screen.LifeTimeSettings) }
            )
        )

        is Screen.CameraWatermark -> NavigationChild.CameraWatermark(
            cameraWatermarkComponent = lifeFactories.get().cameraWatermarkComponentFactory(
                componentContext = componentContext,
                onGoBack = { appComponent.onGoBack() },
            ),
        )

        is Screen.SelfieLight -> NavigationChild.SelfieLight(
            component = lifeFactories.get().selfieLightComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
            ),
        )

        is Screen.IdPhoto -> NavigationChild.IdPhoto(
            idPhotoComponent = lifeFactories.get().idPhotoComponentFactory(
                componentContext = componentContext,
                initialUris = config.uris,
                initialPresetId = config.presetId,
            ),
            appComponent = appComponent
        )

        is Screen.ImageViewer -> NavigationChild.ImageViewer(
            imageViewerComponent = imageFactories.get().imageViewerComponent(
                componentContext = componentContext,
                imageViewerInfo = config.imageViewerInfo,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.MarkdownEditor -> NavigationChild.MarkdownEditor(
            markdownEditorComponent = lifeFactories.get().markdownEditorComponentFactory(
                componentContext = componentContext,
                initialUri = config.initialUri,
                editDraftId = config.editDraftId,
                editTitle = config.editTitle,
                onGoBack = ::navigateBack
            )
        )

        is Screen.OcrDocument -> NavigationChild.DocumentConvert(
            component = imageFactories.get().documentConvertComponentFactory(
                componentContext = componentContext,
                initialTab = DocumentConvertTab.fromIndex(config.initialTab),
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.OnDeviceOcr -> NavigationChild.OnDeviceOcr(
            appComponent = appComponent,
            component = lifeFactories.get().onDeviceOcrComponentFactory(
                componentContext = componentContext,
                initialUri = config.initialUri,
                onGoBack = ::navigateBack,
                onOpenCloudOcr = { navigateTo(Screen.OcrDocument()) },
                onOpenTextCard = { text -> navigateTo(Screen.TextCard(initialText = text)) },
            )
        )

        is Screen.Translator -> NavigationChild.Translator(
            component = lifeFactories.get().translatorComponentFactory(
                componentContext = componentContext,
                initialText = config.initialText,
                initialRecordId = config.initialRecordId,
                onGoBack = ::navigateBack,
                onOpenLocalModels = { navigateTo(Screen.LocalModelManagement) },
            )
        )


        is Screen.Altitude -> NavigationChild.Altitude(
            altitudeComponent = lifeFactories.get().altitudeComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack
            )
        )

        is Screen.NoiseMeter -> NavigationChild.NoiseMeter(
            noiseMeterComponent = lifeFactories.get().noiseMeterComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack
            )
        )

        is Screen.SpeedTest -> NavigationChild.SpeedTest(
            speedTestComponent = lifeFactories.get().speedTestComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack
            )
        )

        is Screen.UnitConverter -> UnitConverter(
            unitConverterComponent = lifeFactories.get().unitConverterComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                initialTab = config.initialTab,
                initialCategory = config.initialCategory,
            )
        )

        is Screen.Compass -> NavigationChild.Compass(
            compassComponent = lifeFactories.get().compassComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack
            )
        )

        is Screen.DeviceStatus -> NavigationChild.DeviceStatus(
            component = lifeFactories.get().deviceStatusComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack
            )
        )

        is Screen.AppManager -> NavigationChild.AppManager(
            component = lifeFactories.get().appManagerComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack
            )
        )

        is Screen.MeasurementTools -> NavigationChild.MeasurementTools(
            measurementComponent = lifeFactories.get().measurementComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack
            )
        )

        is Screen.DeadPixelTest -> NavigationChild.DeadPixelTest(
            component = lifeFactories.get().deadPixelTestComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack
            )
        )

        is Screen.Minesweeper -> NavigationChild.Minesweeper(
            component = lifeFactories.get().minesweeperComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack
            )
        )

        is Screen.Sudoku -> NavigationChild.Sudoku(
            component = lifeFactories.get().sudokuComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack
            )
        )

        is Screen.AdWatch -> NavigationChild.AdWatch(
            component = lifeFactories.get().adWatchComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack
            )
        )

        is Screen.ProductRanking -> NavigationChild.ProductRanking(
            component = lifeFactories.get().productRankingComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack
            )
        )

        is Screen.LoanCalculator -> NavigationChild.LoanCalculator(
            appComponent = appComponent
        )

        is Screen.PeriodicTable -> NavigationChild.PeriodicTable(
            lifeFactories.get().periodicTableComponentFactory(componentContext, ::navigateBack)
        )

        is Screen.DiceRoller -> NavigationChild.DiceRoller(
            diceRollerComponent = lifeFactories.get().diceRollerComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack
            )
        )

        is Screen.MathVisualizer -> NavigationChild.MathVisualizer(
            component = lifeFactories.get().mathVisualizerComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack
            )
        )

        is Screen.Constellation -> NavigationChild.Constellation(
            component = lifeFactories.get().constellationComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                initParams = com.wanbaohe.constellation.model.ConstellationInitParams(
                    signKey = config.signKey,
                    partnerKey = config.partnerKey,
                    modeKey = config.modeKey,
                    systemKey = config.systemKey,
                    mansionIndex = config.mansionIndex,
                ),
            )
        )

        is Screen.ChineseZodiac -> NavigationChild.ChineseZodiac(
            component = lifeFactories.get().chineseZodiacComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                initParams = com.wanbaohe.chinesezodiac.model.ChineseZodiacInitParams(
                    zodiacKey = config.zodiacKey,
                    partnerKey = config.partnerKey,
                    modeKey = config.modeKey,
                    year = config.year,
                ),
            )
        )

        is Screen.IChingDivination -> NavigationChild.IChingDivination(
            component = lifeFactories.get().iChingDivinationComponentFactory(
                componentContext = componentContext,
                initialRecordId = config.recordId,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo
            )
        )

        Screen.IChingHistory -> NavigationChild.IChingHistory(
            component = lifeFactories.get().iChingHistoryComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onOpenRecord = { recordId ->
                    navigateReplacingCurrent(Screen.IChingDivination(recordId = recordId))
                }
            )
        )

        is Screen.Game2048 -> NavigationChild.Game2048(
            game2048Component = lifeFactories.get().game2048ComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack
            )
        )

        is Screen.Teleprompter -> NavigationChild.Teleprompter(
            teleprompterComponent = lifeFactories.get().teleprompterComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                type = config.type,
            )
        )

        is Screen.AiDetect -> NavigationChild.AiDetect(
            component = lifeFactories.get().aiDetectComponentFactory(
                componentContext = componentContext,
                initialType = config.type,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.CreateAIAgent -> NavigationChild.CreateAIAgent(
            createAIAgentComponent = aiFactories.get().createAIAgentComponentFactory(
                componentContext,
                config.editDraftId,
                ::navigateBack,
                ::navigateTo,
                ::navigateReplacingCurrent,
            )
        )

        is Screen.AgentJsonEditor -> NavigationChild.AgentJsonEditor(
            agentJsonEditorComponent = aiFactories.get().agentJsonEditorComponentFactory(
                componentContext = componentContext,
                editDraftId = config.editDraftId,
                editTitle = config.editTitle,
                onGoBack = ::navigateBack
            )
        )

        is Screen.CodeEditor -> NavigationChild.CodeEditor(
            plainTextCodeEditorComponent = lifeFactories.get().plainTextCodeEditorComponentFactory(
                componentContext = componentContext,
                initialUri = config.initialUri,
                editDraftId = config.editDraftId,
                editTitle = config.editTitle,
                onGoBack = ::navigateBack
            )
        )

        is Screen.FileViewer -> NavigationChild.FileViewer(
            fileViewerComponent = lifeFactories.get().fileViewerComponentFactory(
                componentContext = componentContext,
                uri = config.uri,
                mimeType = config.mimeType,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.VideoPlayer -> NavigationChild.MediaPlayer(
            mediaPlayerComponent = lifeFactories.get().mediaPlayerComponentFactory(
                componentContext = componentContext,
                kind = com.wanbaohe.media.domain.MediaKind.VIDEO,
                uri = config.uri,
                playlist = config.playlist,
                autoPlay = config.autoPlay,
                onGoBack = ::navigateBack
            )
        )

        is Screen.AudioPlayer -> NavigationChild.MediaPlayer(
            mediaPlayerComponent = lifeFactories.get().mediaPlayerComponentFactory(
                componentContext = componentContext,
                kind = com.wanbaohe.media.domain.MediaKind.AUDIO,
                uri = config.uri,
                playlist = config.playlist,
                autoPlay = config.autoPlay,
                onGoBack = ::navigateBack
            )
        )

        is Screen.VideoTools -> NavigationChild.VideoTools(
            videoToolsComponent = lifeFactories.get().videoToolsComponentFactory(
                componentContext = componentContext,
                initialUri = config.uri,
                initialTab = config.initialTab,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.VoiceStudio -> NavigationChild.VoiceStudio(
            voiceStudioComponent = lifeFactories.get().voiceStudioComponentFactory(
                componentContext = componentContext,
                initialTab = config.initialTab,
                initialText = config.initialText,
                initialUri = config.initialUri,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.Piano -> NavigationChild.Piano(
            pianoComponent = lifeFactories.get().pianoComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
            )
        )

        is Screen.TextStudio -> NavigationChild.TextStudio(
            textStudioComponent = lifeFactories.get().textStudioComponentFactory(
                componentContext = componentContext,
                initialTab = config.initialTab,
                initialText = config.initialText,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        Screen.ThemeSettings -> NavigationChild.SettingsRouter(
            lifeFactories.get().settingRouterComponentFactory(
                componentContext = componentContext,
                route = SettingsRoute.ThemeSettings,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                appComponent = null,
            )
        )

        Screen.AIFeatureSettings -> NavigationChild.AIAssistantHub(
            lifeFactories.get().aiAssistantHubComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                appComponent = appComponent,
                initialTab = com.wanbaohe.aiassistant.model.AIAssistantTab.SETTINGS,
            )
        )

        // 本地模型无独立页面, 打开「服务与模型」聚合页的本地 Tab(保留 Screen 兼容旧链路)
        Screen.LocalModelManagement -> NavigationChild.SettingsRouter(
            lifeFactories.get().settingRouterComponentFactory(
                componentContext = componentContext,
                route = SettingsRoute.AIServiceHub(AIServiceHubTab.Local),
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                appComponent = null,
            )
        )

        is Screen.AISettings -> NavigationChild.SettingsRouter(
            lifeFactories.get().settingRouterComponentFactory(
                componentContext = componentContext,
                route = config.type.toSettingsRoute(),
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                appComponent = null,
            )
        )

        Screen.SystemPromptManagement -> NavigationChild.SettingsRouter(
            lifeFactories.get().settingRouterComponentFactory(
                componentContext = componentContext,
                route = SettingsRoute.SystemPromptManagement,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                appComponent = null,
            )
        )

        Screen.MemoryManagement -> NavigationChild.SettingsRouter(
            lifeFactories.get().settingRouterComponentFactory(
                componentContext = componentContext,
                route = SettingsRoute.MemoryManagement,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                appComponent = null,
            )
        )

        Screen.SkillManagement -> NavigationChild.SettingsRouter(
            lifeFactories.get().settingRouterComponentFactory(
                componentContext = componentContext,
                route = SettingsRoute.SkillManagement,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                appComponent = null,
            )
        )

        // 语音合成无独立页面, 打开「服务与模型」聚合页的语音 Tab(保留 Screen 兼容旧链路)
        Screen.TTSSettings -> NavigationChild.SettingsRouter(
            lifeFactories.get().settingRouterComponentFactory(
                componentContext = componentContext,
                route = SettingsRoute.AIServiceHub(AIServiceHubTab.Voice),
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                appComponent = null,
            )
        )

        // 图片生成与编辑无独立页面, 打开「服务与模型」聚合页的图片 Tab
        Screen.ImageGenerationSettings -> NavigationChild.SettingsRouter(
            lifeFactories.get().settingRouterComponentFactory(
                componentContext = componentContext,
                route = SettingsRoute.AIServiceHub(AIServiceHubTab.Image),
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                appComponent = null,
            )
        )

        Screen.AIPersonalization -> NavigationChild.SettingsRouter(
            lifeFactories.get().settingRouterComponentFactory(
                componentContext = componentContext,
                route = SettingsRoute.AIPersonalization,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                appComponent = null,
            )
        )

        Screen.AuthCodeSettings -> NavigationChild.SettingsRouter(
            lifeFactories.get().settingRouterComponentFactory(
                componentContext = componentContext,
                route = com.wanbaohe.setting.router.SettingsRoute.AuthCodeSettings,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                appComponent = null,
            )
        )

        is Screen.SystemPromptDetail -> NavigationChild.SettingsRouter(
            lifeFactories.get().settingRouterComponentFactory(
                componentContext = componentContext,
                route = SettingsRoute.SystemPromptDetail(promptId = config.promptId),
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                appComponent = null,
            )
        )

        is Screen.SkillDetail -> NavigationChild.SettingsRouter(
            lifeFactories.get().settingRouterComponentFactory(
                componentContext = componentContext,
                route = SettingsRoute.SkillDetail(skillId = config.skillId),
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                appComponent = null,
            )
        )


        is Screen.Survive30s -> NavigationChild.Survive30s(
            lifeFactories.get().survive30sComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                // 失败结算页的「看广告赚积分」出口；FOSS 渠道没有广告 SDK，
                // 广告页本来就被 HiddenItemFilter 隐藏，这里同样给 null 不渲染按钮
                onNavigateToAdWatch = if (
                    HiddenItemFilter.isHidden(Screen.AdWatch.id.toString())
                ) {
                    null
                } else {
                    { navigateTo(Screen.AdWatch) }
                },
            )
        )

        is Screen.Pinball -> NavigationChild.Pinball(
            lifeFactories.get().pinballComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
            )
        )

        is Screen.Snake -> NavigationChild.Snake(
            lifeFactories.get().snakeComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
            )
        )

        is Screen.WebBrowser -> NavigationChild.WebBrowser(
            lifeFactories.get().browserComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                hostMode = BrowserHostMode.STANDALONE,
                initialUrl = config.url,
                bookmarkItemId = config.bookmarkItemId,
                initialLocalUri = config.localUri,
                initialSearchQuery = config.searchQuery,
                // 收藏查看器底栏的「编辑」入口：直接进编辑页，保存后回到查看器
                onEditBookmark = { _, draftId ->
                    navigateTo(Screen.CreateHtml(draftId = draftId))
                }
            )
        )

        Screen.TokenUsage -> NavigationChild.TokenUsage(
            aiFactories.get().tokenUsageComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack
            )
        )

        is Screen.AIStreamAnswer -> NavigationChild.AIStreamAnswer(
            appComponent = appComponent,
            component = aiFactories.get().aiStreamAnswerComponentFactory(
                componentContext = componentContext,
                screen = config,
            )
        )

        is Screen.BlessingWall -> NavigationChild.BlessingWall(
            lifeFactories.get().blessingWallComponentFactory(
                componentContext = componentContext,
                date = config.date,
                initialType = config.initialType,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        Screen.BlessingWallRecord -> NavigationChild.BlessingWallRecord(
            lifeFactories.get().blessingRecordComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        Screen.MysteryBox -> NavigationChild.MysteryBox(
            lifeFactories.get().mysteryBoxComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.Poem -> NavigationChild.Poem(
            lifeFactories.get().poemComponentFactory(
                componentContext = componentContext,
                poemId = config.poemId,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        is Screen.PoemSearch -> NavigationChild.PoemSearch(
            lifeFactories.get().poemSearchComponentFactory(
                componentContext = componentContext,
                initialQuery = config.initialQuery,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
            )
        )

        Screen.DailyWhisper -> NavigationChild.AIAssistantHub(
            lifeFactories.get().aiAssistantHubComponentFactory(
                componentContext = componentContext,
                onGoBack = ::navigateBack,
                onNavigate = ::navigateTo,
                appComponent = appComponent,
                initialTab = com.wanbaohe.aiassistant.model.AIAssistantTab.WHISPER,
            )
        )

            else -> {
                val flavorChild = flavorChildProviders.firstNotNullOfOrNull { provider ->
                    provider.create(
                        config = config,
                        componentContext = componentContext,
                        onGoBack = ::navigateBack,
                        onNavigate = ::navigateTo,
                    )
                }
                if (flavorChild != null) {
                    flavorChild
                } else {
                    // 兜底：未映射的屏幕不再抛异常（会触发全局崩溃层），记录日志后回首页。
                    "Unknown screen, fallback to home: $config".makeLog("ChildProvider")
                    createChild(
                        config = Screen.NewApp(),
                        componentContext = componentContext,
                        appComponent = appComponent,
                        loginComponent = loginComponent
                    )
                }
            }
        }
    }
}

private fun Screen.AISettings.Type?.toSettingsRoute(): SettingsRoute = when (this) {
    null -> SettingsRoute.AIServiceHub()
    is Screen.AISettings.Type.EngineDetail -> SettingsRoute.AIEngineDetail(
        engineName = engineName,
        requestProtocol = requestProtocol,
    )
    Screen.AISettings.Type.WorkingModel -> SettingsRoute.AIWorkingModel
    is Screen.AISettings.Type.AddEngine -> SettingsRoute.AIAddEngine(
        initialProtocol = initialProtocol,
    )
    Screen.AISettings.Type.Local -> SettingsRoute.AIServiceHub(AIServiceHubTab.Local)
    Screen.AISettings.Type.Voice -> SettingsRoute.AIServiceHub(AIServiceHubTab.Voice)
    Screen.AISettings.Type.Image -> SettingsRoute.AIServiceHub(AIServiceHubTab.Image)
    Screen.AISettings.Type.Jev -> SettingsRoute.AIServiceHub(AIServiceHubTab.Jev)
}
