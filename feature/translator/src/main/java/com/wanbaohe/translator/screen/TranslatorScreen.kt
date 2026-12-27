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

package com.wanbaohe.translator.screen

import com.wanbaohe.core.ui.widget.glass.GlassIconButton

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.shifenmiao.common.voice.appendAsrText
import com.shifenmiao.common.voice.ui.VoiceInputSheet
import com.shifenmiao.common.voice.ui.rememberVoiceInputLauncher
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Language
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.wanbaohe.core.ui.utils.content_pickers.ImagePickerMode
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.base.ui.ClearHistoryConfirmDialog
import com.wanbaohe.core.ui.widget.other.TopAppBarEmoji
import com.wanbaohe.core.ui.widget.text.isKeyboardVisibleAsState
import com.wanbaohe.translator.R
import com.wanbaohe.translator.component.HistoryFilter
import com.wanbaohe.translator.component.TranslatorComponent
import com.wanbaohe.translator.component.TranslatorTab
import com.wanbaohe.translator.domain.TranslationLanguage
import com.wanbaohe.translator.domain.TranslationModelMode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory

@Composable
fun TranslatorScreen(component: TranslatorComponent) {
    val state by component.uiState.collectAsState()
    var showVoiceInput by remember { mutableStateOf(false) }
    var languagePickerRequest by remember { mutableStateOf<LanguagePickerRequest?>(null) }
    val showClearHistory = remember { mutableStateOf(false) }
    val voiceInput = rememberVoiceInputLauncher(
        onResult = component::updateInput,
        onShowVoiceSheet = { showVoiceInput = true },
    )
    val camera = rememberImagePicker(mode = ImagePickerMode.CameraCapture) { uris ->
        uris.firstOrNull()?.let(component::recognizeImage)
    }
    val gallery = rememberImagePicker(mode = ImagePickerMode.PhotoPickerSingle) { uris ->
        uris.firstOrNull()?.let(component::recognizeImage)
    }
    // 键盘安全区由页面自己消费:BaseScreen 只负责顶栏,页内底栏只消费导航栏底距,
    // 修复前无人处理 IME,键盘会直接盖住译文卡与操作条。
    val isKeyboardOpen by isKeyboardVisibleAsState()

    BaseScreen(
        title = stringResource(
            if (state.currentTab == TranslatorTab.HISTORY) R.string.translation_history
            else R.string.translation_title
        ),
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        supportGlassEffect = true,
        actions = {
            TopAppBarEmoji()
            if (state.currentTab == TranslatorTab.HISTORY && state.history.isNotEmpty()) {
                GlassIconButton(onClick = { showClearHistory.value = true }) {
                    Icon(
                        Icons.Outlined.LineClear,
                        contentDescription = stringResource(R.string.translation_clear_history),
                    )
                }
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            when (state.currentTab) {
                TranslatorTab.TRANSLATE -> TranslationPane(
                    state = state,
                    onInputChange = component::updateInput,
                    onSwap = component::swapLanguages,
                    onTranslate = component::translate,
                    onModelSelect = component::selectModel,
                    onVoiceInput = voiceInput,
                    onCameraInput = camera::pickImage,
                    onGalleryInput = gallery::pickImage,
                    onClear = component::clearInput,
                    onSpeak = component::speakOutput,
                    onFavorite = { state.currentRecordId?.let(component::toggleFavorite) },
                    onOpenLocalModels = component.onOpenLocalModels,
                    onOpenLanguagePicker = { languagePickerRequest = it },
                    isKeyboardOpen = isKeyboardOpen,
                    modifier = Modifier.weight(1f),
                )
                TranslatorTab.HISTORY -> TranslationHistoryPane(
                    state = state,
                    records = component.filteredHistory(),
                    onQueryChange = component::updateHistoryQuery,
                    onFilterChange = component::selectHistoryFilter,
                    onOpen = component::openHistory,
                    onSpeak = { component.openHistory(it); component.speakOutput() },
                    onFavorite = { component.toggleFavorite(it.id) },
                    modifier = Modifier.weight(1f),
                )
            }
            BottomNavigationBar(
                items = listOf(
                    BottomNavItem(
                        id = TranslatorTab.TRANSLATE.name,
                        label = stringResource(R.string.translation_title),
                        icon = Icons.Rounded.Language,
                    ),
                    BottomNavItem(
                        id = TranslatorTab.HISTORY.name,
                        label = stringResource(R.string.translation_history),
                        icon = Icons.Outlined.LineHistory,
                    ),
                ),
                selectedItemId = state.currentTab.name,
                onItemClick = { item ->
                    runCatching { TranslatorTab.valueOf(item.id) }.getOrNull()?.let(component::selectTab)
                },
                // 键盘打开时让出底栏高度:与横屏壳隐藏主底栏、FileTransferScreen 的
                // showBar = !isImeVisible 同一规则,把空间还给输入卡与译文卡。
                showBar = !isKeyboardOpen,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    languagePickerRequest?.let { request ->
        LanguagePickerDialog(
            selected = request.selected,
            includeAuto = request.isSource,
            onDismiss = { languagePickerRequest = null },
            onSelect = { language ->
                if (request.isSource) {
                    component.selectSourceLanguage(language)
                } else {
                    component.selectTargetLanguage(language)
                }
                languagePickerRequest = null
            },
        )
    }

    VoiceInputSheet(
        visible = showVoiceInput,
        recognizer = component.voiceRecognizer,
        onResult = { segment ->
            component.updateInput(appendAsrText(component.uiState.value.inputText, segment))
        },
        onDismiss = { showVoiceInput = false },
    )

    ClearHistoryConfirmDialog(
        showDialog = showClearHistory,
        onConfirm = component::clearHistory,
        title = stringResource(R.string.translation_clear_history),
        message = stringResource(R.string.translation_clear_history_confirm),
    )
}

internal fun TranslationModelMode.labelRes(): Int = when (this) {
    TranslationModelMode.FAST -> R.string.translation_model_fast
    TranslationModelMode.DEFAULT -> R.string.translation_model_default
    TranslationModelMode.LOCAL -> R.string.translation_model_local
}

internal fun TranslationLanguage.labelRes(): Int = when (this) {
    TranslationLanguage.AUTO -> R.string.translation_language_auto
    TranslationLanguage.CHINESE -> R.string.translation_language_zh
    TranslationLanguage.CHINESE_TRADITIONAL -> R.string.translation_language_zh_hant
    TranslationLanguage.ENGLISH -> R.string.translation_language_en
    TranslationLanguage.JAPANESE -> R.string.translation_language_ja
    TranslationLanguage.KOREAN -> R.string.translation_language_ko
    TranslationLanguage.FRENCH -> R.string.translation_language_fr
    TranslationLanguage.GERMAN -> R.string.translation_language_de
    TranslationLanguage.SPANISH -> R.string.translation_language_es
    TranslationLanguage.PORTUGUESE -> R.string.translation_language_pt
    TranslationLanguage.ITALIAN -> R.string.translation_language_it
    TranslationLanguage.DUTCH -> R.string.translation_language_nl
    TranslationLanguage.RUSSIAN -> R.string.translation_language_ru
    TranslationLanguage.UKRAINIAN -> R.string.translation_language_uk
    TranslationLanguage.ARABIC -> R.string.translation_language_ar
    TranslationLanguage.HINDI -> R.string.translation_language_hi
    TranslationLanguage.INDONESIAN -> R.string.translation_language_in
    TranslationLanguage.VIETNAMESE -> R.string.translation_language_vi
    TranslationLanguage.THAI -> R.string.translation_language_th
    TranslationLanguage.TURKISH -> R.string.translation_language_tr
    TranslationLanguage.FILIPINO -> R.string.translation_language_fil
    TranslationLanguage.MALAY -> R.string.translation_language_ms
    TranslationLanguage.POLISH -> R.string.translation_language_pl
    TranslationLanguage.CZECH -> R.string.translation_language_cs
    TranslationLanguage.KHMER -> R.string.translation_language_km
    TranslationLanguage.BURMESE -> R.string.translation_language_my
    TranslationLanguage.PERSIAN -> R.string.translation_language_fa
    TranslationLanguage.GUJARATI -> R.string.translation_language_gu
    TranslationLanguage.URDU -> R.string.translation_language_ur
    TranslationLanguage.TELUGU -> R.string.translation_language_te
    TranslationLanguage.MARATHI -> R.string.translation_language_mr
    TranslationLanguage.HEBREW -> R.string.translation_language_he
    TranslationLanguage.BENGALI -> R.string.translation_language_bn
    TranslationLanguage.TAMIL -> R.string.translation_language_ta
    TranslationLanguage.TIBETAN -> R.string.translation_language_bo
    TranslationLanguage.TRADITIONAL_MONGOLIAN -> R.string.translation_language_mn
    TranslationLanguage.CANTONESE -> R.string.translation_language_yue
    TranslationLanguage.ARABIC_KAZAKH -> R.string.translation_language_kk
    TranslationLanguage.UYGHUR -> R.string.translation_language_ug
    TranslationLanguage.GREEK -> R.string.translation_language_el
    TranslationLanguage.ROMANIAN -> R.string.translation_language_ro
    TranslationLanguage.HUNGARIAN -> R.string.translation_language_hu
    TranslationLanguage.BULGARIAN -> R.string.translation_language_bg
    TranslationLanguage.SERBIAN -> R.string.translation_language_sr
    TranslationLanguage.CROATIAN -> R.string.translation_language_hr
    TranslationLanguage.SLOVAK -> R.string.translation_language_sk
    TranslationLanguage.SLOVENIAN -> R.string.translation_language_sl
    TranslationLanguage.ALBANIAN -> R.string.translation_language_sq
    TranslationLanguage.MACEDONIAN -> R.string.translation_language_mk
    TranslationLanguage.BELARUSIAN -> R.string.translation_language_be
    TranslationLanguage.LITHUANIAN -> R.string.translation_language_lt
    TranslationLanguage.LATVIAN -> R.string.translation_language_lv
    TranslationLanguage.ESTONIAN -> R.string.translation_language_et
    TranslationLanguage.FINNISH -> R.string.translation_language_fi
    TranslationLanguage.SWEDISH -> R.string.translation_language_sv
    TranslationLanguage.DANISH -> R.string.translation_language_da
    TranslationLanguage.NORWEGIAN -> R.string.translation_language_nb
    TranslationLanguage.NORWEGIAN_NYNORSK -> R.string.translation_language_nn
    TranslationLanguage.ICELANDIC -> R.string.translation_language_is
    TranslationLanguage.IRISH -> R.string.translation_language_ga
    TranslationLanguage.SCOTTISH_GAELIC -> R.string.translation_language_gd
    TranslationLanguage.WELSH -> R.string.translation_language_cy
    TranslationLanguage.CATALAN -> R.string.translation_language_ca
    TranslationLanguage.GALICIAN -> R.string.translation_language_gl
    TranslationLanguage.BASQUE -> R.string.translation_language_eu
    TranslationLanguage.AFRIKAANS -> R.string.translation_language_af
    TranslationLanguage.LUXEMBOURGISH -> R.string.translation_language_lb
    TranslationLanguage.MALTESE -> R.string.translation_language_mt
    TranslationLanguage.ESPERANTO -> R.string.translation_language_eo
    TranslationLanguage.YIDDISH -> R.string.translation_language_yi
    TranslationLanguage.ARMENIAN -> R.string.translation_language_hy
    TranslationLanguage.GEORGIAN -> R.string.translation_language_ka
    TranslationLanguage.AZERBAIJANI -> R.string.translation_language_az
    TranslationLanguage.UZBEK -> R.string.translation_language_uz
    TranslationLanguage.KYRGYZ -> R.string.translation_language_ky
    TranslationLanguage.TURKMEN -> R.string.translation_language_tk
    TranslationLanguage.TAJIK -> R.string.translation_language_tg
    TranslationLanguage.TATAR -> R.string.translation_language_tt
    TranslationLanguage.BASHKIR -> R.string.translation_language_ba
    TranslationLanguage.KURDISH -> R.string.translation_language_ku
    TranslationLanguage.CENTRAL_KURDISH -> R.string.translation_language_ckb
    TranslationLanguage.PASHTO -> R.string.translation_language_ps
    TranslationLanguage.NEPALI -> R.string.translation_language_ne
    TranslationLanguage.SINHALA -> R.string.translation_language_si
    TranslationLanguage.PUNJABI -> R.string.translation_language_pa
    TranslationLanguage.SINDHI -> R.string.translation_language_sd
    TranslationLanguage.ASSAMESE -> R.string.translation_language_as
    TranslationLanguage.ODIA -> R.string.translation_language_or
    TranslationLanguage.KANNADA -> R.string.translation_language_kn
    TranslationLanguage.MALAYALAM -> R.string.translation_language_ml
    TranslationLanguage.SANSKRIT -> R.string.translation_language_sa
    TranslationLanguage.LAO -> R.string.translation_language_lo
    TranslationLanguage.JAVANESE -> R.string.translation_language_jv
    TranslationLanguage.SUNDANESE -> R.string.translation_language_su
    TranslationLanguage.CEBUANO -> R.string.translation_language_ceb
    TranslationLanguage.WARAY -> R.string.translation_language_war
    TranslationLanguage.SWAHILI -> R.string.translation_language_sw
    TranslationLanguage.AMHARIC -> R.string.translation_language_am
    TranslationLanguage.SOMALI -> R.string.translation_language_so
    TranslationLanguage.MALAGASY -> R.string.translation_language_mg
    TranslationLanguage.HAITIAN_CREOLE -> R.string.translation_language_ht
    TranslationLanguage.CYRILLIC_KAZAKH -> R.string.translation_language_kk_cyrl
    TranslationLanguage.CYRILLIC_MONGOLIAN -> R.string.translation_language_mn_cyrl
}

internal fun HistoryFilter.labelRes(): Int = when (this) {
    HistoryFilter.ALL -> R.string.translation_filter_all
    HistoryFilter.TODAY -> R.string.translation_filter_today
    HistoryFilter.WEEK -> R.string.translation_filter_week
    HistoryFilter.MONTH -> R.string.translation_filter_month
}
