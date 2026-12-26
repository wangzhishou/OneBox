/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source. The com.t8rin.* package name is retained
 * only for compatibility with the existing upstream module layout.
 *
 * Origin: OneBox original work (upstream package name retained)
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

import javax.inject.Inject

import com.shifenmiao.ai.component.AgentJsonEditorComponent
import com.shifenmiao.lifetime.component.LifeTimeAddCountdownComponent
import com.shifenmiao.lifetime.component.LifeTimeAddEventComponent
import com.shifenmiao.lifetime.component.LifeTimeAddMilestoneComponent
import com.shifenmiao.lifetime.component.LifeTimeComponent
import com.shifenmiao.lifetime.component.LifeTimeCountdownDetailComponent
import com.shifenmiao.lifetime.component.LifeTimeMilestoneDetailComponent
import com.shifenmiao.lifetime.component.LifeTimeSettingsComponent
import com.shifenmiao.lifetime.component.LifeTimeWelcomeComponent
import com.shifenmiao.marktodo.screenLogic.MarkTodoRouterComponent
import com.shifenmiao.webview.browser.BrowserComponent
import com.wanbaohe.a2ui.workbench.A2uiWorkbenchComponent
import com.wanbaohe.altitude.component.AltitudeComponent
import com.wanbaohe.noisemeter.component.NoiseMeterComponent
import com.wanbaohe.ocr.component.OnDeviceOcrComponent
import com.wanbaohe.blessingwall.component.BlessingRecordComponent
import com.wanbaohe.blessingwall.component.BlessingWallComponent
import com.wanbaohe.mysterybox.component.MysteryBoxComponent
import com.wanbaohe.poem.component.PoemComponent
import com.wanbaohe.poem.component.PoemSearchComponent
import com.wanbaohe.productranking.presentation.screenLogic.ProductRankingComponent
import com.wanbaohe.aiassistant.component.AIAssistantHubComponent
import com.wanbaohe.bookkeeping.router.screenLogic.BookkeepingRouterComponent
import com.wanbaohe.recordcenter.router.screenLogic.RecordCenterRouterComponent
import com.wanbaohe.habittracker.router.screenLogic.HabitTrackerRouterComponent
import com.wanbaohe.notification.component.NotificationComponent
import com.wanbaohe.householditems.component.HouseholdItemsComponent
import com.wanbaohe.period.router.screenLogic.PeriodRouterComponent
import com.wanbaohe.calendar.router.screenLogic.CalendarRouterComponent
import com.wanbaohe.camera.watermark.presentation.screenLogic.CameraWatermarkComponent
import com.wanbaohe.selfielight.presentation.screenLogic.SelfieLightComponent
import com.wanbaohe.cloud.storage.screenLogic.CloudStorageComponent
import com.wanbaohe.compass.component.CompassComponent
import com.wanbaohe.appmanager.component.AppManagerComponent
import com.wanbaohe.devicestatus.component.DeviceStatusComponent
import com.wanbaohe.measurement.component.MeasurementComponent
import com.wanbaohe.deadpixeltest.component.DeadPixelTestComponent
import com.wanbaohe.periodic.PeriodicTableComponent
import com.wanbaohe.diceroller.component.DiceRollerComponent
import com.wanbaohe.mathvisualizer.component.MathVisualizerComponent
import com.wanbaohe.constellation.component.ConstellationComponent
import com.wanbaohe.chinesezodiac.component.ChineseZodiacComponent
import com.wanbaohe.iching.component.IChingDivinationComponent
import com.wanbaohe.iching.component.IChingHistoryComponent
import com.wanbaohe.game2048.component.Game2048Component
import com.wanbaohe.xiangqi.router.screenLogic.XiangqiRouterComponent
import com.wanbaohe.gomoku.router.screenLogic.GomokuRouterComponent
import com.wanbaohe.weiqi.router.WeiqiRouterComponent
import com.wanbaohe.chess.router.screenLogic.ChessRouterComponent
import com.wanbaohe.idphoto.presentation.screenLogic.IdPhotoComponent
import com.wanbaohe.markdown.edit.component.MarkdownEditorComponent
import com.wanbaohe.passwordvault.router.screenLogic.PasswordVaultRouterComponent
import com.wanbaohe.schedule.component.ScheduleComponent
import com.wanbaohe.setting.router.screenLogic.SettingRouterComponent
import com.wanbaohe.speedtest.component.SpeedTestComponent
import com.wanbaohe.fileviewer.component.FileViewerComponent
import com.wanbaohe.media.component.MediaPlayerComponent
import com.wanbaohe.videotools.component.VideoToolsComponent
import com.wanbaohe.voicestudio.component.VoiceStudioComponent
import com.wanbaohe.piano.component.PianoComponent
import com.wanbaohe.textstudio.component.TextStudioComponent
import com.wanbaohe.survive30s.component.Survive30sComponent
import com.wanbaohe.pinball.component.PinballComponent
import com.wanbaohe.snake.component.SnakeComponent
import com.wanbaohe.teleprompter.component.TeleprompterComponent
import com.wanbaohe.aidetect.component.AiDetectComponent
import com.wanbaohe.unitconverter.component.UnitConverterComponent
import com.wanbaohe.translator.component.TranslatorComponent

/**
 * 启动期按需解析的工厂集合——Life 组。
 *
 * 由 [ChildProvider] 通过 `Provider<LifeNavigationFactories>` 持有，
 * 仅当用户首次进入本组对应 screen 时才触发 Hilt 解析本类字段，
 * 避免冷启时一次性解析全部 110 个 binding 节点。
 */
class LifeNavigationFactories @Inject constructor(
    val lifeTimeComponentFactory: LifeTimeComponent.Factory,
    val lifeTimeSettingsComponentFactory: LifeTimeSettingsComponent.Factory,
    val lifeTimeAddEventComponentFactory: LifeTimeAddEventComponent.Factory,
    val lifeTimeAddMilestoneComponentFactory: LifeTimeAddMilestoneComponent.Factory,
    val lifeTimeAddCountdownComponentFactory: LifeTimeAddCountdownComponent.Factory,
    val lifeTimeMilestoneDetailComponentFactory: LifeTimeMilestoneDetailComponent.Factory,
    val lifeTimeCountdownDetailComponentFactory: LifeTimeCountdownDetailComponent.Factory,
    val lifeTimeWelcomeComponentFactory: LifeTimeWelcomeComponent.Factory,
    val bookkeepingRouterComponentFactory: BookkeepingRouterComponent.Factory,
    val recordCenterRouterComponentFactory: RecordCenterRouterComponent.Factory,
    val habitTrackerRouterComponentFactory: HabitTrackerRouterComponent.Factory,
    val notificationComponentFactory: NotificationComponent.Factory,
    val householdItemsComponentFactory: HouseholdItemsComponent.Factory,
    val periodRouterComponentFactory: PeriodRouterComponent.Factory,
    val calendarRouterComponentFactory: CalendarRouterComponent.Factory,
    val calendarShareComponentFactory: com.wanbaohe.calendar.share.CalendarShareComponent.Factory,
    val scheduleComponentFactory: ScheduleComponent.Factory,
    val markTodoRouterComponentFactory: MarkTodoRouterComponent.Factory,
    val unitConverterComponentFactory: UnitConverterComponent.Factory,
    val periodicTableComponentFactory: PeriodicTableComponent.Factory,
    val diceRollerComponentFactory: DiceRollerComponent.Factory,
    val mathVisualizerComponentFactory: MathVisualizerComponent.Factory,
    val constellationComponentFactory: ConstellationComponent.Factory,
    val chineseZodiacComponentFactory: ChineseZodiacComponent.Factory,
    val iChingDivinationComponentFactory: IChingDivinationComponent.Factory,
    val iChingHistoryComponentFactory: IChingHistoryComponent.Factory,
    val game2048ComponentFactory: Game2048Component.Factory,
    val xiangqiRouterComponentFactory: XiangqiRouterComponent.Factory,
    val gomokuRouterComponentFactory: GomokuRouterComponent.Factory,
    val weiqiRouterComponentFactory: WeiqiRouterComponent.Factory,
    val chessRouterComponentFactory: ChessRouterComponent.Factory,
    val deadPixelTestComponentFactory: DeadPixelTestComponent.Factory,
    val minesweeperComponentFactory: com.wanbaohe.minesweeper.component.MinesweeperComponent.Factory,
    val sudokuComponentFactory: com.wanbaohe.sudoku.component.SudokuComponent.Factory,
    val adWatchComponentFactory: com.wanbaohe.adwatch.component.AdWatchComponent.Factory,
    val productRankingComponentFactory: ProductRankingComponent.Factory,
    val altitudeComponentFactory: AltitudeComponent.Factory,
    val noiseMeterComponentFactory: NoiseMeterComponent.Factory,
    val onDeviceOcrComponentFactory: OnDeviceOcrComponent.Factory,
    val compassComponentFactory: CompassComponent.Factory,
    val deviceStatusComponentFactory: DeviceStatusComponent.Factory,
    val appManagerComponentFactory: AppManagerComponent.Factory,
    val speedTestComponentFactory: SpeedTestComponent.Factory,
    val measurementComponentFactory: MeasurementComponent.Factory,
    val teleprompterComponentFactory: TeleprompterComponent.Factory,
    val aiDetectComponentFactory: AiDetectComponent.Factory,
    val cloudStorageComponentFactory: CloudStorageComponent.Factory,
    val cameraWatermarkComponentFactory: CameraWatermarkComponent.Factory,
    val selfieLightComponentFactory: SelfieLightComponent.Factory,
    val idPhotoComponentFactory: IdPhotoComponent.Factory,
    val markdownEditorComponentFactory: MarkdownEditorComponent.Factory,
    val plainTextCodeEditorComponentFactory: com.wanbaohe.code.editor.component.CodeEditorComponent.Factory,
    val fileViewerComponentFactory: FileViewerComponent.Factory,
    val mediaPlayerComponentFactory: MediaPlayerComponent.Factory,
    val videoToolsComponentFactory: VideoToolsComponent.Factory,
    val voiceStudioComponentFactory: VoiceStudioComponent.Factory,
    val pianoComponentFactory: PianoComponent.Factory,
    val textStudioComponentFactory: TextStudioComponent.Factory,
    val survive30sComponentFactory: Survive30sComponent.Factory,
    val pinballComponentFactory: PinballComponent.Factory,
    val snakeComponentFactory: SnakeComponent.Factory,
    val browserComponentFactory: BrowserComponent.Factory,
    val dataSyncComponentFactory: com.shifenmiao.common.export.DataSyncComponent.Factory,
    val backupCenterComponentFactory: com.shifenmiao.common.backup.BackupCenterComponent.Factory,
    val codeEditorComponentFactory: AgentJsonEditorComponent.Factory,
    val settingRouterComponentFactory: SettingRouterComponent.Factory,
    val passwordVaultRouterComponentFactory: PasswordVaultRouterComponent.Factory,
    val a2uiComponentFactory: A2uiWorkbenchComponent.Factory,
    val blessingWallComponentFactory: BlessingWallComponent.Factory,
    val blessingRecordComponentFactory: BlessingRecordComponent.Factory,
    val mysteryBoxComponentFactory: MysteryBoxComponent.Factory,
    val poemComponentFactory: PoemComponent.Factory,
    val poemSearchComponentFactory: PoemSearchComponent.Factory,
    val aiAssistantHubComponentFactory: AIAssistantHubComponent.Factory,
    val translatorComponentFactory: TranslatorComponent.Factory,
)
