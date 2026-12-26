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
import androidx.compose.runtime.Composable
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.shifenmiao.ai.component.AIChatComponent
import com.shifenmiao.ai.component.AIDuelChatComponent
import com.shifenmiao.ai.component.AIHistoryCenterComponent
import com.shifenmiao.ai.component.AgentComponent
import com.shifenmiao.ai.component.AgentDetailComponent
import com.shifenmiao.ai.component.AgentJsonEditorComponent
import com.shifenmiao.ai.component.CreateAIAgentComponent
import com.shifenmiao.ai.component.TokenUsageComponent
import com.shifenmiao.ai.image.controllers.AIImageComponent
import com.shifenmiao.ai.image.screen.AIGCImageScreen
import com.shifenmiao.ai.screen.AIChatScreen
import com.shifenmiao.ai.screen.AIHistoryCenterScreen
import com.shifenmiao.ai.screen.AgentDetailScreen
import com.shifenmiao.ai.screen.AgentScreen
import com.shifenmiao.ai.screen.AgentJsonEditorScreen
import com.shifenmiao.ai.screen.CreateAIAgentScreen
import com.shifenmiao.ai.screen.TokenUsageScreen
import com.shifenmiao.common.components.category.ReorderableComponent
import com.shifenmiao.common.components.category.ReorderableScreen
import com.shifenmiao.common.logic.AppComponent
import com.wanbaohe.document.component.DocumentConvertComponent
import com.wanbaohe.document.screen.DocumentConvertScreen
import com.shifenmiao.lifetime.component.LifeTimeAddCountdownComponent
import com.shifenmiao.lifetime.component.LifeTimeAddEventComponent
import com.shifenmiao.lifetime.component.LifeTimeAddMilestoneComponent
import com.shifenmiao.lifetime.component.LifeTimeComponent
import com.shifenmiao.lifetime.component.LifeTimeCountdownDetailComponent
import com.shifenmiao.lifetime.component.LifeTimeMilestoneDetailComponent
import com.shifenmiao.lifetime.component.LifeTimeSettingsComponent
import com.shifenmiao.lifetime.component.LifeTimeWelcomeComponent
import com.shifenmiao.lifetime.screen.LifeTimeAddCountdownScreen
import com.shifenmiao.lifetime.screen.LifeTimeAddEventScreen
import com.shifenmiao.lifetime.screen.LifeTimeAddMilestoneScreen
import com.shifenmiao.lifetime.screen.LifeTimeCountdownDetailScreen
import com.shifenmiao.lifetime.screen.LifeTimeMilestoneDetailScreen
import com.shifenmiao.lifetime.screen.LifeTimeScreen
import com.shifenmiao.lifetime.screen.LifeTimeSettingsScreen
import com.shifenmiao.lifetime.screen.LifeTimeWelcomeScreen
import com.shifenmiao.login.LoginScreen
import com.shifenmiao.login.RegistrationScreen
import com.shifenmiao.login.viewModel.LoginComponent
import com.shifenmiao.marktodo.screen.MarkTodoRouterScreen
import com.shifenmiao.marktodo.screenLogic.MarkTodoRouterComponent
import com.shifenmiao.marquee.screen.FullScreenSubtitles
import com.wanbaohe.passwordvault.router.PasswordVaultRouterScreen
import com.wanbaohe.passwordvault.router.screenLogic.PasswordVaultRouterComponent
import com.wanbaohe.a2ui.workbench.A2uiWorkbenchComponent
import com.wanbaohe.a2ui.workbench.A2uiWorkbenchScreen
import com.wanbaohe.blessingwall.component.BlessingRecordComponent
import com.wanbaohe.blessingwall.component.BlessingWallComponent
import com.wanbaohe.mysterybox.component.MysteryBoxComponent
import com.wanbaohe.mysterybox.screen.MysteryBoxScreen
import com.wanbaohe.poem.component.PoemComponent
import com.wanbaohe.poem.component.PoemSearchComponent
import com.wanbaohe.poem.screen.PoemScreen
import com.wanbaohe.poem.screen.PoemSearchScreen
import com.wanbaohe.aiassistant.component.AIAssistantHubComponent
import com.wanbaohe.aiassistant.screen.AIAssistantHubScreen
import com.wanbaohe.blessingwall.screen.BlessingRecordScreen
import com.wanbaohe.blessingwall.screen.BlessingWallScreen
import com.shifenmiao.marquee.screen.MarqueeScreen
import com.shifenmiao.marquee.screenLogic.MarqueeComponent
import com.shifenmiao.model.DataItem
import com.shifenmiao.model.HomeTabKey
import com.shifenmiao.online.component.CreateHtmlComponent
import com.shifenmiao.online.component.CreateNoteComponent
import com.shifenmiao.online.component.EditPromptComponent
import com.shifenmiao.online.component.ItemListComponent
import com.shifenmiao.online.component.NoteItemComponent
import com.shifenmiao.online.component.PlaygroundComponent
import com.shifenmiao.online.screen.CreateHtmlScreen
import com.shifenmiao.online.screen.CreateNoteScreen
import com.shifenmiao.online.screen.EditPromptScreen
import com.shifenmiao.online.screen.MiniProgramScreen
import com.shifenmiao.online.screen.NoteItemScreen
import com.shifenmiao.search.logic.SearchComponent
import com.shifenmiao.search.screen.SearchScreen
import com.shifenmiao.webview.BaseWebViewScreen
import com.shifenmiao.webview.WebViewComponent
import com.wanbaohe.collagemaker.presentation.CollageMakerContent
import com.wanbaohe.collagemaker.presentation.screenLogic.CollageMakerComponent
import com.wanbaohe.colortools.presentation.ColorToolsContent
import com.wanbaohe.colortools.presentation.screenLogic.ColorToolsComponent
import com.wanbaohe.asciiart.presentation.AsciiArtContent
import com.wanbaohe.asciiart.presentation.screenLogic.AsciiArtComponent
import com.wanbaohe.audiocoverextractor.ui.AudioCoverExtractorContent
import com.wanbaohe.audiocoverextractor.ui.screenLogic.AudioCoverExtractorComponent
import com.wanbaohe.base64tools.presentation.Base64ToolsContent
import com.wanbaohe.base64tools.presentation.screenLogic.Base64ToolsComponent
import com.t8rin.imagetoolbox.feature.checksum_tools.presentation.ChecksumToolsContent
import com.t8rin.imagetoolbox.feature.checksum_tools.presentation.screenLogic.ChecksumToolsComponent
import com.t8rin.imagetoolbox.feature.cipher.presentation.CipherContent
import com.t8rin.imagetoolbox.feature.cipher.presentation.screenLogic.CipherComponent
import com.t8rin.imagetoolbox.feature.compare.presentation.CompareContent
import com.t8rin.imagetoolbox.feature.compare.presentation.screenLogic.CompareComponent
import com.wanbaohe.crop.presentation.CropContent
import com.wanbaohe.crop.presentation.screenLogic.CropComponent
import com.wanbaohe.documentscanner.presentation.DocumentScannerContent
import com.wanbaohe.documentscanner.presentation.screenLogic.DocumentScannerComponent
import com.wanbaohe.draw.presentation.DrawContent
import com.wanbaohe.draw.presentation.screenLogic.DrawComponent
import com.wanbaohe.editexif.presentation.EditExifContent
import com.wanbaohe.editexif.presentation.screenLogic.EditExifComponent
import com.wanbaohe.formatconversion.presentation.FormatConversionContent
import com.wanbaohe.formatconversion.presentation.screenLogic.FormatConversionComponent
import com.wanbaohe.giftools.presentation.GifToolsContent
import com.wanbaohe.giftools.presentation.screenLogic.GifToolsComponent
import com.wanbaohe.gradientmaker.presentation.GradientMakerContent
import com.wanbaohe.gradientmaker.presentation.screenLogic.GradientMakerComponent
import com.wanbaohe.imagepreview.presentation.ImagePreviewContent
import com.wanbaohe.imagepreview.presentation.screenLogic.ImagePreviewComponent
import com.wanbaohe.imagestacking.presentation.ImageStackingContent
import com.wanbaohe.imagestacking.presentation.screenLogic.ImageStackingComponent
import com.wanbaohe.imagestitch.presentation.ImageStitchingContent
import com.wanbaohe.imagestitch.presentation.screenLogic.ImageStitchingComponent
import com.t8rin.imagetoolbox.feature.libraries_info.presentation.LibrariesInfoContent
import com.t8rin.imagetoolbox.feature.libraries_info.presentation.screenLogic.LibrariesInfoComponent
import com.wanbaohe.limitsresize.presentation.LimitsResizeContent
import com.wanbaohe.limitsresize.presentation.screenLogic.LimitsResizeComponent
import com.wanbaohe.loadnetimage.presentation.LoadNetImageContent
import com.wanbaohe.loadnetimage.presentation.screenLogic.LoadNetImageComponent
import com.wanbaohe.markuplayers.presentation.MarkupLayersContent
import com.wanbaohe.markuplayers.presentation.screenLogic.MarkupLayersComponent
import com.wanbaohe.textcard.presentation.TextCardContent
import com.wanbaohe.core.ui.widget.enhanced.EditorPreviewBlurScope
import com.wanbaohe.textcard.presentation.screenLogic.TextCardComponent
import com.wanbaohe.meshgradients.presentation.MeshGradientsContent
import com.wanbaohe.meshgradients.presentation.screenLogic.MeshGradientsComponent
import com.wanbaohe.palettetools.presentation.PaletteToolsContent
import com.wanbaohe.palettetools.presentation.screenLogic.PaletteToolsComponent
import com.t8rin.imagetoolbox.feature.pdf_tools.presentation.router.PdfRouterScreen
import com.t8rin.imagetoolbox.feature.pdf_tools.presentation.router.screenLogic.PdfRouterComponent
import com.t8rin.imagetoolbox.feature.pick_color.presentation.PickColorFromImageContent
import com.t8rin.imagetoolbox.feature.pick_color.presentation.screenLogic.PickColorFromImageComponent
import com.wanbaohe.resizeconvert.presentation.ResizeAndConvertContent
import com.wanbaohe.resizeconvert.presentation.screenLogic.ResizeAndConvertComponent
import com.wanbaohe.scanqrcode.presentation.ScanCodeContent
import com.wanbaohe.scanqrcode.presentation.ScanQrCodeContent
import com.wanbaohe.scanqrcode.presentation.screenLogic.ScanCodeComponent
import com.wanbaohe.scanqrcode.presentation.screenLogic.ScanQrCodeComponent
import com.t8rin.imagetoolbox.feature.settings.presentation.screenLogic.SettingsComponent
import com.wanbaohe.singleedit.presentation.SingleEditContent
import com.wanbaohe.singleedit.presentation.screenLogic.SingleEditComponent
import com.wanbaohe.svgmaker.presentation.SvgMakerContent
import com.wanbaohe.svgmaker.presentation.screenLogic.SvgMakerComponent
import com.wanbaohe.wallpapersexport.presentation.WallpapersExportContent
import com.wanbaohe.wallpapersexport.presentation.screenLogic.WallpapersExportComponent
import com.shifenmiao.app.watermarking.presentation.WatermarkingContent
import com.shifenmiao.app.watermarking.presentation.screenLogic.WatermarkingComponent
import com.wanbaohe.weightresize.presentation.WeightResizeContent
import com.wanbaohe.weightresize.presentation.screenLogic.WeightResizeComponent
import com.t8rin.imagetoolbox.feature.zip.presentation.ZipBrowserContent
import com.t8rin.imagetoolbox.feature.zip.presentation.ZipContent
import com.t8rin.imagetoolbox.feature.zip.presentation.screenLogic.ZipBrowserComponent
import com.t8rin.imagetoolbox.feature.zip.presentation.screenLogic.ZipComponent
import com.wanbaohe.imagecutting.presentation.ImageCutterContent
import com.wanbaohe.imagecutting.presentation.screenLogic.ImageCutterComponent
import com.wanbaohe.imagesplitting.presentation.ImageSplitterContent
import com.wanbaohe.imagesplitting.presentation.screenLogic.ImageSplitterComponent
import com.t8rin.imagetoolbox.library_details.presentation.LibraryDetailsContent
import com.t8rin.imagetoolbox.library_details.presentation.screenLogic.LibraryDetailsComponent
import com.wanbaohe.noisegeneration.presentation.NoiseGenerationContent
import com.wanbaohe.noisegeneration.presentation.screenLogic.NoiseGenerationComponent
import com.wanbaohe.altitude.component.AltitudeComponent
import com.wanbaohe.altitude.screen.AltitudeScreen
import com.wanbaohe.noisemeter.component.NoiseMeterComponent
import com.wanbaohe.noisemeter.screen.NoiseMeterScreen
import com.wanbaohe.ocr.component.OnDeviceOcrComponent
import com.wanbaohe.ocr.screen.OnDeviceOcrScreen
import com.wanbaohe.translator.component.TranslatorComponent
import com.wanbaohe.translator.screen.TranslatorScreen
import com.wanbaohe.app.app_screen.NewAppScreen
import com.wanbaohe.app.daily.component.DailyHubComponent
import com.wanbaohe.app.hub.favorites.FavoritesHubComponent
import com.wanbaohe.app.hub.favorites.FavoritesScreen
import com.wanbaohe.app.hub.recent.RecentActivityScreen
import com.wanbaohe.app.hub.recent.RecentHubComponent
import com.wanbaohe.blog.logic.BlogComponent
import com.wanbaohe.blog.logic.CreateFeedbackComponent
import com.wanbaohe.blog.screen.BlogDetailScreen
import com.wanbaohe.blog.screen.CreateFeedbackScreen
import com.wanbaohe.blog.screen.FeedbackScreen
import com.wanbaohe.bookkeeping.router.BookkeepingRouterScreen
import com.wanbaohe.bookkeeping.router.screenLogic.BookkeepingRouterComponent
import com.wanbaohe.recordcenter.router.RecordCenterRouterScreen
import com.wanbaohe.recordcenter.router.screenLogic.RecordCenterRouterComponent
import com.wanbaohe.habittracker.router.HabitTrackerRouterScreen
import com.wanbaohe.habittracker.router.screenLogic.HabitTrackerRouterComponent
import com.wanbaohe.notification.component.NotificationComponent
import com.wanbaohe.notification.screen.NotificationScreen
import com.wanbaohe.householditems.component.HouseholdItemsComponent
import com.wanbaohe.householditems.screen.HouseholdItemsScreen
import com.wanbaohe.calendar.router.CalendarRouterScreen
import com.wanbaohe.calendar.router.screenLogic.CalendarRouterComponent
import com.wanbaohe.camera.watermark.presentation.screen.CameraWatermarkScreen
import com.wanbaohe.camera.watermark.presentation.screenLogic.CameraWatermarkComponent
import com.wanbaohe.selfielight.presentation.screen.SelfieLightScreen
import com.wanbaohe.selfielight.presentation.screenLogic.SelfieLightComponent
import com.wanbaohe.compass.component.CompassComponent
import com.wanbaohe.compass.screen.CompassScreen
import com.wanbaohe.appmanager.component.AppManagerComponent
import com.wanbaohe.appmanager.screen.AppManagerScreen
import com.wanbaohe.devicestatus.component.DeviceStatusComponent
import com.wanbaohe.devicestatus.screen.DeviceStatusScreen
import com.wanbaohe.cloud.storage.screen.CloudStorageScreen
import com.wanbaohe.measurement.component.MeasurementComponent
import com.wanbaohe.measurement.screen.MeasurementScreen
import com.wanbaohe.cloud.storage.screenLogic.CloudStorageComponent
import com.wanbaohe.deadpixeltest.component.DeadPixelTestComponent
import com.wanbaohe.deadpixeltest.screen.DeadPixelTestScreen
import com.wanbaohe.decisionwheel.component.DecisionWheelRouterComponent
import com.wanbaohe.decisionwheel.screen.DecisionWheelRouterScreen
import com.wanbaohe.periodic.PeriodicTableComponent
import com.wanbaohe.periodic.PeriodicTableScreen
import com.wanbaohe.diceroller.component.DiceRollerComponent
import com.wanbaohe.diceroller.screen.DiceRollerScreen
import com.wanbaohe.mathvisualizer.component.MathVisualizerComponent
import com.wanbaohe.mathvisualizer.screen.MathVisualizerScreen
import com.wanbaohe.constellation.component.ConstellationComponent
import com.wanbaohe.constellation.screen.ConstellationScreen
import com.wanbaohe.chinesezodiac.component.ChineseZodiacComponent
import com.wanbaohe.chinesezodiac.screen.ChineseZodiacScreen
import com.wanbaohe.iching.component.IChingDivinationComponent
import com.wanbaohe.iching.component.IChingHistoryComponent
import com.wanbaohe.iching.screen.IChingDivinationScreen
import com.wanbaohe.iching.screen.IChingHistoryScreen
import com.wanbaohe.file.browser.screen.FileBrowserScreen
import com.wanbaohe.file.browser.screenLogic.FileBrowserComponent
import com.wanbaohe.file_transfer.screen.FileTransferScreen
import com.wanbaohe.file_transfer.screenLogic.FileTransferComponent
import com.wanbaohe.game2048.component.Game2048Component
import com.wanbaohe.game2048.screen.Game2048Screen
import com.wanbaohe.xiangqi.router.XiangqiRouterScreen
import com.wanbaohe.gomoku.router.GomokuRouterScreen
import com.wanbaohe.weiqi.router.WeiqiRouterScreen
import com.wanbaohe.gomoku.router.screenLogic.GomokuRouterComponent
import com.wanbaohe.weiqi.router.WeiqiRouterComponent
import com.wanbaohe.chess.router.ChessRouterScreen
import com.wanbaohe.chess.router.screenLogic.ChessRouterComponent
import com.wanbaohe.xiangqi.router.screenLogic.XiangqiRouterComponent
import com.shifenmiao.webview.browser.BrowserComponent
import com.shifenmiao.webview.browser.BrowserScreen
import com.wanbaohe.survive30s.component.Survive30sComponent
import com.wanbaohe.survive30s.screen.Survive30sScreen
import com.wanbaohe.pinball.component.PinballComponent
import com.wanbaohe.pinball.screen.PinballScreen
import com.wanbaohe.snake.component.SnakeComponent
import com.wanbaohe.snake.screen.SnakeScreen
import com.wanbaohe.idphoto.presentation.screen.IdPhotoScreen
import com.wanbaohe.idphoto.presentation.screenLogic.IdPhotoComponent
import com.wanbaohe.imageviewer.components.ImageViewerScreen
import com.wanbaohe.imageviewer.screenLogic.ImageViewerComponent
import com.wanbaohe.loancalculator.LoanCalculatorScreen
import com.wanbaohe.markdown.edit.component.MarkdownEditorComponent
import com.wanbaohe.markdown.edit.screen.MarkdownEditorScreen
import com.wanbaohe.profile.ProfileScreen
import com.wanbaohe.profile.screen.AboutModelScreen
import com.wanbaohe.profile.screen.AboutUsScreen
import com.wanbaohe.profile.screen.BuyCoffeeScreen
import com.wanbaohe.profile.clearspace.component.ClearSpaceComponent
import com.wanbaohe.profile.screen.ClearSpaceScreen
import com.wanbaohe.profile.screen.CommunityScreen
import com.wanbaohe.profile.screen.LocalPersonalProfileScreen
import com.wanbaohe.profile.screen.UserInfoScreen
import com.wanbaohe.profile.screen.VipLevelScreen
import com.wanbaohe.profile.viewmodel.PayComponent
import com.wanbaohe.schedule.component.ScheduleComponent
import com.wanbaohe.schedule.screen.ScheduleScreen
import com.wanbaohe.speedtest.component.SpeedTestComponent
import com.wanbaohe.speedtest.screen.SpeedTestScreen
import com.wanbaohe.setting.router.SettingRouterScreen
import com.wanbaohe.setting.router.screenLogic.SettingRouterComponent
import com.wanbaohe.teleprompter.component.TeleprompterComponent
import com.wanbaohe.teleprompter.screen.TeleprompterScreen
import com.wanbaohe.aidetect.component.AiDetectComponent
import com.wanbaohe.aidetect.screen.AiDetectScreen
import com.wanbaohe.unitconverter.component.UnitConverterComponent
import com.wanbaohe.unitconverter.screen.UnitConverterScreen


sealed interface NavigationChild {

    @Composable
    fun Content()


    class Cipher(private val component: CipherComponent) : NavigationChild {
        @Composable
        override fun Content() = CipherContent(component)
    }

    class CollageMaker(private val component: CollageMakerComponent) : NavigationChild {
        @Composable
        override fun Content() = CollageMakerContent(component)
    }

    class ColorTools(private val component: ColorToolsComponent) : NavigationChild {
        @Composable
        override fun Content() = ColorToolsContent(component)
    }

    class Compare(private val component: CompareComponent) : NavigationChild {
        @Composable
        override fun Content() = CompareContent(component)
    }

    class Crop(private val component: CropComponent) : NavigationChild {
        @Composable
        override fun Content() = CropContent(component)
    }

    class DocumentScanner(private val component: DocumentScannerComponent) : NavigationChild {
        @Composable
        override fun Content() = DocumentScannerContent(component)
    }

    class Draw(private val component: DrawComponent) : NavigationChild {
        @Composable
        override fun Content() = DrawContent(component)
    }

    class FormatConversion(private val component: FormatConversionComponent) : NavigationChild {
        @Composable
        override fun Content() = FormatConversionContent(component)
    }

    class PaletteTools(private val component: PaletteToolsComponent) : NavigationChild {
        @Composable
        override fun Content() = PaletteToolsContent(component)
    }

    class GifTools(private val component: GifToolsComponent) : NavigationChild {
        @Composable
        override fun Content() = GifToolsContent(component)
    }

    class GradientMaker(private val component: GradientMakerComponent) : NavigationChild {
        @Composable
        override fun Content() = EditorPreviewBlurScope { GradientMakerContent(component) }
    }

    class ImagePreview(private val component: ImagePreviewComponent) : NavigationChild {
        @Composable
        override fun Content() = ImagePreviewContent(component)
    }

    class ImageSplitting(private val component: ImageSplitterComponent) : NavigationChild {
        @Composable
        override fun Content() = ImageSplitterContent(component)
    }

    class ImageStacking(private val component: ImageStackingComponent) : NavigationChild {
        @Composable
        override fun Content() = ImageStackingContent(component)
    }

    class ImageStitching(private val component: ImageStitchingComponent) : NavigationChild {
        @Composable
        override fun Content() = ImageStitchingContent(component)
    }

    class LimitResize(private val component: LimitsResizeComponent) : NavigationChild {
        @Composable
        override fun Content() = LimitsResizeContent(component)
    }

    class LoadNetImage(private val component: LoadNetImageComponent) : NavigationChild {
        @Composable
        override fun Content() = LoadNetImageContent(component)
    }

    class NoiseGeneration(private val component: NoiseGenerationComponent) : NavigationChild {
        @Composable
        override fun Content() = NoiseGenerationContent(component)
    }

    class PdfTools(private val component: PdfRouterComponent) : NavigationChild {
        @Composable
        override fun Content() = PdfRouterScreen(component)
    }

    class Xiangqi(private val component: XiangqiRouterComponent) : NavigationChild {
        @Composable
        override fun Content() = XiangqiRouterScreen(component)
    }

    class Weiqi(private val component: WeiqiRouterComponent) : NavigationChild {
        @Composable
        override fun Content() = WeiqiRouterScreen(component)
    }

    class Gomoku(private val component: GomokuRouterComponent) : NavigationChild {
        @Composable
        override fun Content() = GomokuRouterScreen(component)
    }

    class Chess(private val component: ChessRouterComponent) : NavigationChild {
        @Composable
        override fun Content() = ChessRouterScreen(component)
    }

    class PickColorFromImage(private val component: PickColorFromImageComponent) : NavigationChild {
        @Composable
        override fun Content() = PickColorFromImageContent(component)
    }

    class ResizeAndConvert(private val component: ResizeAndConvertComponent) : NavigationChild {
        @Composable
        override fun Content() = ResizeAndConvertContent(component)
    }

    class ScanCode(private val component: ScanCodeComponent) : NavigationChild {
        @Composable
        override fun Content() = ScanCodeContent(component)
    }

    class ScanQrCode(private val component: ScanQrCodeComponent) : NavigationChild {
        @Composable
        override fun Content() = ScanQrCodeContent(component)
    }

    class SingleEdit(private val component: SingleEditComponent) : NavigationChild {
        @Composable
        override fun Content() = SingleEditContent(component)
    }

    class SvgMaker(private val component: SvgMakerComponent) : NavigationChild {
        @Composable
        override fun Content() = SvgMakerContent(component)
    }

    class Watermarking(private val component: WatermarkingComponent) : NavigationChild {
        @Composable
        override fun Content() = WatermarkingContent(component)
    }

    class WeightResize(private val component: WeightResizeComponent) : NavigationChild {
        @Composable
        override fun Content() = WeightResizeContent(component)
    }

    class Zip(private val component: ZipComponent) : NavigationChild {
        @Composable
        override fun Content() = ZipContent(component)
    }

    class ZipBrowser(private val component: ZipBrowserComponent) : NavigationChild {
        @Composable
        override fun Content() = ZipBrowserContent(component)
    }

    class LibrariesInfo(private val component: LibrariesInfoComponent) : NavigationChild {
        @Composable
        override fun Content() = LibrariesInfoContent(component)
    }

    class MarkupLayers(private val component: MarkupLayersComponent) : NavigationChild {
        @Composable
        override fun Content() = EditorPreviewBlurScope { MarkupLayersContent(component) }
    }

    class TextCard(private val component: TextCardComponent) : NavigationChild {
        @Composable
        override fun Content() = EditorPreviewBlurScope { TextCardContent(component) }
    }

    class Base64Tools(private val component: Base64ToolsComponent) : NavigationChild {
        @Composable
        override fun Content() = Base64ToolsContent(component)
    }

    class ChecksumTools(private val component: ChecksumToolsComponent) : NavigationChild {
        @Composable
        override fun Content() = ChecksumToolsContent(component)
    }

    class MeshGradients(private val component: MeshGradientsComponent) : NavigationChild {
        @Composable
        override fun Content() = MeshGradientsContent(component)
    }

    class EditExif(private val component: EditExifComponent) : NavigationChild {
        @Composable
        override fun Content() = EditExifContent(component)
    }

    class ImageCutter(private val component: ImageCutterComponent) : NavigationChild {
        @Composable
        override fun Content() = ImageCutterContent(component)
    }

    class AudioCoverExtractor(
        private val component: AudioCoverExtractorComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = AudioCoverExtractorContent(component)
    }

    class LibraryDetails(private val component: LibraryDetailsComponent) : NavigationChild {
        @Composable
        override fun Content() = LibraryDetailsContent(component)
    }

    class WallpapersExport(private val component: WallpapersExportComponent) : NavigationChild {
        @Composable
        override fun Content() = WallpapersExportContent(component)
    }

    class DataSync(private val component: com.shifenmiao.common.export.DataSyncComponent) : NavigationChild {
        @Composable
        override fun Content() = com.shifenmiao.common.export.DataSyncScreen(component)
    }

    class BackupCenter(private val component: com.shifenmiao.common.backup.BackupCenterComponent) : NavigationChild {
        @Composable
        override fun Content() = com.shifenmiao.common.backup.BackupCenterScreen(component)
    }

    class AsciiArt(private val component: AsciiArtComponent) : NavigationChild {
        @Composable
        override fun Content() = AsciiArtContent(component)
    }


    class NewApp(
        private val appComponent: AppComponent,
        private val itemListComponent: ItemListComponent,
        private val playgroundComponent: PlaygroundComponent,
        private val dailyHubComponentProvider: () -> DailyHubComponent,
        private val favoritesHubComponentProvider: () -> FavoritesHubComponent,
        private val recentHubComponentProvider: () -> RecentHubComponent,
        private val initialTab: HomeTabKey? = null,
    ) : NavigationChild {
        private val dailyHubComponent: DailyHubComponent by lazy(LazyThreadSafetyMode.NONE) {
            dailyHubComponentProvider()
        }
        private val favoritesHubComponent: FavoritesHubComponent by lazy(LazyThreadSafetyMode.NONE) {
            favoritesHubComponentProvider()
        }
        private val recentHubComponent: RecentHubComponent by lazy(LazyThreadSafetyMode.NONE) {
            recentHubComponentProvider()
        }

        @Composable
        override fun Content() = NewAppScreen(
            appComponent = appComponent,
            itemListComponent = itemListComponent,
            playgroundComponent = playgroundComponent,
            dailyHubComponentProvider = { dailyHubComponent },
            favoritesHubComponentProvider = { favoritesHubComponent },
            recentHubComponentProvider = { recentHubComponent },
            initialTab = initialTab,
        )
    }

    class Favorites(
        private val component: FavoritesHubComponent,
        private val onGoBack: () -> Unit,
    ) : NavigationChild {
        @Composable
        override fun Content() = FavoritesScreen(
            component = component,
            onGoBack = onGoBack,
        )
    }

    class RecentActivity(
        private val component: RecentHubComponent,
        private val onGoBack: () -> Unit,
    ) : NavigationChild {
        @Composable
        override fun Content() = RecentActivityScreen(
            component = component,
            onGoBack = onGoBack,
        )
    }

    class Profile(
        private val settingsComponent: SettingsComponent,
        private val appComponent: AppComponent,
        private val loginComponent: LoginComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = ProfileScreen(
            settingsComponent = settingsComponent,
            appComponent = appComponent,
            loginComponent = loginComponent
        )
    }

    class ClearSpace(
        private val clearSpaceComponent: ClearSpaceComponent,
    ) : NavigationChild {
        @Composable
        override fun Content() = ClearSpaceScreen(
            component = clearSpaceComponent,
        )
    }


    class Marquee(
        private val appComponent: AppComponent,
        private val component: MarqueeComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = MarqueeScreen(
            onGoBack = appComponent.onGoBack,
            component = component
        )
    }


    class Calendar(
        private val calendarRouterComponent: CalendarRouterComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = CalendarRouterScreen(
            component = calendarRouterComponent
        )
    }

    class CalendarShare(
        private val shareComponent: com.wanbaohe.calendar.share.CalendarShareComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = com.wanbaohe.calendar.share.CalendarShareScreen(
            component = shareComponent
        )
    }

    class Schedule(
        private val scheduleComponent: ScheduleComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = ScheduleScreen(
            component = scheduleComponent
        )
    }

    class Feedback(
        private val appComponent: AppComponent,
        private val blogComponent: BlogComponent,
    ) : NavigationChild {
        @Composable
        override fun Content() = FeedbackScreen(
            blogComponent = blogComponent,
            appComponent = appComponent
        )
    }

    class WebView(
        private val webViewComponent: WebViewComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = BaseWebViewScreen(
            webViewComponent = webViewComponent
        )
    }

    class OpenFilePicker(
        private val appComponent: AppComponent,
        private val screen: Screen.OpenFilePicker
    ) : NavigationChild {
        @Composable
        override fun Content() = OpenFilePickerActionScreen(
            screen = screen,
            appComponent = appComponent
        )
    }

    class MiniProgram(
        private val appComponent: AppComponent,
        private val dataItem: DataItem
    ) : NavigationChild {
        @Composable
        override fun Content() = MiniProgramScreen(
            dataItem = dataItem,
            onGoBack = appComponent.onGoBack,
            appComponent = appComponent
        )
    }

    class Registration(
        private val appComponent: AppComponent,
        private val loginComponent: LoginComponent,
        private val onLoginSuccess: () -> Unit
    ) : NavigationChild {
        @Composable
        override fun Content() = RegistrationScreen(
            loginComponent = loginComponent,
            onLoginSuccess = onLoginSuccess,
            onGoBack = appComponent.onGoBack
        )
    }

    class Login(
        private val appComponent: AppComponent,
        private val loginComponent: LoginComponent,
        private val onLoginSuccess: () -> Unit
    ) : NavigationChild {
        @Composable
        override fun Content() = LoginScreen(
            loginComponent = loginComponent,
            onLoginSuccess = onLoginSuccess,
            onGoBack = appComponent.onGoBack,
            appComponent = appComponent
        )
    }

    class FullScreenSubtitlesChild(
        private val appComponent: AppComponent,
        private val component: MarqueeComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = FullScreenSubtitles(
            onGoBack = appComponent.onGoBack,
            component = component
        )
    }

    class AgentDetail(
        private val appComponent: AppComponent,
        private val agentDetailComponent: AgentDetailComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = AgentDetailScreen(
            agentDetailComponent = agentDetailComponent,
            appComponent = appComponent
        )
    }

    class Agent(
        private val appComponent: AppComponent,
        private val agentComponent: AgentComponent,
        private val isPreview: Boolean,
    ) : NavigationChild {
        @Composable
        override fun Content() = AgentScreen(
            agentComponent = agentComponent,
            appComponent = appComponent,
            isPreview = isPreview,
        )
    }

    class AiChatScreen(
        private val appComponent: AppComponent,
        private val aiChatComponent: AIChatComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = AIChatScreen(
            appComponent = appComponent,
            aiChatComponent = aiChatComponent
        )
    }

    class AIDuelChatScreen(
        private val appComponent: AppComponent,
        private val duelChatComponent: AIDuelChatComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = com.shifenmiao.ai.screen.AIDuelChatScreen(
            appComponent = appComponent,
            duelChatComponent = duelChatComponent
        )
    }

    class AITabChatScreen(
        private val appComponent: AppComponent,
        private val aiChatComponent: AIChatComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = com.shifenmiao.ai.screen.AITabChatScreen(
            appComponent = appComponent,
            aiChatComponent = aiChatComponent
        )
    }

    class AIHistoryCenter(
        private val appComponent: AppComponent,
        private val component: AIHistoryCenterComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = AIHistoryCenterScreen(
            appComponent = appComponent,
            component = component
        )
    }

    class AboutAIModel(
        private val appComponent: AppComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = AboutModelScreen(
            onGoBack = appComponent.onGoBack,
            appComponent = appComponent
        )
    }

    class UserInfo(
        private val appComponent: AppComponent,
        private val loginComponent: LoginComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = UserInfoScreen(
            loginComponent = loginComponent,
            onGoBack = appComponent.onGoBack,
            onNavigateToVipLevel = { appComponent.onNavigate(Screen.VipLevel()) },
            onNavigateToLocalProfile = { appComponent.onNavigate(Screen.LocalPersonalProfile) },
        )
    }

    class LocalPersonalProfile(
        private val appComponent: AppComponent,
    ) : NavigationChild {
        @Composable
        override fun Content() = LocalPersonalProfileScreen(
            onGoBack = appComponent.onGoBack,
            onNavigate = appComponent.onNavigate,
        )
    }

    class BuyCoffee(
        private val appComponent: AppComponent,
        private val loginComponent: LoginComponent,
        private val payComponent: PayComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = BuyCoffeeScreen(
            appComponent = appComponent,
            loginComponent = loginComponent,
            payComponent = payComponent,
            onGoBack = appComponent.onGoBack,
            onNavigateToVipLevel = { appComponent.onNavigate(Screen.VipLevel()) },
            onNavigateToAdWatch = { appComponent.onNavigate(Screen.AdWatch) },
            onNavigateToPlayGame = { appComponent.onNavigate(Screen.Survive30s) },
            onNavigateToPinball = { appComponent.onNavigate(Screen.Pinball) },
            onNavigateToSnake = { appComponent.onNavigate(Screen.Snake) },
            onNavigateToXiangqi = { appComponent.onNavigate(Screen.XiangqiRouter()) },
            onNavigateToChess = { appComponent.onNavigate(Screen.ChessRouter()) },
            onNavigateToGomoku = { appComponent.onNavigate(Screen.GomokuRouter()) },
            onNavigateToMysteryBox = { appComponent.onNavigate(Screen.MysteryBox) },
            onNavigateToAddEngine = {
                appComponent.onNavigate(Screen.AISettings())
            }
        )
    }

    class VipLevel(
        private val appComponent: AppComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = VipLevelScreen(
            onGoBack = appComponent.onGoBack
        )
    }

    class AboutUs(
        private val appComponent: AppComponent,
        private val showContactUs: Boolean = false
    ) : NavigationChild {
        @Composable
        override fun Content() = AboutUsScreen(
            onGoBack = appComponent.onGoBack,
            showContactUs = showContactUs,
            appComponent = appComponent
        )
    }

    class Community(
        private val appComponent: AppComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = CommunityScreen(
            onGoBack = appComponent.onGoBack,
            appComponent = appComponent
        )
    }

    class LoanCalculator(
        private val appComponent: AppComponent
    ) : NavigationChild {
        @Composable
        override fun Content() = LoanCalculatorScreen(
            onGoBack = appComponent.onGoBack
        )
    }

    class AIGCImage(
        private val aiImageComponent: AIImageComponent,
        private val appComponent: AppComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            AIGCImageScreen(
                appComponent = appComponent,
                aiImageComponent = aiImageComponent
            )
        }
    }

    class Search(
        private val appComponent: AppComponent,
        private val searchComponent: SearchComponent,
        private val itemListComponent: ItemListComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            SearchScreen(
                appComponent = appComponent,
                searchComponent = searchComponent,
                itemListComponent = itemListComponent
            )
        }
    }

    class BlogDetail(
        private val appComponent: AppComponent,
        private val blogComponent: BlogComponent,
    ) : NavigationChild {
        @Composable
        override fun Content() = BlogDetailScreen(
            blogComponent = blogComponent,
            appComponent = appComponent
        )
    }

    class CreateFeedback(
        private val appComponent: AppComponent,
        private val createFeedbackComponent: CreateFeedbackComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            CreateFeedbackScreen(
                appComponent = appComponent,
                createFeedbackComponent = createFeedbackComponent
            )
        }
    }

    class CreateNote(
        val createNoteComponent: CreateNoteComponent,
        val appComponent: AppComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            CreateNoteScreen(
                appComponent = appComponent,
                createNoteComponent = createNoteComponent
            )
        }
    }

    class CreateHtml(
        val createHtmlComponent: CreateHtmlComponent,
        val appComponent: AppComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            CreateHtmlScreen(
                appComponent = appComponent,
                createHtmlComponent = createHtmlComponent
            )
        }
    }

    class NoteItem(
        val noteItemComponent: NoteItemComponent,
        val appComponent: AppComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            NoteItemScreen(
                appComponent = appComponent,
                noteItemComponent = noteItemComponent
            )
        }
    }

    class DecisionWheel(
        val decisionWheelComponent: DecisionWheelRouterComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            DecisionWheelRouterScreen(router = decisionWheelComponent)
        }
    }

    class FileTransfer(
        val fileTransferComponent: FileTransferComponent,
        val appComponent: AppComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            FileTransferScreen(
                transferComponent = fileTransferComponent,
                appComponent = appComponent
            )
        }
    }

    class Reorderable(
        val reorderableComponent: ReorderableComponent,
        val appComponent: AppComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            ReorderableScreen(
                reorderableComponent = reorderableComponent,
                onGoBack = appComponent.onGoBack
            )
        }
    }

    class FileBrowser(
        val fileBrowserComponent: FileBrowserComponent,
        val appComponent: AppComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            FileBrowserScreen(
                fileBrowserComponent = fileBrowserComponent,
                onGoBack = appComponent.onGoBack
            )
        }
    }

    class CloudStorage(
        val cloudStorageComponent: CloudStorageComponent,
        val appComponent: AppComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            CloudStorageScreen(
                component = cloudStorageComponent,
                onGoBack = appComponent.onGoBack
            )
        }
    }

    class MarkTodoRouter(
        val markTodoRouterComponent: MarkTodoRouterComponent,
    ) : NavigationChild {
        @Composable
        override fun Content() {
            MarkTodoRouterScreen(
                component = markTodoRouterComponent,
                onGoBack = markTodoRouterComponent.onGoBack
            )
        }
    }

    class PasswordVault(
        val passwordVaultRouterComponent: PasswordVaultRouterComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            PasswordVaultRouterScreen(
                component = passwordVaultRouterComponent
            )
        }
    }

    class A2UI(
        val a2uiComponent: A2uiWorkbenchComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            A2uiWorkbenchScreen(component = a2uiComponent)
        }
    }

    class BlessingWall(
        private val component: BlessingWallComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            BlessingWallScreen(component = component)
        }
    }

    class BlessingWallRecord(
        private val component: BlessingRecordComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            BlessingRecordScreen(component = component)
        }
    }

    class MysteryBox(
        private val component: MysteryBoxComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            MysteryBoxScreen(component = component)
        }
    }

    class Poem(
        private val component: PoemComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            PoemScreen(component = component)
        }
    }

    class PoemSearch(
        private val component: PoemSearchComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            PoemSearchScreen(component = component)
        }
    }

    class AIAssistantHub(
        private val component: AIAssistantHubComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            AIAssistantHubScreen(component = component)
        }
    }

    class Bookkeeping(
        private val component: BookkeepingRouterComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            BookkeepingRouterScreen(component = component)
        }
    }

    class RecordCenter(
        private val component: RecordCenterRouterComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            RecordCenterRouterScreen(component = component)
        }
    }

    class HabitTracker(
        private val component: HabitTrackerRouterComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            HabitTrackerRouterScreen(component = component)
        }
    }

    class Notification(
        private val component: NotificationComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            NotificationScreen(component = component)
        }
    }

    class HouseholdItems(
        private val component: HouseholdItemsComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            HouseholdItemsScreen(component = component, onGoBack = component.onGoBack)
        }
    }

    class Period(
        private val component: com.wanbaohe.period.router.screenLogic.PeriodRouterComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            com.wanbaohe.period.router.PeriodRouterScreen(component = component)
        }
    }

    class LifeTime(
        val lifeTimeComponent: LifeTimeComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            LifeTimeScreen(component = lifeTimeComponent)
        }
    }

    class LifeTimeSettings(
        val lifeTimeSettingsComponent: LifeTimeSettingsComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            LifeTimeSettingsScreen(component = lifeTimeSettingsComponent)
        }
    }

    class LifeTimeAddEvent(
        val lifeTimeAddEventComponent: LifeTimeAddEventComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            LifeTimeAddEventScreen(component = lifeTimeAddEventComponent)
        }
    }

    class LifeTimeAddMilestone(
        val lifeTimeAddMilestoneComponent: LifeTimeAddMilestoneComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            LifeTimeAddMilestoneScreen(component = lifeTimeAddMilestoneComponent)
        }
    }

    class LifeTimeMilestoneDetail(
        val lifeTimeMilestoneDetailComponent: LifeTimeMilestoneDetailComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            LifeTimeMilestoneDetailScreen(component = lifeTimeMilestoneDetailComponent)
        }
    }

    class LifeTimeAddCountdown(
        val lifeTimeAddCountdownComponent: LifeTimeAddCountdownComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            LifeTimeAddCountdownScreen(component = lifeTimeAddCountdownComponent)
        }
    }

    class LifeTimeCountdownDetail(
        val lifeTimeCountdownDetailComponent: LifeTimeCountdownDetailComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            LifeTimeCountdownDetailScreen(component = lifeTimeCountdownDetailComponent)
        }
    }

    class LifeTimeWelcome(
        val lifeTimeWelcomeComponent: LifeTimeWelcomeComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            LifeTimeWelcomeScreen(component = lifeTimeWelcomeComponent)
        }
    }

    class CameraWatermark(
        val cameraWatermarkComponent: CameraWatermarkComponent,
    ) : NavigationChild {
        @Composable
        override fun Content() {
            EditorPreviewBlurScope {
                CameraWatermarkScreen(component = cameraWatermarkComponent)
            }
        }
    }

    class SelfieLight(
        val component: SelfieLightComponent,
    ) : NavigationChild {
        @Composable
        override fun Content() {
            SelfieLightScreen(component = component)
        }
    }

    class IdPhoto(
        val idPhotoComponent: IdPhotoComponent,
        val appComponent: AppComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            IdPhotoScreen(
                component = idPhotoComponent,
                appComponent = appComponent
            )
        }
    }

    class ImageViewer(
        val imageViewerComponent: ImageViewerComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            ImageViewerScreen(
                imageViewerComponent = imageViewerComponent
            )
        }
    }

    class MarkdownEditor(
        val markdownEditorComponent: MarkdownEditorComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            MarkdownEditorScreen(
                component = markdownEditorComponent
            )
        }
    }

    class DocumentConvert(
        val component: DocumentConvertComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            DocumentConvertScreen(component = component)
        }
    }

    class OnDeviceOcr(
        private val appComponent: AppComponent,
        val component: OnDeviceOcrComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            OnDeviceOcrScreen(
                component = component,
                appComponent = appComponent,
            )
        }
    }

    class Translator(
        val component: TranslatorComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            TranslatorScreen(component = component)
        }
    }


    class Altitude(
        val altitudeComponent: AltitudeComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            AltitudeScreen(component = altitudeComponent)
        }
    }

    class NoiseMeter(
        val noiseMeterComponent: NoiseMeterComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            NoiseMeterScreen(component = noiseMeterComponent)
        }
    }

    class SpeedTest(
        val speedTestComponent: SpeedTestComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            SpeedTestScreen(component = speedTestComponent)
        }
    }

    class UnitConverter(
        val unitConverterComponent: UnitConverterComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            UnitConverterScreen(component = unitConverterComponent)
        }
    }

    class Compass(
        val compassComponent: CompassComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            CompassScreen(component = compassComponent)
        }
    }

    class DeviceStatus(
        val component: DeviceStatusComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            DeviceStatusScreen(component = component)
        }
    }

    class AppManager(
        val component: AppManagerComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            AppManagerScreen(component = component)
        }
    }

    class MeasurementTools(
        val measurementComponent: MeasurementComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            MeasurementScreen(component = measurementComponent)
        }
    }

    class DeadPixelTest(
        val component: DeadPixelTestComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            DeadPixelTestScreen(component = component)
        }
    }

    class Minesweeper(
        val component: com.wanbaohe.minesweeper.component.MinesweeperComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            com.wanbaohe.minesweeper.screen.MinesweeperScreen(component = component)
        }
    }

    class Sudoku(
        val component: com.wanbaohe.sudoku.component.SudokuComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            com.wanbaohe.sudoku.screen.SudokuScreen(component = component)
        }
    }

    class AdWatch(
        val component: com.wanbaohe.adwatch.component.AdWatchComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            com.wanbaohe.adwatch.screen.AdWatchScreen(component = component)
        }
    }

    class ProductRanking(
        val component: com.wanbaohe.productranking.presentation.screenLogic.ProductRankingComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            com.wanbaohe.productranking.presentation.ProductRankingContent(component = component)
        }
    }

    class PeriodicTable(private val component: PeriodicTableComponent) : NavigationChild {
        @Composable
        override fun Content() = PeriodicTableScreen(component)
    }

    class DiceRoller(
        val diceRollerComponent: DiceRollerComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            DiceRollerScreen(component = diceRollerComponent)
        }
    }

    class MathVisualizer(
        val component: MathVisualizerComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            MathVisualizerScreen(component = component)
        }
    }

    class Constellation(
        val component: ConstellationComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            ConstellationScreen(component = component)
        }
    }

    class ChineseZodiac(
        val component: ChineseZodiacComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            ChineseZodiacScreen(component = component)
        }
    }

    class IChingDivination(
        val component: IChingDivinationComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            IChingDivinationScreen(component = component)
        }
    }

    class IChingHistory(
        val component: IChingHistoryComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            IChingHistoryScreen(component = component)
        }
    }

    class Game2048(
        val game2048Component: Game2048Component
    ) : NavigationChild {
        @Composable
        override fun Content() {
            Game2048Screen(component = game2048Component)
        }
    }

    class Teleprompter(
        val teleprompterComponent: TeleprompterComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            TeleprompterScreen(component = teleprompterComponent)
        }
    }

    class AiDetect(
        val component: AiDetectComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            AiDetectScreen(component = component)
        }
    }

    class CreateAIAgent(
        val createAIAgentComponent: CreateAIAgentComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            CreateAIAgentScreen(component = createAIAgentComponent)
        }
    }

    class AgentJsonEditor(
        val agentJsonEditorComponent: AgentJsonEditorComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            AgentJsonEditorScreen(component = agentJsonEditorComponent)
        }
    }

    class CodeEditor(
        val plainTextCodeEditorComponent: com.wanbaohe.code.editor.component.CodeEditorComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            com.wanbaohe.code.editor.screen.CodeEditorScreen(component = plainTextCodeEditorComponent)
        }
    }

    class FileViewer(
        val fileViewerComponent: com.wanbaohe.fileviewer.component.FileViewerComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            com.wanbaohe.fileviewer.screen.FileViewerScreen(component = fileViewerComponent)
        }
    }

    class MediaPlayer(
        val mediaPlayerComponent: com.wanbaohe.media.component.MediaPlayerComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            com.wanbaohe.media.screen.MediaPlayerScreen(component = mediaPlayerComponent)
        }
    }

    class VideoTools(
        val videoToolsComponent: com.wanbaohe.videotools.component.VideoToolsComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            com.wanbaohe.videotools.ui.VideoToolsScreen(component = videoToolsComponent)
        }
    }

    class VoiceStudio(
        val voiceStudioComponent: com.wanbaohe.voicestudio.component.VoiceStudioComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            com.wanbaohe.voicestudio.ui.VoiceStudioScreen(component = voiceStudioComponent)
        }
    }

    class Piano(
        val pianoComponent: com.wanbaohe.piano.component.PianoComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            com.wanbaohe.piano.ui.PianoScreen(component = pianoComponent)
        }
    }

    class TextStudio(
        val textStudioComponent: com.wanbaohe.textstudio.component.TextStudioComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            com.wanbaohe.textstudio.ui.TextStudioScreen(component = textStudioComponent)
        }
    }

    class EditPromptItem(
        val editPromptComponent: EditPromptComponent,
        val appComponent: AppComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            EditPromptScreen(
                editPromptComponent = editPromptComponent,
                appComponent = appComponent
            )
        }
    }

    class SettingsRouter(
        private val component: SettingRouterComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            SettingRouterScreen(component = component)
        }
    }

    class Survive30s(
        val component: Survive30sComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            Survive30sScreen(component = component)
        }
    }

    class Pinball(
        val component: PinballComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            PinballScreen(component = component)
        }
    }

    class Snake(
        val component: SnakeComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            SnakeScreen(component = component)
        }
    }

    class WebBrowser(
        val component: BrowserComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            BrowserScreen(
                component = component,
                onGoBack = component.onGoBack
            )
        }
    }

    class TokenUsage(
        val component: TokenUsageComponent
    ) : NavigationChild {
        @Composable
        override fun Content() {
            TokenUsageScreen(component = component)
        }
    }

    class AIStreamAnswer(
        private val appComponent: AppComponent,
        private val component: com.shifenmiao.ai.component.AIStreamAnswerComponent,
    ) : NavigationChild {
        @Composable
        override fun Content() {
            com.shifenmiao.ai.screen.AIStreamAnswerScreen(
                appComponent = appComponent,
                component = component,
            )
        }
    }
}
