/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2025 T8RIN (Malik Mukhametzyanov)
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

package com.wanbaohe.core.ui.utils.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Person4
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Transform
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.net.toUri
import com.shifenmiao.core.constants.UrlConstants.DEEP_LINKS_PREFIX
import com.shifenmiao.model.DataItem
import com.shifenmiao.model.ScreenParams
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.model.webview.WebViewParams
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.ChatPlus
import com.t8rin.imagetoolbox.core.resources.icons.ImageToText
import com.t8rin.imagetoolbox.core.resources.icons.MiniEditLarge
import com.t8rin.imagetoolbox.core.resources.icons.RobotHappy
import com.t8rin.imagetoolbox.core.resources.icons.Toolbox
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAgent
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCloudUpload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAltitude
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGraphicEq
import com.t8rin.imagetoolbox.core.resources.icons.line.LineApp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAsciiArt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAudioCoverExtractor
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBase64Tools
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBlessingWall
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMysteryBox
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBlog
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBook
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookkeeping
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDrawerCabinet
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraWatermark
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSelfieLight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChecksumTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCipher
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCloudStorage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCodeEditor
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCollageMaker
import com.t8rin.imagetoolbox.core.resources.icons.line.LineColorTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompass
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCrop
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDataObject
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeadPixelTest
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDecisionWheel
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteExif
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDemo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScience
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDiceRoller
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFunctions
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDocumentScanner
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDoorFront
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDraw
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEditExif
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileBrowser
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileTransfer
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFilters
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFont
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFormatConversion
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGame2048
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGifTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGradientMaker
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHealing
import com.t8rin.imagetoolbox.core.resources.icons.line.LineIdPhoto
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImageCutting
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImagePreview
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImageSplitting
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImageStacking
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImageStitch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImageViewer
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLifetime
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLimitsResize
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLoadNetImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLoanCalculator
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkdownEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkupLayers
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTextCard
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarquee
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMeasurement
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMinesweeper
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMovie
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMusicNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGrid4x4
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNoiseGeneration
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOcrDocument
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTravelExplore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOnline
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePaletteTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePasswordVault
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShieldKey
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShoppingCart
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePdfTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhone
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePickColor
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePoem
import com.t8rin.imagetoolbox.core.resources.icons.line.LineProfile
import com.t8rin.imagetoolbox.core.resources.icons.line.LineResizeConvert
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScanQrCode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSchedule
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSingleEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSlideshow
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRobot
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSpeedTest
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStorage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSurvive30s
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePinball
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSnakeGame
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSvgMaker
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTeleprompter
import com.t8rin.imagetoolbox.core.resources.icons.line.LineManageSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUnitConverter
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWallpapersExport
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWatermarking
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWeightResize
import com.t8rin.imagetoolbox.core.resources.icons.line.LineXiangqi
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGomoku
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWeiqi
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZip
import com.t8rin.imagetoolbox.core.resources.icons.EditAlt
import com.t8rin.imagetoolbox.core.resources.icons.Language
import com.t8rin.imagetoolbox.core.resources.icons.Lightbulb
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiDuelChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQuickTiles
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScan
import com.wanbaohe.core.ui.utils.navigation.Screen.AIGCImage
import com.wanbaohe.core.ui.utils.navigation.Screen.AITabChatScreen
import com.wanbaohe.core.ui.utils.navigation.Screen.AboutAIModel
import com.wanbaohe.core.ui.utils.navigation.Screen.AboutUs
import com.wanbaohe.core.ui.utils.navigation.Screen.AgentDetail
import com.wanbaohe.core.ui.utils.navigation.Screen.AgentScreen
import com.wanbaohe.core.ui.utils.navigation.Screen.AiChatScreen
import com.wanbaohe.core.ui.utils.navigation.Screen.App
import com.wanbaohe.core.ui.utils.navigation.Screen.AsciiArt
import com.wanbaohe.core.ui.utils.navigation.Screen.AudioCoverExtractor
import com.wanbaohe.core.ui.utils.navigation.Screen.Base64Tools
import com.wanbaohe.core.ui.utils.navigation.Screen.BuyCoffee
import com.wanbaohe.core.ui.utils.navigation.Screen.Calendar
import com.wanbaohe.core.ui.utils.navigation.Screen.CalendarShare
import com.wanbaohe.core.ui.utils.navigation.Screen.ChecksumTools
import com.wanbaohe.core.ui.utils.navigation.Screen.Cipher
import com.wanbaohe.core.ui.utils.navigation.Screen.CollageMaker
import com.wanbaohe.core.ui.utils.navigation.Screen.ColorTools
import com.wanbaohe.core.ui.utils.navigation.Screen.Compare
import com.wanbaohe.core.ui.utils.navigation.Screen.Crop
import com.wanbaohe.core.ui.utils.navigation.Screen.DeleteExif
import com.wanbaohe.core.ui.utils.navigation.Screen.Demo
import com.wanbaohe.core.ui.utils.navigation.Screen.DocumentScanner
import com.wanbaohe.core.ui.utils.navigation.Screen.Draw
import com.wanbaohe.core.ui.utils.navigation.Screen.EasterEgg
import com.wanbaohe.core.ui.utils.navigation.Screen.EditExif
import com.wanbaohe.core.ui.utils.navigation.Screen.Feedback
import com.wanbaohe.core.ui.utils.navigation.Screen.Filter
import com.wanbaohe.core.ui.utils.navigation.Screen.FormatConversion
import com.wanbaohe.core.ui.utils.navigation.Screen.FullScreenSubtitles
import com.wanbaohe.core.ui.utils.navigation.Screen.GifTools
import com.wanbaohe.core.ui.utils.navigation.Screen.GradientMaker
import com.wanbaohe.core.ui.utils.navigation.Screen.ImageCutter
import com.wanbaohe.core.ui.utils.navigation.Screen.ImagePreview
import com.wanbaohe.core.ui.utils.navigation.Screen.ImageSplitting
import com.wanbaohe.core.ui.utils.navigation.Screen.ImageStacking
import com.wanbaohe.core.ui.utils.navigation.Screen.ImageStitching
import com.wanbaohe.core.ui.utils.navigation.Screen.LibrariesInfo
import com.wanbaohe.core.ui.utils.navigation.Screen.LibraryDetails
import com.wanbaohe.core.ui.utils.navigation.Screen.LimitResize
import com.wanbaohe.core.ui.utils.navigation.Screen.LoadNetImage
import com.wanbaohe.core.ui.utils.navigation.Screen.Login
import com.wanbaohe.core.ui.utils.navigation.Screen.Main
import com.wanbaohe.core.ui.utils.navigation.Screen.MarkupLayers
import com.wanbaohe.core.ui.utils.navigation.Screen.Marquee
import com.wanbaohe.core.ui.utils.navigation.Screen.MeshGradients
import com.wanbaohe.core.ui.utils.navigation.Screen.MiniProgram
import com.wanbaohe.core.ui.utils.navigation.Screen.NewApp
import com.wanbaohe.core.ui.utils.navigation.Screen.NoiseGeneration
import com.wanbaohe.core.ui.utils.navigation.Screen.Online
import com.wanbaohe.core.ui.utils.navigation.Screen.PaletteTools
import com.wanbaohe.core.ui.utils.navigation.Screen.PdfTools
import com.wanbaohe.core.ui.utils.navigation.Screen.PickColorFromImage
import com.wanbaohe.core.ui.utils.navigation.Screen.Profile
import com.wanbaohe.core.ui.utils.navigation.Screen.RecognizeText
import com.wanbaohe.core.ui.utils.navigation.Screen.Registration
import com.wanbaohe.core.ui.utils.navigation.Screen.ResizeAndConvert
import com.wanbaohe.core.ui.utils.navigation.Screen.ScanCode
import com.wanbaohe.core.ui.utils.navigation.Screen.ScanQrCode
import com.wanbaohe.core.ui.utils.navigation.Screen.Search
import com.wanbaohe.core.ui.utils.navigation.Screen.Settings
import com.wanbaohe.core.ui.utils.navigation.Screen.SingleEdit
import com.wanbaohe.core.ui.utils.navigation.Screen.SvgMaker
import com.wanbaohe.core.ui.utils.navigation.Screen.TextCard
import com.wanbaohe.core.ui.utils.navigation.Screen.LocalPersonalProfile
import com.wanbaohe.core.ui.utils.navigation.Screen.UserInfo
import com.wanbaohe.core.ui.utils.navigation.Screen.WallpapersExport
import com.wanbaohe.core.ui.utils.navigation.Screen.Watermarking
import com.wanbaohe.core.ui.utils.navigation.Screen.WebView
import com.wanbaohe.core.ui.utils.navigation.Screen.WeightResize
import com.wanbaohe.core.ui.utils.navigation.Screen.Zip
import com.wanbaohe.core.ui.utils.navigation.Screen.ZipBrowser
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import android.net.Uri as AndroidUri
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.TaijiBagua
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInsights
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCoffee
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGpsNotFixed
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGroup
import com.t8rin.imagetoolbox.core.resources.icons.line.LineModelTraining
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWorkspacePremium

internal fun Screen.isBetaFeature(): Boolean = when (this) {
    else -> false
}

internal fun Screen.simpleName(): String = when (this) {
    is Cipher -> "Cipher"
    is Compare -> "Compare"
    is Crop -> "Crop"
    is DeleteExif -> "Delete_Exif"
    is Draw -> "Draw"
    is EasterEgg -> "Easter_Egg"
    is Filter -> "Filter"
    is PaletteTools -> "PaletteTools"
    is GifTools -> "GIF_Tools"
    is GradientMaker -> "Gradient_Maker"
    is ImagePreview -> "Image_Preview"
    is ImageStitching -> "Image_Stitching"
    is LimitResize -> "Limit_Resize"
    is LoadNetImage -> "Load_Net_Image"
    is PdfTools -> "PDF_Tools"
    is PickColorFromImage -> "Pick_Color_From_Image"
    is ResizeAndConvert -> "Resize_And_Convert"
    is WeightResize -> "Resize_By_Bytes"
    is Settings -> "Settings"
    is SingleEdit -> "Single_Edit"
    is Watermarking -> "Watermarking"
    is Zip -> "Zip"
    is ZipBrowser -> "ZipBrowser"
    is App -> "App"
    is NewApp -> "NewApp"
    is Calendar -> "App"
    is CalendarShare -> "CalendarShare"
    is Feedback -> "Feedback"
    is Marquee -> "Marquee"
    is Online -> "Online"
    is Profile -> "Profile"
    is WebView -> "WebView"
    is Login -> "Login"
    is Registration -> "Registration"
    is SvgMaker -> "Svg"
    is FormatConversion -> "Convert"
    is FullScreenSubtitles -> "FullScreenSubtitles"
    is MiniProgram -> "MiniProgram"
    is BuyCoffee -> "BuyCoffee"
    is UserInfo -> "UserInfo"
    is LocalPersonalProfile -> "LocalPersonalProfile"
    is Demo -> "DemoScreen"
    is DocumentScanner -> "Document_Scanner"
    is ScanCode -> "Scan_Code"
    is ScanQrCode -> "QR_Code"
    is ImageStacking -> "Image_Stacking"
    is ImageSplitting -> "Image_Splitting"
    is ColorTools -> "Color_Tools"
    is NoiseGeneration -> "Noise_Generation"
    is CollageMaker -> "Collage_Maker"
    is LibrariesInfo -> "Libraries_Info"
    is MarkupLayers -> "Markup_Layers"
    is TextCard -> "Text_Card"
    is Base64Tools -> "Base64_Tools"
    is ChecksumTools -> "Checksum_Tools"
    is MeshGradients -> "Mesh_Gradients"
    is EditExif -> "Edit_EXIF"
    is ImageCutter -> "Image_Cutting"
    is AudioCoverExtractor -> "Audio_Cover_Extractor"
    is LibraryDetails -> "Library_Details"
    is WallpapersExport -> "Wallpapers_Export"
    is AsciiArt -> "Ascii_Art"
    is AiChatScreen -> "AiChatScreen"
    is Screen.AIDuelChatScreen -> "AIDuelChatScreen"
    is AboutUs -> "AboutUs"
    is AgentScreen -> "Agent"
    is AgentDetail -> "AgentDetail"
    is AboutAIModel -> "AboutAIModel"
    is AIGCImage -> "AIGCImage"
    is Search -> "Search"
    is Screen.EditPrompt -> "EditPrompt"
    is Screen.CreateFeedback -> "CreateFeedback"
    is Screen.BlogDetail -> "BlogDetail"
    is Screen.FileExplorer -> "FileExplorer"
    is AITabChatScreen -> "AIChatContent"
    is Screen.NoteItem -> "NoteItem"
    is Screen.DecisionWheelScreen -> "DecisionWheelScreen"
    is Screen.FileTransfer -> "FileTransfer"
    is Screen.FileBrowser -> "FileBrowser"
    is Screen.MarkTodoRouter -> "MarkTodoRouter"
    is Screen.Schedule -> "Schedule"
    is Screen.CameraWatermark -> "CameraWatermark"
    is Screen.SelfieLight -> "SelfieLight"
    is Screen.LifeTime -> "LifeTime"
    is Screen.IdPhoto -> "IdPhoto"
    is Screen.ImageViewer -> "ImageViewer"
    is Screen.MarkdownEditor -> "MarkdownEditor"
    is Screen.CreateNote -> "CreateNote"
    is Screen.CreateHtml -> "CreateHtml"
    is Screen.EditPromptItem -> "EditPromptItem"
    is Screen.OcrDocument -> "OcrDocument"
    is Screen.OnDeviceOcr -> "OnDeviceOcr"
    is Screen.Translator -> "Translator"
    is Screen.DocConvertDocument -> "DocConvertDocument"
    is Screen.Altitude -> "Altitude"
    is Screen.NoiseMeter -> "NoiseMeter"
    is Screen.SpeedTest -> "SpeedTest"
    is Screen.UnitConverter -> "UnitConverter"
    is Screen.Compass -> "Compass"
    is Screen.DeviceStatus -> "DeviceStatus"
    is Screen.AppManager -> "AppManager"
    is Screen.DeadPixelTest -> "DeadPixelTest"
    is Screen.Bookkeeping -> "Bookkeeping"
    is Screen.HouseholdItems -> "HouseholdItems"
    is Screen.Period -> "Period"
    is Screen.HabitTracker -> "HabitTracker"
    is Screen.PeriodicTable -> "PeriodicTable"
    is Screen.DiceRoller -> "DiceRoller"
    is Screen.MathVisualizer -> "MathVisualizer"
    is Screen.Constellation -> "Constellation"
    is Screen.ChineseZodiac -> "ChineseZodiac"
    is Screen.IChingDivination -> "IChingDivination"
    is Screen.IChingHistory -> "IChingHistory"
    is Screen.Teleprompter -> "Teleprompter"
    is Screen.AiDetect -> "AiDetect"
    is Screen.RecordCenter -> "RecordCenter"
    is Screen.AdWatch -> "AdWatch"
    is Screen.ProductRanking -> "ProductRanking"
    is Screen.FileViewer -> "FileViewer"
    // 媒体播放模块：onebox://screen/VideoPlayer、/AudioPlayer 与 App Link /link/screen/<名字>
    is Screen.VideoPlayer -> "VideoPlayer"
    is Screen.AudioPlayer -> "AudioPlayer"
    is Screen.VideoTools -> "VideoTools"
    is Screen.VoiceStudio -> "VoiceStudio"
    is Screen.Piano -> "Piano"
    is Screen.TextStudio -> "TextStudio"
    is Screen.CreateAIAgent -> "CreateAIAgent"
    is Screen.CreateAIChatPrompt -> "CreateAIChatPrompt"
    is Screen.Minesweeper -> "Minesweeper"
    is Screen.Sudoku -> "Sudoku"
    is Screen.Survive30s -> "Survive30s"
    is Screen.Pinball -> "Pinball"
    is Screen.Snake -> "Snake"
    is Screen.DisplaySettings -> "DisplaySettings"
    is Screen.FontSettings -> "FontSettings"
    is Screen.StartEntrySettings -> "StartEntrySettings"
    is Screen.ThemeSettings -> "ThemeSettings"
    is Screen.AIFeatureSettings -> "AIFeatureSettings"
    is Screen.LocalModelManagement -> "LocalModelManagement"
    is Screen.AuthCodeSettings -> "AuthCodeSettings"
    is Screen.AISettings -> "AISettings"
    is Screen.SystemPromptManagement -> "SystemPromptManagement"
    is Screen.MemoryManagement -> "MemoryManagement"
    is Screen.SkillManagement -> "SkillManagement"
    is Screen.SkillDetail -> "SkillDetail"
    is Screen.OpenFilePicker -> "OpenFilePicker"
    is Screen.TokenUsage -> "TokenUsage"
    is Screen.VipLevel -> "VipLevel"
    is Screen.PasswordVault -> "PasswordVault"
    is Screen.Authenticator2FA -> "Authenticator2FA"
    is Screen.A2UI -> "A2UI"
    is Screen.BlessingWall -> "BlessingWall"
    is Screen.BlessingWallRecord -> "BlessingWallRecord"
    is Screen.MysteryBox -> "MysteryBox"
    is Screen.Poem -> "Poem"
    is Screen.PoemSearch -> "PoemSearch"
    is Screen.DailyWhisper -> "DailyWhisper"
    is Screen.ClearSpace -> "ClearSpace"
    is Screen.WebBrowser -> "WebBrowser"
    is Screen.BrowserTab -> "BrowserTab"
    is Screen.Favorites -> "Favorites"
    is Screen.RecentActivity -> "RecentActivity"
    is Screen.CloudStorage -> "CloudStorage"
    is Screen.XiangqiRouter -> "XiangqiRouter"
    is Screen.GomokuRouter -> "GomokuRouter"
    is Screen.WeiqiRouter -> "WeiqiRouter"
    is Screen.ChessRouter -> "ChessRouter"
    is Screen.BackupCenter -> "Backup_Center"
    Main -> ""
    else -> ""
}

internal fun Screen.icon(): ImageVector? = when (this) {
    is EasterEgg,
    is Main,
    is Settings,
    is LibrariesInfo,
    is MeshGradients,
    is LibraryDetails -> null

    is SingleEdit -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSingleEdit
    is Cipher -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCipher
    is Compare -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCompare
    is Crop -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCrop
    is DeleteExif -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDeleteExif
    is Draw -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDraw
    is Filter -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFilters
    is PaletteTools -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePaletteTools
    is GifTools -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGifTools
    is GradientMaker -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGradientMaker
    is ImagePreview -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImagePreview
    is ImageStitching -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImageStitch
    is LimitResize -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLimitsResize
    is LoadNetImage -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLoadNetImage
    is PdfTools -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePdfTools
    is PickColorFromImage -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePickColor
    is ResizeAndConvert -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineResizeConvert
    is WeightResize -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWeightResize
    is Watermarking -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWatermarking
    is Zip -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineZip
    is ZipBrowser -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineZip
    is SvgMaker -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSvgMaker
    is FormatConversion -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFormatConversion
    is DocumentScanner -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDocumentScanner
    is ScanCode -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineScan
    is ScanQrCode -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineScanQrCode
    is ImageStacking -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImageStacking
    is ImageSplitting -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImageSplitting
    is ColorTools -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineColorTools
    is NoiseGeneration -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNoiseGeneration
    is CollageMaker -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCollageMaker
    is MarkupLayers -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMarkupLayers
    is TextCard -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTextCard
    is Base64Tools -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBase64Tools
    is ChecksumTools -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChecksumTools
    is EditExif -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEditExif
    is ImageCutter -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImageCutting
    is AudioCoverExtractor -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAudioCoverExtractor
    is WallpapersExport -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWallpapersExport
    is AsciiArt -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAsciiArt
    is App -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineApp
    is NewApp -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineApp
    is Calendar -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCalendar
    is CalendarShare -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShare
    is Feedback -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBlog
    is Marquee -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMarquee
    is Online -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineOnline
    is Profile -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineProfile
    is WebView -> com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Language
    is MiniProgram -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineQuickTiles
    is BuyCoffee -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCoffee
    is UserInfo -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineProfile
    is LocalPersonalProfile -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineProfile
    is Demo -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDemo
    is AiChatScreen -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAiChat
    is Screen.AIDuelChatScreen -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAiDuelChat
    is AboutUs -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineInfo
    is AgentScreen -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.RobotHappy
    is AgentDetail -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.RobotHappy
    is AboutAIModel -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineModelTraining
    is AIGCImage -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAiImage
    is Search -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSearch
    is Screen.EditPrompt -> com.t8rin.imagetoolbox.core.resources.Icons.Rounded.EditAlt
    is Screen.CreateFeedback -> com.t8rin.imagetoolbox.core.resources.Icons.Rounded.EditAlt
    is Screen.BlogDetail -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBlog
    is Screen.FileExplorer -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFileBrowser
    is AITabChatScreen -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAiChat
    is Screen.NoteItem -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMarkdownEdit
    is Screen.DecisionWheelScreen -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDecisionWheel
    is Screen.FileTransfer -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFileTransfer
    is Screen.FileBrowser -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFileBrowser
    is Screen.MarkTodoRouter -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSchedule
    is Screen.Schedule -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSchedule
    is Screen.CameraWatermark -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCameraWatermark
    is Screen.SelfieLight -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSelfieLight
    is Screen.LifeTime -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLifetime
    is Screen.IdPhoto -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineIdPhoto
    is Screen.ImageViewer -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImageViewer
    is Screen.MarkdownEditor -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMarkdownEdit
    is Screen.CreateNote -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBlog
    is Screen.CreateHtml -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCodeEditor
    is Screen.EditPromptItem -> com.t8rin.imagetoolbox.core.resources.Icons.Rounded.EditAlt
    is Screen.OcrDocument -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineOcrDocument
    is Screen.OnDeviceOcr -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ImageToText
    is Screen.Translator -> com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Language
    is Screen.DocConvertDocument -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFormatConversion
    is Screen.Bookkeeping -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBookkeeping
    is Screen.HouseholdItems -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDrawerCabinet
    is Screen.Period -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFavorite
    is Screen.HabitTracker -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCheckCircleOutline
    is Screen.Teleprompter -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTeleprompter
    is Screen.AiDetect -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineManageSearch
    is Screen.RecordCenter -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHealing
    is Screen.AdWatch -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSlideshow
    is Screen.ProductRanking -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShoppingCart
    is Screen.CreateAIAgent -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAgent
    is Screen.CreateAIChatPrompt -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ChatPlus
    is Screen.TokenUsage -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineInsights
    is Screen.VipLevel -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWorkspacePremium
    is Screen.AIHistoryCenter -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory
    is Screen.Altitude -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAltitude
    is Screen.NoiseMeter -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGraphicEq
    is Screen.SpeedTest -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSpeedTest
    is Screen.UnitConverter -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineUnitConverter
    is Screen.LoanCalculator -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLoanCalculator
    is Screen.PeriodicTable -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineScience
    is Screen.DiceRoller -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDiceRoller
    is Screen.MathVisualizer -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFunctions
    is Screen.Constellation -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStar
    is Screen.ChineseZodiac -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCompass
    is Screen.IChingDivination -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.TaijiBagua
    is Screen.IChingHistory -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory
    is Screen.Game2048 -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGame2048
    is Screen.XiangqiRouter -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineXiangqi
    is Screen.GomokuRouter -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGomoku
    is Screen.WeiqiRouter -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWeiqi
    is Screen.ChessRouter -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChess
    is Screen.Survive30s -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSurvive30s
    is Screen.Pinball -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePinball
    is Screen.Snake -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSnakeGame
    is Screen.WebBrowser -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTravelExplore
    is Screen.BrowserTab -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTravelExplore
    is Screen.Favorites -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFavorite
    is Screen.RecentActivity -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory
    is Screen.CodeEditor -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCodeEditor
    is Screen.AIFeatureSettings -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.RobotHappy
    is Screen.LocalModelManagement -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStorage
    is Screen.ThemeSettings -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineColorTools
    is Screen.FontSettings -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFont
    is Screen.StartEntrySettings -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDoorFront
    is Screen.AuthCodeSettings -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLock
    is Screen.CloudStorage -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCloudStorage
    is Screen.Compass -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCompass
    is Screen.DeviceStatus -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePhone
    is Screen.AppManager -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineApp
    is Screen.DeadPixelTest -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDeadPixelTest
    is Screen.Minesweeper -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMinesweeper
    is Screen.Sudoku -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGrid4x4
    is Screen.Community -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGroup
    is Screen.MeasurementTools -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMeasurement
    is Screen.Prompt -> com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Lightbulb
    is Screen.DataSync -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFileTransfer
    is Screen.PasswordVault -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePasswordVault
    is Screen.Authenticator2FA -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShieldKey
    is Screen.A2UI -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMagic
    is Screen.BlessingWall -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBlessingWall
    is Screen.BlessingWallRecord -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBlessingWall
    is Screen.MysteryBox -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMysteryBox
    is Screen.Poem -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePoem
    is Screen.PoemSearch -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBook
    is Screen.DailyWhisper -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMagic
    is Screen.ClearSpace -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStorage
    is Screen.BackupCenter -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCloudUpload
    is Screen.FileViewer -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFileOpen
    is Screen.VideoPlayer -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMovie
    is Screen.AudioPlayer -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMusicNote
    is Screen.VideoTools -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMovie
    is Screen.VoiceStudio -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGraphicEq
    is Screen.Piano -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMusicNote
    is Screen.TextStudio -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDataObject
    else -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGpsNotFixed
}

internal fun Screen.twoToneIcon(): ImageVector? = when (this) {
    is EasterEgg,
    is Main,
    is Settings,
    is LibrariesInfo,
    is MeshGradients,
    is LibraryDetails -> null

    is RecognizeText -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ImageToText
    else -> icon()
}

/**
 * 按模块标识(Screen simpleName,不区分大小写)取模块同款图标。
 *
 * 供远程下发的"文案 + 模块"类配置(如 AI 助手欢迎页快捷指令 chatQuickStartItems)
 * 按模块挂图标;模块标识查不到对应 Screen、或该 Screen 无图标时返回 null,
 * 由调用方回退到默认图标。
 */
fun screenIconByModule(module: String?): ImageVector? {
    if (module.isNullOrBlank()) return null
    val screen = Screen.entries.firstOrNull { it.simpleName().equals(module, ignoreCase = true) }
        ?: when (module.lowercase(Locale.ROOT)) {
            "themesettings" -> Screen.ThemeSettings
            "search" -> Search()
            else -> null
        }
    return screen?.icon()
}

internal object UriSerializer : KSerializer<AndroidUri> {
    override val descriptor = PrimitiveSerialDescriptor("Uri", PrimitiveKind.STRING)

    override fun deserialize(
        decoder: Decoder
    ): AndroidUri = decoder.decodeString().toUri()

    override fun serialize(
        encoder: Encoder,
        value: AndroidUri
    ) = encoder.encodeString(value.toString())
}

internal typealias Uri = @Serializable(UriSerializer::class) AndroidUri

internal interface ScreenConstants {

    fun valueOf(screenUrl: String?): Screen

    val typedEntries: List<ScreenGroup>

    val entries: List<Screen>

    fun findById(id: Int): Screen?

    /**
     * app screen tab menu
     */
    val tabEntries: List<Screen>

    val FEATURES_COUNT: Int
}

internal object ScreenConstantsImpl : ScreenConstants {

    /**
     * Default portrait top-level tab menu.
     */
    override val tabEntries by lazy {
        listOf(
            NewApp(), AITabChatScreen(), Screen.BrowserTab, Profile()
        )
    }

    override fun valueOf(screenUrl: String?): Screen {
        if (screenUrl == null || !screenUrl.startsWith(DEEP_LINKS_PREFIX)) {
            return NewApp()
        }
        try {
            // Decode the URL first
            val decodedUrl = Uri.decode(screenUrl)
            // Check if the decoded URL starts with the screen prefix
            if (!decodedUrl.startsWith(DEEP_LINKS_PREFIX)) {
                return NewApp()
            }
            // Extract the path (screen name) after the prefix, skipping the optional host segment.
            // onebox://screen/Filter -> Filter；onebox://Filter 也兼容
            val path = decodedUrl
                .substringAfter(DEEP_LINKS_PREFIX)
                .substringBefore("?")
                .substringAfter('/')
                .trim()
            // Extract query parameters if they exist
            val queryParams = if (decodedUrl.contains("?")) {
                val queryString = decodedUrl.substringAfter("?")
                queryString.split("&").associate {
                    val parts = it.split("=", limit = 2)
                    if (parts.size == 2) {
                        parts[0] to parts[1]
                    } else {
                        parts[0] to ""
                    }
                }
            } else {
                emptyMap()
            }
            // Convert query parameters to ScreenParams
            val title = URLDecoder.decode(queryParams["title"] ?: "", StandardCharsets.UTF_8.toString())
            val description = URLDecoder.decode(queryParams["description"] ?: "", StandardCharsets.UTF_8.toString())
            val screenUrl = queryParams["url"]?.let {
                URLDecoder.decode(it, StandardCharsets.UTF_8.toString())
            }
            val screenParams = ScreenParams(
                id = queryParams["id"]?.toIntOrNull() ?: queryParams["ida"]?.toIntOrNull() ?: -1,
                title = title,
                description = description,
                url = screenUrl?.takeIf { it.isNotBlank() },
                isScreen = queryParams["isScreen"]?.toIntOrNull() == 1,
                blogType = (queryParams["blogType"] ?: queryParams["blog_type"])?.toIntOrNull(),
                documentId = queryParams["documentId"] ?: queryParams["document_id"],
            )
            when (path) {
                // 色彩工具带 tab / palette_id / color 参数直达
                "ColorTools", "colortools", "color_tools" -> {
                    val paletteId = queryParams["palette_id"]?.trim()?.takeIf { it.isNotEmpty() }
                    val colorHex = queryParams["color"]?.trim()?.takeIf { it.isNotEmpty() }
                    val tabParam = queryParams["tab"]?.trim()?.takeIf { it.isNotEmpty() }
                    return ColorTools(
                        initialTab = when {
                            paletteId != null -> ColorTools.TAB_PALETTE
                            tabParam != null -> ColorTools.tabFromKey(tabParam)
                            colorHex != null -> ColorTools.TAB_INFO
                            else -> ColorTools.TAB_PALETTE
                        },
                        initialPaletteId = paletteId,
                        initialColor = colorHex
                    )
                }
                "BlogDetail" -> return Screen.BlogDetail(
                    screenParams = screenParams
                )
                // WebView / MiniProgram 必须有 url，裸路由打开空白页没有意义，回首页
                "MiniProgram" -> {
                    if (screenParams.url.isNullOrBlank()) return NewApp()
                    return MiniProgram(
                        dataItem = DataItem(
                            id = screenParams.id,
                            title = screenParams.title,
                            url = screenParams.url
                        )
                    )
                }
                "Crop" -> return Screen.Crop(
                    uri = screenParams.url?.takeIf { it.isNotBlank() }?.let(Uri::parse),
                )
                // 文件预览/打开落地页：带 url/uri 直达离线预览，不带时打开文件选择与最近记录落地页
                "FileViewer" -> return Screen.FileViewer(
                    uri = (screenParams.url ?: queryParams["uri"])?.takeIf { it.isNotBlank() }?.let(Uri::parse),
                )
                // 媒体播放页：通知栏/外部链接用 onebox://screen/VideoPlayer?url=<uri> 直接回到播放页；
                // 不带 url 时打开库页（Screen.VideoPlayer 本身允许 uri 为空）
                "VideoPlayer" -> return Screen.VideoPlayer(
                    uri = screenParams.url?.takeIf { it.isNotBlank() }?.let(Uri::parse),
                    autoPlay = queryParams["play"] != "0",
                )
                "AudioPlayer" -> return Screen.AudioPlayer(
                    uri = screenParams.url?.takeIf { it.isNotBlank() }?.let(Uri::parse),
                    autoPlay = queryParams["play"] != "0",
                )
                // 视频轻处理工作台：onebox://screen/VideoTools?uri=<uri>&tab=compress|trim|audio
                "VideoTools", "video_tools", "video-tools" -> return Screen.VideoTools(
                    uri = (screenParams.url ?: queryParams["uri"])?.takeIf { it.isNotBlank() }?.let(Uri::parse),
                    initialTab = queryParams["tab"]?.trim()?.takeIf { it.isNotEmpty() },
                )
                // 语音工坊：onebox://screen/VoiceStudio?tab=stt|tts&text=<text>&uri=<uri>
                "VoiceStudio", "voice_studio", "voice-studio" -> return Screen.VoiceStudio(
                    initialTab = queryParams["tab"]?.trim()?.takeIf { it.isNotEmpty() },
                    initialText = URLDecoder.decode(queryParams["text"] ?: queryParams["q"] ?: "", StandardCharsets.UTF_8.toString()),
                    initialUri = (screenParams.url ?: queryParams["uri"])?.takeIf { it.isNotBlank() }?.let(Uri::parse),
                )
                // 电子琴：onebox://screen/Piano
                "Piano", "piano", "keyboard" -> return Screen.Piano
                // 奇匣盲盒：onebox://screen/mystery_box
                "MysteryBox", "mystery_box", "mystery-box" -> return Screen.MysteryBox
                // 开发者文本工坊：onebox://screen/TextStudio?tab=format|parse|regex|batch|diff&text=<text>
                // 直接用原始 screenUrl 解析 query，避免提前整串解码破坏 %26 或将 + 转为空格
                "TextStudio", "text_studio", "text-studio" -> {
                    val rawParsedUri = runCatching { AndroidUri.parse(screenUrl) }.getOrNull()
                    val tabParam = (rawParsedUri?.getQueryParameter("tab") ?: queryParams["tab"])
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                    val textParam = rawParsedUri?.getQueryParameter("text")
                        ?: rawParsedUri?.getQueryParameter("q")
                        ?: queryParams["text"]
                        ?: queryParams["q"]
                        ?: ""
                    return Screen.TextStudio(
                        initialTab = tabParam,
                        initialText = textParam,
                    )
                }
                // 压缩包浏览需要具体文件：onebox://screen/ZipBrowser?url=<zip uri>
                "ZipBrowser" -> {
                    val zipUri = screenParams.url?.takeIf { it.isNotBlank() }?.let(Uri::parse)
                        ?: return NewApp()
                    return Screen.ZipBrowser(uri = zipUri)
                }
                "WebView" -> {
                    if (screenParams.url.isNullOrBlank()) return NewApp()
                    return WebView(
                        webViewParams = WebViewParams(
                            title = screenParams.title,
                            url = screenParams.url
                        )
                    )
                }
                "Filter", "filter" -> return Filter()
                else -> {
                    return entries.find {
                        it.simpleName().equals(path, ignoreCase = true) ||
                            it.routeKey.equals(path, ignoreCase = true) ||
                            it.name.equals(path, ignoreCase = true)
                    } ?: NewApp()
                }
            }
        } catch (_: Exception) {
            // Return default screen in case of parsing error
            return NewApp()
        }

    }

    private class Catalog(val groups: List<ScreenGroup>) {
        val entries by lazy { groups.flatMap { it.entries }.sortedBy { it.id } }
        val byId by lazy {
            // 与旧的 entries.find 一致，重复 id 优先保留首项。
            buildMap<Int, Screen>(entries.size) {
                for (screen in this@Catalog.entries) putIfAbsent(screen.id, screen)
            }
        }
    }

    @Volatile
    private var cachedCatalog: Catalog? = null

    private fun catalog(): Catalog {
        cachedCatalog?.let { return it }
        return synchronized(this) {
            cachedCatalog?.let { return it }
            // Hilt 尚未就绪时只返回临时目录，后续仍需重试渠道条目。
            val extra = loadExtraScreenEntriesOrNull() ?: return Catalog(buildTypedEntries(emptyList()))
            Catalog(buildTypedEntries(extra)).also { cachedCatalog = it }
        }
    }

    override val typedEntries: List<ScreenGroup>
        get() = catalog().groups

    private fun buildTypedEntries(extraScreens: List<Screen>): List<ScreenGroup> = listOf(
            ScreenGroup(
                entries = listOf(
                    Screen.FileTransfer(),
                    Screen.DecisionWheelScreen(),
                    AITabChatScreen(),
                    AiChatScreen(),
                    ScanCode,
                    ScanQrCode(),
                    ColorTools(),
                    Marquee(),
                    PdfTools(),
                    DocumentScanner,
                    GifTools(),
                    Cipher(),
                    ChecksumTools(),
                    Zip(),
                    AsciiArt(),
                    Calendar(),
                    CalendarShare(),
                    Screen.CreateNote(),
                    Screen.CreateHtml(),
                    AudioCoverExtractor()
                ),
                title = R.string.edit,
                selectedIcon = com.t8rin.imagetoolbox.core.resources.Icons.Rounded.MiniEditLarge,
                baseIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.MiniEditLarge
            ),
            ScreenGroup(
                entries = listOf(
                    SingleEdit(),
                    ResizeAndConvert(),
                    FormatConversion(),
                    Crop(),
                    ImageCutter(),
                    WeightResize(),
                    LimitResize(),
                    EditExif(),
                    DeleteExif(),
                ),
                title = R.string.edit,
                selectedIcon = com.t8rin.imagetoolbox.core.resources.Icons.Rounded.MiniEditLarge,
                baseIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.MiniEditLarge
            ),
            ScreenGroup(
                entries = listOf(
                    Draw(),
                    MarkupLayers(),
                    TextCard(),
                    CollageMaker(),
                    ImageStitching(),
                    ImageStacking(),
                    ImageSplitting(),
                    Watermarking(),
                    GradientMaker(),
                    NoiseGeneration,
                    Screen.FileBrowser(),
                    Screen.CameraWatermark(),
                    Screen.SelfieLight,
                    Screen.IdPhoto()
                ),
                title = R.string.create,
                selectedIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMagic,
                baseIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMagic
            ),
            ScreenGroup(
                entries = (listOf(
                    PickColorFromImage(),
                    Compare(),
                    ImagePreview(),
                    WallpapersExport,
                    Base64Tools(),
                    SvgMaker(),
                    Screen.A2UI,
                    PaletteTools(),
                    LoadNetImage(),
                    Screen.MarkTodoRouter(),
                    Screen.Schedule(),
                    Screen.Bookkeeping(),
                    Screen.HouseholdItems(),
                    Screen.Period(),
                    Screen.RecordCenter(),
                    Screen.HabitTracker(),
                    Screen.LifeTime,
                    Screen.MarkdownEditor(),
                    Screen.OcrDocument(),
                    Screen.OnDeviceOcr(),
                    Screen.Translator(),
                    Screen.DocConvertDocument(),
                    Screen.AIDuelChatScreen(),
                    Screen.Teleprompter(),
                    Screen.AiDetect(),
                    AIGCImage(),
                    Screen.AIHistoryCenter(),
                    Screen.Altitude,
                    Screen.NoiseMeter,
                    Screen.SpeedTest,
                    Screen.UnitConverter(),
                    Screen.LoanCalculator,
                    Screen.PeriodicTable,
                    Screen.DiceRoller,
                    Screen.MathVisualizer,
                    Screen.Constellation(),
                    Screen.ChineseZodiac(),
                    Screen.IChingDivination(),
                    Screen.Game2048,
                    Screen.Survive30s,
                    Screen.Pinball,
                    Screen.Snake,
                    Screen.WebBrowser(),
                    Screen.CodeEditor(),
                    Screen.CloudStorage(),
                    Screen.Compass,
                    Screen.DeviceStatus,
                    Screen.AppManager,
                    Screen.DeadPixelTest,
                    Screen.Minesweeper,
                    Screen.Sudoku,
                    Screen.Community,
                    Screen.MeasurementTools,
                    Screen.XiangqiRouter(),
                    Screen.GomokuRouter(),
                    Screen.WeiqiRouter(),
                    Screen.ChessRouter(),
                    Screen.PasswordVault(),
                    Screen.Authenticator2FA,
                    Screen.BlessingWall(),
                    Screen.MysteryBox,
                    Screen.Poem(),
                    Screen.DailyWhisper,
                    Screen.AdWatch,
                    Screen.ProductRanking,
                    Screen.ClearSpace,
                    Screen.FileViewer(),
                    // 媒体播放：必须进 entries，否则 CMS 条目按 miniProgramId 反查 Screen 会落空
                    Screen.VideoPlayer(),
                    Screen.AudioPlayer(),
                    Screen.VideoTools(),
                    Screen.VoiceStudio(),
                    Screen.Piano,
                    Screen.TextStudio(),
                ) + extraScreens).filterNot {
                    it is Screen.ProductRanking && FlavorType.fromName().isOverseas
                },
                title = R.string.tools,
                selectedIcon = com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Toolbox,
                baseIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Toolbox
            )
        )

    override val entries: List<Screen>
        get() = catalog().entries

    override fun findById(id: Int): Screen? = catalog().byId[id]

    override val FEATURES_COUNT: Int
        get() = 88 + (loadExtraScreenEntriesOrNull()?.size ?: 0)
}
