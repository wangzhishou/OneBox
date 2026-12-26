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

package com.wanbaohe.base.ui.icon

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.vector.ImageVector
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.wanbaohe.base.ui.icon.IconRegistry.appIcons
import com.wanbaohe.base.ui.icon.IconRegistry.materialIcons
import com.wanbaohe.base.ui.icon.IconRegistry.resolve
import com.shifenmiao.core.icons.Box
import com.shifenmiao.core.icons.QQ
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.ArrowBack
import com.t8rin.imagetoolbox.core.resources.icons.ChatPlus
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.CheckCircle
import com.t8rin.imagetoolbox.core.resources.icons.Close
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.EditAlt
import com.t8rin.imagetoolbox.core.resources.icons.Github
import com.t8rin.imagetoolbox.core.resources.icons.ImageText
import com.t8rin.imagetoolbox.core.resources.icons.Language
import com.t8rin.imagetoolbox.core.resources.icons.Lightbulb
import com.t8rin.imagetoolbox.core.resources.icons.OpenInNew
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.RobotHappy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAgent
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiDuelChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAltitude
import com.t8rin.imagetoolbox.core.resources.icons.line.LineApp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAsciiArt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAudioCoverExtractor
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBase64Tools
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBlessingWall
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMysteryBox
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBlog
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBook
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookkeeping
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraWatermark
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSelfieLight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChecksumTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCipher
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCloudStorage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCodeEditor
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCollageMaker
import com.t8rin.imagetoolbox.core.resources.icons.line.LineColorTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompass
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCrop
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeadPixelTest
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDecisionWheel
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteExif
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDemo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDiceRoller
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFunctions
import com.t8rin.imagetoolbox.core.resources.icons.TaijiBagua
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDocumentScanner
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDraw
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDrawer
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEditExif
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileBrowser
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileTransfer
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFilters
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFormatConversion
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGame2048
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGifTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGradientMaker
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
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
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkdownEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkupLayers
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTextCard
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarquee
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMeasurement
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMinesweeper
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNoiseGeneration
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOcrDocument
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOnline
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePaletteTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePasswordVault
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePdfTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhotoLibrary
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePickColor
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePoem
import com.t8rin.imagetoolbox.core.resources.icons.line.LineProfile
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQuickTiles
import com.t8rin.imagetoolbox.core.resources.icons.line.LineResizeConvert
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRobot
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScanQrCode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSchedule
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSingleEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSlideshow
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSpeedTest
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSurvive30s
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePinball
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSnakeGame
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSvgMaker
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTeleprompter
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUnitConverter
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUnlock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWallpapersExport
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWatermarking
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWeightResize
import com.t8rin.imagetoolbox.core.resources.icons.line.LineXiangqi
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGomoku
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWeiqi
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZip
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArrowDropDown
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookmark
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBuild
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDescription
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineError
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExtension
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLink
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTab
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineText
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTexture
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewList
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibilityOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWarning
import com.t8rin.imagetoolbox.core.resources.icons.SelectAll
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccessTime
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArrowForwardIos
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraswitch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCloudUpload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDateRange
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEmail
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFilterAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlag
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashAuto
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFormatPaint
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHelp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocationOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocBalcony
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocBathroom
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocHome
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocKitchen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocLivingRoom
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocMasterBedroom
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocSecondBedroom
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocStorageRoom
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocStudy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolderCustom
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBusiness
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDrawerCabinet
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMinus
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMovie
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMusicLibrary
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMusicNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSecurity
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSend
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShuffle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapHoriz
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapVert
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUpload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWifi
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomOut
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQrCode
import com.t8rin.imagetoolbox.core.resources.icons.BrokenImageAlt
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.FolderOpened
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccountBalance
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccountWallet
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArchive
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAttachFile
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBorderColor
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCloudDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCoffee
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContacts
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentCut
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDashboard
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEnergyLeaf
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGroup
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInbox
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLabel
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLogout
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMessage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineModelTraining
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhone
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePsychology
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRepeat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShield
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSkipNext
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSkipPrevious
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStop
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSync
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTimer
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTravelExplore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVerifiedUser
import com.t8rin.imagetoolbox.core.resources.icons.Block
import com.t8rin.imagetoolbox.core.resources.icons.Interface
import com.t8rin.imagetoolbox.core.resources.icons.Toolbox
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBadge
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFeatures
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAlarm
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArrowDropUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBluetooth
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBurstMode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCategory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContactPhone
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCreditCard
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDataObject
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDesignServices
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNotifications
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePermContactCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineReceipt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineReport
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestaurant
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSchool
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScreenshot
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShoppingCart
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSort
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStorage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStyle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineThumbDown
import com.t8rin.imagetoolbox.core.resources.icons.line.LineThumbUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineToken
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTransform
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTv
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUnfoldLess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUnfoldMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVerified
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVideoLibrary
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVideocam
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVideocamOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewCompact
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWifiOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWorkspaces
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBook
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDumbbell
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFruit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMeditation
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMoon
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePiggybank
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePill
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRunning
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSunrise
import com.t8rin.imagetoolbox.core.resources.icons.line.LineToothbrush
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWaterDrop
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWoman
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWriting
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
// ── 补齐 Line 图标库（未注册的图标，key 取去掉 Line 前缀名）──
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddToHome
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAir
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAlbum
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAnalytics
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAppShortcut
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAquarius
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAreaChart
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAries
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArrowCircleRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArrowDownward
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAspectRatio
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAssistant
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAtEmail
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAudioFile
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoAwesomeMosaic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoStories
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutumn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAvatarDefault
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBackspace
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBarChart
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBlender
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBlurLinear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBlurOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookmarkBorder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookmarkRemove
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBorderHorizontal
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBorderVertical
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBrush
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBugReport
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalculate
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendarAlert
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCallMade
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCancer
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCapricorn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCasino
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCatBaby
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCatBeauty
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCatBulky
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCatClothing
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCatMedicine
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCatSmallStuff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCelebration
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCenterFocusStrong
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChangeCircle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChangeHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChatBubble
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckBoxBlank
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCircle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClearCache
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCloudDone
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCold
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCommon
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompareArrows
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompress
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContact
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPasteGo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContrast
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCreateNewFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDarkMode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDashboardCustomize
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDatasetLinked
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteForever
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDensitySmall
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeselect
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDevices
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDiamond
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDisabledVisible
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDog
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDonate
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDoneAll
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDoneOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDoorBack
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDoorFront
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownloadForOffline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDrafts
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDragHandle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDragon
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDragonBoat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDrawerClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDrawerOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEmojiEvents
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEmojiFace
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEmojiFood
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEmojiNature
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEmojiObjects
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEmojiPeople
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEmojiSymbols
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEmojiTransportation
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEventAvailable
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEventRepeat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExitToApp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandLess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExposure
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExposurePlus1
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExtensionOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFace5
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFace6
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavoriteFilled
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFile
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileDownloadOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFilePresent
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFilterFrames
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFingerprint
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFirstPage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFitScreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlip
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolderOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFont
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFormatBold
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFormatClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFormatColorFill
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFormatItalic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFormatLineSpacing
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFormatStrikethrough
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFormatUnderlined
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFrontHand
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFrost
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFunctions
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGoat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGpsFixed
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGpsNotFixed
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGraphicEq
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGrid4x4
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGroupWork
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHealing
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHeat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHighQuality
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistoryEdu
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHoliday
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHorse
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHourglass
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImageSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImportExport
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInsights
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInvertColors
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKey
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboard
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowDown
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLabor
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLantern
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLastPage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLaunchEntry
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLeo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLibra
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLibrariesInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLibraryDetails
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLightMode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLineWeight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLinearScale
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLinkOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLiveHelp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocalCafe
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocalDrink
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocalPharmacy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocationOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLogin
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMan
import com.t8rin.imagetoolbox.core.resources.icons.line.LineManageSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMedal
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMediaPicker
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMemory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMerge
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMergeType
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMeshGradients
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMidAutumn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMonkey
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMotionPhotos
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNationalDay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNavigation
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNetworkCell
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNewLabel
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNewReleases
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNewYear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNoSignal
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNumbers
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOpenInBrowser
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOpenWith
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOutputDir
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOx
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePadding
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePassword
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePause
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePauseBars
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePdf
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePedalBike
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePercent
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePeriodAcne
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePeriodAppetite
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePeriodBackPain
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePeriodBreastTender
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePeriodCramps
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePeriodEdema
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePeriodFatigue
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePeriodHeadache
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePeriodInsomnia
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePeriodMoodSwings
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePeriodNausea
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePets
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhotoCameraBack
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhotoSizeLarge
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhotoSizeSmall
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePieChart
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePig
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePinEnd
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePisces
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePix
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlace
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePrint
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePublic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQq
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQrScanner
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQueryStats
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQuestionMark
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRabbit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRadioChecked
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRadioUnchecked
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRain
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRampLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRecordVoiceOver
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRectangle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRedo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRename
import com.t8rin.imagetoolbox.core.resources.icons.line.LineReorder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRepeatOne
import com.t8rin.imagetoolbox.core.resources.icons.line.LineReplay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineReply
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRooster
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRotate90
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRotateLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRotateRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRoundedCorner
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSagittarius
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSaveAs
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSavings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScan
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScience
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScorpio
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScreenRotation
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearchOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSendToMobile
import com.t8rin.imagetoolbox.core.resources.icons.line.LineServerModels
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettingsEthernet
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettingsSuggest
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShieldKey
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShieldOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShoppingCheckout
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShortText
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSms
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSnake
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSnow
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSportsBar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSportsEsports
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSpring
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSquareFoot
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStart
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStickerEmoji
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStickyNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStopCircle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStraighten
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStream
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSummer
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSunny
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwipeVertical
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwitchAccess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSyncAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSyncProblem
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTableChart
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTableRows
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTaurus
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTextRotation
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTextSnippet
import com.t8rin.imagetoolbox.core.resources.icons.line.LineThermostat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTiger
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTimelapse
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTimerEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineToday
import com.t8rin.imagetoolbox.core.resources.icons.line.LineToggle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTombSweeping
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTopic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTouchApp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTrendingDown
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTrendingUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUpcoming
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUploadFile
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVerticalAlignBottom
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVerticalAlignTop
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVibration
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVideogame
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewColumn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVirgo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisualAutomation
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWaves
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWechat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWifiError
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWinter
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWorkModels
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWorkspacePremium
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomOutMap

/**
 * 图标注册表
 *
 * 分两个 Map 注册图标：[appIcons]（应用自定义）和 [materialIcons]（Material 标准）。
 * 添加新图标只需放入对应 Map，分类自动生效，无需手动同步。
 *
 * lambda 工厂模式：Map 初始化仅分配 lambda 对象（~16 bytes/个），
 * ImageVector 仅在首次 [resolve] 时才被创建。
 */
object IconRegistry {

    // ── 应用自定义图标 ─────────────────────────────────────────
    private val appIcons: Map<String, () -> ImageVector> = mapOf(
        "QQ" to { QQ },
        "Box" to { Box },
        "SingleEdit" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSingleEdit },
        "FileViewer" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFileOpen },
        "Cipher" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCipher },
        "Compare" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCompare },
        "Crop" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCrop },
        "DeleteExif" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDeleteExif },
        "Draw" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDraw },
        "Filter" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFilters },
        "GeneratePalette" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePaletteTools },
        "GifTools" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGifTools },
        "GradientMaker" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGradientMaker },
        "ImagePreview" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImagePreview },
        "ImageStitching" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImageStitch },
        "LimitResize" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLimitsResize },
        "LoadNetImage" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLoadNetImage },
        "PdfTools" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePdfTools },
        "PickColorFromImage" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePickColor },
        "RecognizeText" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ImageText },
        "ResizeAndConvert" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineResizeConvert },
        "WeightResize" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWeightResize },
        "Watermarking" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWatermarking },
        "Zip" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineZip },
        "SvgMaker" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSvgMaker },
        "FormatConversion" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFormatConversion },
        "DocumentScanner" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDocumentScanner },
        "ScanQrCode" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineScanQrCode },
        "ImageStacking" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImageStacking },
        "ImageSplitting" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImageSplitting },
        "ColorTools" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineColorTools },
        "NoiseGeneration" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNoiseGeneration },
        "CollageMaker" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCollageMaker },
        "MarkupLayers" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMarkupLayers },
        "TextCard" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTextCard },
        "Base64Tools" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBase64Tools },
        "ChecksumTools" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChecksumTools },
        "EditExif" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEditExif },
        "ImageCutter" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImageCutting },
        "AudioCoverExtractor" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAudioCoverExtractor },
        "WallpapersExport" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWallpapersExport },
        "AsciiArt" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAsciiArt },
        "App" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineApp },
        "NewApp" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineApp },
        "Calendar" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCalendar },
        "Bookkeeping" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBookkeeping },
        "Feedback" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBlog },
        "Marquee" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMarquee },
        "Online" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineOnline },
        "Profile" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineProfile },
        "Webview" to { com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Language },
        "MiniProgram" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineQuickTiles },
        "BuyCoffee" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCoffee },
        "UserInfo" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineProfile },
        "Demo" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDemo },
        "AiChatScreen" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAiChat },
        "AIDuelChatScreen" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAiDuelChat },
        "AiDuelChat" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAiDuelChat },
        "AboutUs" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineInfo },
        "AgentScreen" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.RobotHappy },
        "AgentDetail" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.RobotHappy },
        "AboutAIModel" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineModelTraining },
        "AIGCImage" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAiImage },
        "Search" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSearch },
        "Prompt" to { com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Lightbulb },
        "EditPrompt" to { com.t8rin.imagetoolbox.core.resources.Icons.Rounded.EditAlt },
        "CreateFeedback" to { com.t8rin.imagetoolbox.core.resources.Icons.Rounded.EditAlt },
        "BlogDetail" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBlog },
        "FileExplorer" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFileBrowser },
        "AITabChatScreen" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAiChat },
        "CreateItem" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add },
        "NoteItem" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMarkdownEdit },
        "DecisionWheelScreen" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDecisionWheel },
        "FileTransfer" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFileTransfer },
        "Settings" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSettings },
        "FileBrowser" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFileBrowser },
        "CameraWatermark" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCameraWatermark },
        "SelfieLight" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSelfieLight },
        "LifeTime" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLifetime },
        "IdPhoto" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineIdPhoto },
        "MarkTodo" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSchedule },
        "ImageViewer" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImageViewer },
        "MarkdownEditor" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMarkdownEdit },
        "CreateNote" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBlog },
        "CreateHtml" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCodeEditor },
        "OcrDocument" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineOcrDocument },
        "DocConvertDocument" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFormatConversion },
        "AIHistoryCenter" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory },
        "Altitude" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAltitude },
        "NoiseMeter" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGraphicEq },
        "SpeedTest" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSpeedTest },
        "UnitConverter" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineUnitConverter },
        "LoanCalculator" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLoanCalculator },
        "DiceRoller" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDiceRoller },
        "MathVisualizer" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFunctions },
        "Constellation" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStar },
        "ChineseZodiac" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCompass },
        "IChingDivination" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.TaijiBagua },
        "Game2048" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGame2048 },
        "Survive30s" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSurvive30s },
        "Pinball" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePinball },
        "SnakeGame" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSnakeGame },
        "WebBrowser" to { com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Language },
        "CodeEditor" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCodeEditor },
        "CloudStorage" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCloudStorage },
        "Compass" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCompass },
        "DeviceStatus" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePhone },
        "AppManager" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineApp },
        "DeadPixelTest" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDeadPixelTest },
        "Minesweeper" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMinesweeper },
        "Community" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGroup },
        "MeasurementTools" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMeasurement },
        "DataSync" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFileTransfer },
        "Teleprompter" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTeleprompter },
        "XiangqiRouter" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineXiangqi },
        "GomokuRouter" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGomoku },
        "WeiqiRouter" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWeiqi },
        "ChessRouter" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChess },
        "LifeTime" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLifetime },
        "CreateAIAgent" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAgent },
        "CreateAIChatPrompt" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ChatPlus },
        "PasswordVault" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePasswordVault },
        "BlessingWall" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBlessingWall },
        "MysteryBox" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMysteryBox },
        "Poem" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePoem },
        // ── 经期记录 ──
        "Period" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWoman },
        // ── 广告看看看(ScreenUtils 里 Screen.AdWatch 用的就是 LineSlideshow)──
        "AdWatch" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSlideshow },
        // ── 习惯打卡定制图标(键与 HabitIcons 存库 iconKey 的 PascalCase 形式对应)──
        "Waterdrop" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWaterDrop },
        "Sunrise" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSunrise },
        "Running" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRunning },
        "Book" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBook },
        "Meditation" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMeditation },
        "Moon" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMoon },
        "Toothbrush" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineToothbrush },
        "Pill" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePill },
        "Fruit" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFruit },
        "Writing" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWriting },
        "Piggybank" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePiggybank },
        "Dumbbell" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDumbbell },
        // ── 家庭物品位置图标(键与 household_location.icon_key 对应)──
        "LocHome" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLocHome },
        "LocLivingRoom" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLocLivingRoom },
        "LocMasterBedroom" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLocMasterBedroom },
        "LocSecondBedroom" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLocSecondBedroom },
        "LocKitchen" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLocKitchen },
        "LocBathroom" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLocBathroom },
        "LocStudy" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLocStudy },
        "LocBalcony" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLocBalcony },
        "LocStorageRoom" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLocStorageRoom },
        "FolderCustom" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFolderCustom },
        "LocCompany" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBusiness },
        "LocDesk" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWorkspaces },
        "LocMeetingRoom" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGroup },
        "LocPantry" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCoffee },
        "LocLocker" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDrawerCabinet },
        // 引擎 iconName 与网址卡片共用。向量本来就在工程里,之前没登记,卡片会退回首字母。
        "Github" to { com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Github },
        "AutoAwesome" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMagic },
        "Language" to { com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Language },
        "Explore" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMoon },
        "SmartToy" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRobot },
        // 与模型选择器同一套厂商标。键名给网址卡片 iconName 用。
        "OpenAi" to { OpenAiBrandIcon },
        "Gemini" to { GeminiBrandIcon },
        "Claude" to { ClaudeBrandIcon },
        "DeepSeek" to { DeepSeekBrandIcon },
        "Grok" to { GrokBrandIcon },
        "Qwen" to { QwenBrandIcon },
        "Kimi" to { KimiBrandIcon },
        "Mimo" to { XiaomiBrandIcon },
        "Doubao" to { DoubaoBrandIcon },
        "Hunyuan" to { HunyuanBrandIcon },
        "Zhipu" to { ZhipuBrandIcon },
        "MiniMax" to { MiniMaxBrandIcon },
        "OpenRouter" to { OpenRouterBrandIcon },
        "Baidu" to { BaiduBrandIcon },
        // ── 补齐 Line 图标库（key 取去掉 Line 前缀名）──
        "AddAiChat" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAddAiChat },
        "AddToHome" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAddToHome },
        "Air" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAir },
        "Album" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAlbum },
        "Analytics" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAnalytics },
        "AppShortcut" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAppShortcut },
        "Aquarius" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAquarius },
        "AreaChart" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAreaChart },
        "Aries" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAries },
        "ArrowCircleRight" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineArrowCircleRight },
        "ArrowDownward" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineArrowDownward },
        "AspectRatio" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAspectRatio },
        "Assistant" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAssistant },
        "AtEmail" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAtEmail },
        "AudioFile" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAudioFile },
        "AutoAwesomeMosaic" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAutoAwesomeMosaic },
        "AutoFix" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAutoFix },
        "AutoStories" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAutoStories },
        "Autumn" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAutumn },
        "AvatarDefault" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAvatarDefault },
        "Backspace" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBackspace },
        "BarChart" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBarChart },
        "Blender" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBlender },
        "BlurLinear" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBlurLinear },
        "BlurOn" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBlurOn },
        "BookmarkBorder" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBookmarkBorder },
        "BookmarkRemove" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBookmarkRemove },
        "BorderHorizontal" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBorderHorizontal },
        "BorderVertical" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBorderVertical },
        "Brush" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBrush },
        "BugReport" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBugReport },
        "Calculate" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCalculate },
        "CalendarAlert" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCalendarAlert },
        "CallMade" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCallMade },
        "Cancer" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCancer },
        "Capricorn" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCapricorn },
        "Casino" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCasino },
        "CatBaby" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCatBaby },
        "CatBeauty" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCatBeauty },
        "CatBulky" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCatBulky },
        "CatClothing" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCatClothing },
        "CatMedicine" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCatMedicine },
        "CatSmallStuff" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCatSmallStuff },
        "Celebration" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCelebration },
        "CenterFocusStrong" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCenterFocusStrong },
        "ChangeCircle" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChangeCircle },
        "ChangeHistory" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChangeHistory },
        "ChatBubble" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChatBubble },
        "CheckBoxBlank" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCheckBoxBlank },
        "CheckCircleOutline" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCheckCircleOutline },
        "Circle" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCircle },
        "Clear" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClear },
        "ClearCache" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClearCache },
        "CloudDone" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCloudDone },
        "Cold" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCold },
        "Common" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCommon },
        "CompareArrows" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCompareArrows },
        "Compress" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCompress },
        "Contact" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineContact },
        "ContentPasteGo" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineContentPasteGo },
        "Contrast" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineContrast },
        "Copy" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCopy },
        "CreateNewFolder" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCreateNewFolder },
        "DarkMode" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDarkMode },
        "DashboardCustomize" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDashboardCustomize },
        "DatasetLinked" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDatasetLinked },
        "DeleteForever" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDeleteForever },
        "DeleteOutline" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDeleteOutline },
        "DensitySmall" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDensitySmall },
        "Deselect" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDeselect },
        "Devices" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDevices },
        "Diamond" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDiamond },
        "DisabledVisible" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDisabledVisible },
        "Dog" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDog },
        "Donate" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDonate },
        "DoneAll" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDoneAll },
        "DoneOutline" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDoneOutline },
        "DoorBack" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDoorBack },
        "DoorFront" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDoorFront },
        "DownloadForOffline" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDownloadForOffline },
        "Drafts" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDrafts },
        "DragHandle" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDragHandle },
        "Dragon" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDragon },
        "DragonBoat" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDragonBoat },
        "DrawerClose" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDrawerClose },
        "DrawerOpen" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDrawerOpen },
        "EmojiEvents" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEmojiEvents },
        "EmojiFace" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEmojiFace },
        "EmojiFood" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEmojiFood },
        "EmojiNature" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEmojiNature },
        "EmojiObjects" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEmojiObjects },
        "EmojiPeople" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEmojiPeople },
        "EmojiSymbols" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEmojiSymbols },
        "EmojiTransportation" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEmojiTransportation },
        "EventAvailable" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEventAvailable },
        "EventRepeat" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEventRepeat },
        "ExitToApp" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExitToApp },
        "ExpandLess" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandLess },
        "ExpandMore" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandMore },
        "Exposure" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExposure },
        "ExposurePlus1" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExposurePlus1 },
        "ExtensionOff" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExtensionOff },
        "Face5" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFace5 },
        "Face6" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFace6 },
        "FavoriteFilled" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFavoriteFilled },
        "File" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFile },
        "FileDownloadOff" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFileDownloadOff },
        "FilePresent" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFilePresent },
        "FilterFrames" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFilterFrames },
        "Fingerprint" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFingerprint },
        "FirstPage" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFirstPage },
        "FitScreen" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFitScreen },
        "Flight" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFlight },
        "Flip" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFlip },
        "FolderOff" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFolderOff },
        "Font" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFont },
        "FormatBold" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFormatBold },
        "FormatClear" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFormatClear },
        "FormatColorFill" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFormatColorFill },
        "FormatItalic" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFormatItalic },
        "FormatLineSpacing" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFormatLineSpacing },
        "FormatStrikethrough" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFormatStrikethrough },
        "FormatUnderlined" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFormatUnderlined },
        "FrontHand" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFrontHand },
        "Frost" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFrost },
        "Functions" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFunctions },
        "Goat" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGoat },
        "GpsFixed" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGpsFixed },
        "GpsNotFixed" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGpsNotFixed },
        "GraphicEq" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGraphicEq },
        "Grid4x4" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGrid4x4 },
        "GroupWork" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGroupWork },
        "Healing" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHealing },
        "Heat" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHeat },
        "HighQuality" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHighQuality },
        "HistoryEdu" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistoryEdu },
        "Holiday" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHoliday },
        "Horse" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHorse },
        "Hourglass" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHourglass },
        "ImageSearch" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImageSearch },
        "ImportExport" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImportExport },
        "Insights" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineInsights },
        "InvertColors" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineInvertColors },
        "Key" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKey },
        "Keyboard" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboard },
        "KeyboardArrowDown" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowDown },
        "KeyboardArrowLeft" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowLeft },
        "KeyboardArrowRight" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowRight },
        "KeyboardArrowUp" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowUp },
        "Labor" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLabor },
        "Lantern" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLantern },
        "LastPage" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLastPage },
        "LaunchEntry" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLaunchEntry },
        "Leo" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLeo },
        "Libra" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLibra },
        "LibrariesInfo" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLibrariesInfo },
        "LibraryDetails" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLibraryDetails },
        "LightMode" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLightMode },
        "LineWeight" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLineWeight },
        "LinearScale" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLinearScale },
        "LinkOff" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLinkOff },
        "LiveHelp" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLiveHelp },
        "LocalCafe" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLocalCafe },
        "LocalDrink" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLocalDrink },
        "LocalPharmacy" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLocalPharmacy },
        "LocationOff" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLocationOff },
        "Login" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLogin },
        "Man" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMan },
        "ManageSearch" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineManageSearch },
        "Medal" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMedal },
        "MediaPicker" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMediaPicker },
        "Memory" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMemory },
        "Merge" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMerge },
        "MergeType" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMergeType },
        "MeshGradients" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMeshGradients },
        "Mic" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMic },
        "MidAutumn" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMidAutumn },
        "Monkey" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMonkey },
        "MotionPhotos" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMotionPhotos },
        "NationalDay" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNationalDay },
        "Navigation" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNavigation },
        "NetworkCell" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNetworkCell },
        "NewLabel" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNewLabel },
        "NewReleases" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNewReleases },
        "NewYear" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNewYear },
        "NoSignal" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNoSignal },
        "Note" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNote },
        "Numbers" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNumbers },
        "OpenInBrowser" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineOpenInBrowser },
        "OpenWith" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineOpenWith },
        "OutputDir" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineOutputDir },
        "Ox" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineOx },
        "Padding" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePadding },
        "Password" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePassword },
        "Pause" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePause },
        "PauseBars" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePauseBars },
        "Pdf" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePdf },
        "PedalBike" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePedalBike },
        "Percent" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePercent },
        "PeriodAcne" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePeriodAcne },
        "PeriodAppetite" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePeriodAppetite },
        "PeriodBackPain" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePeriodBackPain },
        "PeriodBreastTender" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePeriodBreastTender },
        "PeriodCramps" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePeriodCramps },
        "PeriodEdema" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePeriodEdema },
        "PeriodFatigue" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePeriodFatigue },
        "PeriodHeadache" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePeriodHeadache },
        "PeriodInsomnia" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePeriodInsomnia },
        "PeriodMoodSwings" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePeriodMoodSwings },
        "PeriodNausea" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePeriodNausea },
        "Pets" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePets },
        "PhotoCameraBack" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePhotoCameraBack },
        "PhotoSizeLarge" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePhotoSizeLarge },
        "PhotoSizeSmall" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePhotoSizeSmall },
        "PieChart" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePieChart },
        "Pig" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePig },
        "PinEnd" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePinEnd },
        "Pisces" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePisces },
        "Pix" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePix },
        "Place" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePlace },
        "Print" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePrint },
        "Public" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePublic },
        "Qq" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineQq },
        "QrScanner" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineQrScanner },
        "QueryStats" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineQueryStats },
        "QuestionMark" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineQuestionMark },
        "Rabbit" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRabbit },
        "RadioChecked" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRadioChecked },
        "RadioUnchecked" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRadioUnchecked },
        "Rain" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRain },
        "RampLeft" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRampLeft },
        "Rat" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRat },
        "RecordVoiceOver" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRecordVoiceOver },
        "Rectangle" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRectangle },
        "Redo" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRedo },
        "Rename" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRename },
        "Reorder" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineReorder },
        "RepeatOne" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRepeatOne },
        "Replay" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineReplay },
        "Reply" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineReply },
        "RestartAlt" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRestartAlt },
        "Rooster" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRooster },
        "Rotate90" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRotate90 },
        "RotateLeft" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRotateLeft },
        "RotateRight" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRotateRight },
        "RoundedCorner" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRoundedCorner },
        "Sagittarius" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSagittarius },
        "SaveAs" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSaveAs },
        "Savings" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSavings },
        "Scan" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineScan },
        "Science" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineScience },
        "Scorpio" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineScorpio },
        "ScreenRotation" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineScreenRotation },
        "SearchOff" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSearchOff },
        "SendToMobile" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSendToMobile },
        "ServerModels" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineServerModels },
        "SettingsEthernet" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSettingsEthernet },
        "SettingsSuggest" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSettingsSuggest },
        "ShieldKey" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShieldKey },
        "ShieldOpen" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShieldOpen },
        "ShoppingCheckout" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShoppingCheckout },
        "ShortText" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShortText },
        "Sms" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSms },
        "Snake" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSnake },
        "Snow" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSnow },
        "SportsBar" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSportsBar },
        "SportsEsports" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSportsEsports },
        "Spring" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSpring },
        "SquareFoot" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSquareFoot },
        "Start" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStart },
        "StickerEmoji" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStickerEmoji },
        "StickyNote" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStickyNote },
        "StopCircle" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStopCircle },
        "Straighten" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStraighten },
        "Stream" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStream },
        "Summer" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSummer },
        "Sunny" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSunny },
        "SwipeVertical" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSwipeVertical },
        "SwitchAccess" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSwitchAccess },
        "SyncAlt" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSyncAlt },
        "SyncProblem" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSyncProblem },
        "TableChart" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTableChart },
        "TableRows" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTableRows },
        "Taurus" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTaurus },
        "TextRotation" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTextRotation },
        "TextSnippet" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTextSnippet },
        "Thermostat" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineThermostat },
        "Tiger" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTiger },
        "Timelapse" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTimelapse },
        "TimerEdit" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTimerEdit },
        "Today" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineToday },
        "Toggle" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineToggle },
        "TombSweeping" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTombSweeping },
        "Topic" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTopic },
        "TouchApp" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTouchApp },
        "TrendingDown" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTrendingDown },
        "TrendingUp" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTrendingUp },
        "Undo" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineUndo },
        "Upcoming" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineUpcoming },
        "UploadFile" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineUploadFile },
        "VerticalAlignBottom" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVerticalAlignBottom },
        "VerticalAlignTop" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVerticalAlignTop },
        "Vibration" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVibration },
        "Videogame" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVideogame },
        "ViewColumn" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineViewColumn },
        "Virgo" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVirgo },
        "VisualAutomation" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisualAutomation },
        "Waves" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWaves },
        "Wechat" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWechat },
        "WifiError" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWifiError },
        "Winter" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWinter },
        "WorkModels" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWorkModels },
        "WorkspacePremium" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWorkspacePremium },
        "ZoomOutMap" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineZoomOutMap },
    )

    // ── Material 标准图标 ──────────────────────────────────────
    private val materialIcons: Map<String, () -> ImageVector> = mapOf(
        "Home" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineApp },
        "Widgets" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineQuickTiles },
        "AccountBox" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBadge },
        "AccountCircle" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineProfile },
        "AddCircle" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAddCircleOutline },
        "Android" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAgent },
        "Archive" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineArchive },
        "Bookmark" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBookmark },
        "BorderColor" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBorderColor },
        "BrokenImage" to { com.t8rin.imagetoolbox.core.resources.Icons.Rounded.BrokenImageAlt },
        "Build" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBuild },
        "BurstMode" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBurstMode },
        "CalendarToday" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCalendar },
        "CalendarMonth" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCalendar },
        "Camera" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCameraAlt },
        "CameraAlt" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCameraAlt },
        "Cameraswitch" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCameraswitch },
        "Category" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCategory },
        "Check" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check },
        "CheckCircle" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.CheckCircle },
        "Close" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose },
        "Cloud" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCloudStorage },
        "Code" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCodeEditor },
        "ContentCopy" to { com.t8rin.imagetoolbox.core.resources.Icons.Rounded.ContentCopy },
        "CopyAll" to { com.t8rin.imagetoolbox.core.resources.Icons.Rounded.ContentCopy },
        "Create" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Edit },
        "CreditCard" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCreditCard },
        "Crop" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCrop },
        "DataObject" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDataObject },
        "DateRange" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDateRange },
        "Delete" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete },
        "Description" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDescription },
        "DesignServices" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDesignServices },
        "Download" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDownload },
        "Email" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEmail },
        "EnergySavingsLeaf" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEnergyLeaf },
        "ErrorOutline" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineError },
        "Event" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCalendar },
        "Extension" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExtension },
        "Favorite" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFavorite },
        "FavoriteBorder" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFavorite },
        "FileOpen" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFileOpen },
        "FilterAlt" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFilterAlt },
        "FilterList" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFilterAlt },
        "FlashAuto" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFlashAuto },
        "FlashOff" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFlashOff },
        "FlashOn" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFlashOn },
        "Folder" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFolder },
        "FolderOpen" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.FolderOpened },
        "FormatPaint" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFormatPaint },
        "GetApp" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDownload },
        "Grid3x3" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGridOn },
        "GridOff" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGridOff },
        "GridOn" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGridOn },
        "Help" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHelp },
        "HelpOutline" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHelp },
        "History" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory },
        "Label" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLabel },
        "Landscape" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImage },
        "Layers" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMarkupLayers },
        "Link" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLink },
        "List" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineViewList },
        "Lock" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLock },
        "LockOpen" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineUnlock },
        "Logout" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLogout },
        "Menu" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDrawer },
        "MoreVert" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMore },
        "TabUnselected" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTab },
        "Notifications" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNotifications },
        "Palette" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTheme },
        "ColorLens" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTheme },
        "PermMedia" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImagePreview },
        "Photo" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImage },
        "PhotoAlbum" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImagePreview },
        "PhotoLibrary" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePhotoLibrary },
        "PlayArrow" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePlay },
        "PlayCircleOutline" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePlay },
        "QrCode2" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineQrCode },
        "Refresh" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Refresh },
        "Remove" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMinus },
        "Save" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSave },
        "SaveAlt" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSave },
        "Schedule" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory },
        "Screenshot" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineScreenshot },
        "Security" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSecurity },
        "SelectAll" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.SelectAll },
        "Share" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShare },
        "Shield" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShield },
        "Sort" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSort },
        "Star" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStar },
        "StarBorder" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStar },
        "Storage" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStorage },
        "Style" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStyle },
        "TextFields" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineText },
        "Texture" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTexture },
        "Timer" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTimer },
        "Transform" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTransform },
        "Tune" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTune },
        "Upload" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineUpload },
        "Verified" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVerified },
        "ViewCompact" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineViewCompact },
        "ViewList" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineViewList },
        "ViewModule" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFeatures },
        "Visibility" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibility },
        "VisibilityOff" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibilityOff },
        "Wallpaper" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWallpapersExport },
        "Warning" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWarning },
        "Workspaces" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWorkspaces },
        "ZoomIn" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineZoomIn },
        "ZoomOut" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineZoomOut },
        "Flag" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFlag },
        "Dashboard" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDashboard },
        "Work" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Toolbox },
        "ShoppingCart" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShoppingCart },
        "Movie" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMovie },
        // 音乐播放器条目图标（媒体播放模块 AudioPlayer 页面）
        "MusicNote" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMusicNote },
        "MusicLibrary" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMusicLibrary },
        "Inbox" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineInbox },
        "Translate" to { com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Language },
        "TravelExplore" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTravelExplore },
        "Psychology" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePsychology },
        // Navigation
        "ArrowBack" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronLeft },
        "ArrowForward" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineArrowForwardIos },
        "ArrowDropDown" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineArrowDropDown },
        "ArrowDropUp" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineArrowDropUp },
        "ChevronLeft" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronLeft },
        "ChevronRight" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronRight },
        "OpenInNew" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.OpenInNew },
        "SwapHoriz" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSwapHoriz },
        "SwapVert" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSwapVert },
        "UnfoldLess" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineUnfoldLess },
        "UnfoldMore" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineUnfoldMore },
        // Communication
        "Call" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePhone },
        "Chat" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAiChat },
        "ContactPhone" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineContactPhone },
        "Contacts" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineContacts },
        "MessageIcon" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMessage },
        "SendIcon" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSend },
        // Content
        "AttachFile" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAttachFile },
        "Block" to { com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Block },
        "ContentCut" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineContentCut },
        "ContentPaste" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineContentPaste },
        "Report" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineReport },
        // Action / Status
        "AccessTime" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAccessTime },
        "AccountBalance" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAccountBalance },
        "AccountBalanceWallet" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAccountWallet },
        "Alarm" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAlarm },
        "Cached" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSync },
        "Receipt" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineReceipt },
        "TipsAndUpdates" to { com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Lightbulb },
        "Token" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineToken },
        "UpdateIcon" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSync },
        "VerifiedUser" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVerifiedUser },
        // Social
        "School" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSchool },
        "ThumbDown" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineThumbDown },
        "ThumbUp" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineThumbUp },
        // Media / AV
        "Repeat" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRepeat },
        "Shuffle" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShuffle },
        "SkipNext" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSkipNext },
        "SkipPrevious" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSkipPrevious },
        "Stop" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStop },
        "VideoLibrary" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVideoLibrary },
        "Videocam" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVideocam },
        "VideocamOff" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVideocamOff },
        // Places
        "LocationOn" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLocationOn },
        "Restaurant" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRestaurant },
        // Device / Hardware
        "Bluetooth" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBluetooth },
        "CloudDownload" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCloudDownload },
        "CloudUpload" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCloudUpload },
        "Computer" to { com.t8rin.imagetoolbox.core.resources.Icons.Filled.Interface },
        "Tv" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTv },
        "Wifi" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWifi },
        "WifiOff" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWifiOff },
        "PermContactCalendar" to { com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePermContactCalendar },
    )

    // ── 合并后的全量 Map（appIcons 优先，key 冲突时 app 覆盖 material）──
    private val all: Map<String, () -> ImageVector> = materialIcons + appIcons

    /** 按 key 获取 ImageVector，首次调用 lambda 后 Material Icons 内部自动缓存 */
    fun resolve(key: String): ImageVector? = all[key]?.invoke()

    /** 判断 key 是否存在 */
    fun contains(key: String): Boolean = key in all

    /** 应用自定义图标 key 列表（按字母排序） */
    val appKeys: List<String> by lazy { appIcons.keys.sorted() }

    /** Material 标准图标 key 列表（按字母排序） */
    val materialKeys: List<String> by lazy { materialIcons.keys.sorted() }

    /** 全部图标 key（按字母排序） */
    val allKeys: List<String> by lazy { all.keys.sorted() }
}

