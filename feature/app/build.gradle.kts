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

plugins {
    alias(libs.plugins.image.toolbox.library)
    alias(libs.plugins.image.toolbox.feature)
    alias(libs.plugins.image.toolbox.hilt)
    alias(libs.plugins.image.toolbox.compose)
}

android.namespace = "com.wanbaohe.app"

androidComponents.finalizeDsl { android ->
    android.sourceSets {
        listOf("onebox", "xiaomi", "yyb", "oppo", "vivo", "huawei").forEach { flavor ->
            getByName(flavor).kotlin.directories.add("src/cn/java")
        }
    }
}

dependencies {

    implementation(projects.core.camera)

    /**
     * mmkv
     */
    "arm64Api"(libs.com.tencent.mmkv)

    implementation(projects.feature.settings)
    // 导航直接引用 MarkdownEditorComponent.Factory，不能只靠 feature/settings 的传递依赖
    implementation(projects.feature.markdownEdit)
    implementation(projects.feature.ai)
    debugImplementation(projects.feature.demo)
    implementation(projects.feature.common)
    implementation(projects.feature.wechat)
    implementation(projects.feature.marquee)
    implementation(projects.feature.online)
    implementation(projects.feature.webview)
    implementation(projects.feature.login)
    implementation(projects.feature.profile)
    implementation(projects.feature.aiImage)
    implementation(projects.feature.search)
    implementation(projects.feature.blog)
    implementation(projects.feature.loadNetImage)
    implementation(projects.feature.crop)
    implementation(projects.feature.limitsResize)
    implementation(projects.feature.cipher)
    implementation(projects.feature.imagePreview)
    implementation(projects.feature.weightResize)
    implementation(projects.feature.compare)
    implementation(projects.feature.paletteTools)
    implementation(projects.feature.resizeConvert)
    implementation(projects.feature.pdfTools)
    implementation(projects.feature.singleEdit)
    implementation(projects.feature.draw)
    implementation(projects.feature.filters)
    implementation(projects.feature.imageStitch)
    implementation(projects.feature.pickColor)
    implementation(projects.feature.gradientMaker)
    implementation(projects.feature.watermarking)
    implementation(projects.feature.gifTools)
    implementation(projects.feature.zip)
    implementation(projects.feature.settings)
    implementation(projects.feature.svgMaker)
    implementation(projects.feature.formatConversion)
    implementation(projects.feature.documentScanner)
    implementation(projects.feature.scanQrCode)
    implementation(projects.feature.imageStacking)
    implementation(projects.feature.imageSplitting)
    implementation(projects.feature.colorTools)
    implementation(projects.feature.noiseGeneration)
    implementation(projects.feature.collageMaker)
    implementation(projects.feature.librariesInfo)
    implementation(projects.feature.markupLayers)
    implementation(projects.feature.textCard)
    implementation(projects.feature.base64Tools)
    implementation(projects.feature.checksumTools)
    implementation(projects.feature.meshGradients)
    implementation(projects.feature.editExif)
    implementation(projects.feature.imageCutting)
    implementation(projects.feature.audioCoverExtractor)
    implementation(projects.feature.libraryDetails)
    implementation(projects.feature.wallpapersExport)
    implementation(projects.feature.productRanking)
    implementation(projects.feature.asciiArt)
    implementation(projects.feature.decisionWheel)
    implementation(projects.feature.fileTransfer)
    implementation(projects.feature.fileBrowser)
    implementation(projects.feature.fileViewer)
    implementation(projects.feature.mediaPlayer)
    implementation(projects.feature.videoTools)
    implementation(projects.feature.voiceStudio)
    implementation(projects.feature.piano)
    implementation(projects.feature.textStudio)
    implementation(projects.core.video)
    implementation(projects.libs.markdown)
    implementation(projects.feature.cloudStorage)
    implementation(projects.feature.marktodo)
    implementation(projects.feature.minesweeper)
    implementation(projects.feature.sudoku)
    implementation(projects.feature.adWatch)
    implementation(projects.feature.bookkeeping)
    implementation(projects.feature.recordCenter)
    implementation(projects.feature.habitTracker)
    implementation(projects.feature.notification)
    implementation(projects.feature.householdItems)
    implementation(projects.feature.period)
    implementation(projects.feature.loanCalculator)
    implementation(projects.feature.lifetime)
    implementation(projects.feature.cameraWatermark)
    implementation(projects.feature.selfieLight)
    implementation(projects.feature.idPhoto)
    implementation(projects.feature.imageViewer)
    implementation(projects.feature.ocrDocument)
    implementation(projects.feature.onDeviceOcr)
    implementation(projects.feature.altitude)
    implementation(projects.feature.noiseMeter)
    implementation(projects.feature.speedTest)
    implementation(projects.feature.unitConverter)
    implementation(projects.feature.compass)
    implementation(projects.feature.deviceStatus)
    implementation(projects.feature.appManager)
    implementation(projects.feature.measurement)
    implementation(projects.feature.calendar)
    implementation(projects.feature.schedule)
    implementation(projects.feature.deadPixelTest)
    implementation(projects.feature.periodicTable)
    implementation(projects.feature.diceRoller)
    implementation(projects.feature.mathVisualizer)
    implementation(projects.feature.constellation)
    implementation(projects.feature.chineseZodiac)
    implementation(projects.feature.ichingDivination)
    implementation(projects.feature.game2048)
    implementation(projects.feature.gamePinball)
    implementation(projects.feature.gameSnake)
    implementation(projects.feature.xiangqi)
    implementation(projects.feature.gomoku)
    implementation(projects.feature.weiqi)
    implementation(projects.feature.chess)
    implementation(projects.feature.teleprompter)
    implementation(projects.feature.aiDetect)
    implementation(projects.feature.gameSurvive30s)
    implementation(projects.feature.visualAutomation)
    implementation(projects.feature.passwordVault)
    implementation(projects.feature.blessingWall)
    implementation(projects.feature.mysteryBox)
    implementation(projects.feature.poem)
    implementation(projects.feature.aiAssistant)
    implementation(projects.feature.translator)
    implementation(projects.feature.a2ui)
    implementation(projects.core.network)
    implementation(projects.core.storage)

    listOf("onebox", "xiaomi", "yyb", "oppo", "vivo", "huawei").forEach { flavor ->
        add("${flavor}Implementation", projects.feature.express)
    }

    implementation(libs.androidx.window)
}
