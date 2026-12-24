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
 */

package com.wanbaohe.voicestudio.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.voicestudio.component.VoiceStudioComponent
import com.wanbaohe.voicestudio.component.VoiceStudioRoute
import com.wanbaohe.voicestudio.component.VoiceStudioTab

@Composable
fun VoiceStudioScreen(component: VoiceStudioComponent) {
    val state by component.uiState.collectAsStateWithLifecycle()
    val holder = rememberSaveableStateHolder()
    LifecycleResumeEffect(component) {
        component.resume()
        onPauseOrDispose { component.pause() }
    }

    when (val route = state.route) {
        is VoiceStudioRoute.History -> {
            BackHandler(onBack = component::closeHistory)
            VoiceStudioHistoryScreen(component, route.initialFilter)
        }

        VoiceStudioRoute.Main -> {
            val sttLabel = stringResource(R.string.voice_studio_tab_stt)
            val ttsLabel = stringResource(R.string.voice_studio_tab_tts)
            val settingsLabel = stringResource(R.string.settings)
            val navItems = remember(sttLabel, ttsLabel, settingsLabel) {
                listOf(
                    BottomNavItem("stt", sttLabel, Icons.Outlined.LineMic),
                    BottomNavItem("tts", ttsLabel, Icons.Outlined.LineVolumeUp),
                    BottomNavItem("settings", settingsLabel, Icons.Outlined.LineSettings),
                )
            }
            var bottomBarHeightPx by remember { mutableIntStateOf(0) }
            val bottomBarInset = remember(bottomBarHeightPx) {
                WindowInsets(bottom = bottomBarHeightPx)
            }
            BaseScreen(
                title = stringResource(R.string.voice_studio_title),
                onGoBack = component.onGoBack,
                showNavigationBarsPadding = false,
                actions = {
                    if (state.activeTab != VoiceStudioTab.SETTINGS) {
                        GlassIconButton(
                            onClick = component::openHistory,
                            enabled = !state.liveMicActive,
                        ) {
                            Icon(Icons.Outlined.LineHistory, stringResource(R.string.history))
                        }
                    }
                },
                // 底栏固定叠加在底部：键盘弹出时自然被键盘盖住，内容区用 max(底栏高度, 键盘高度) 随动，
                // 避免底栏显隐动画与 imePadding 互相抢高度产生回弹或空白。
                foreground = {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .onSizeChanged { bottomBarHeightPx = it.height },
                    ) {
                        BottomNavigationBar(
                            items = navItems,
                            selectedItemId = state.activeTab.key,
                            onItemClick = { component.selectTab(VoiceStudioTab.fromKey(it.id)) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
            ) {
                holder.SaveableStateProvider(state.activeTab.key) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.ime.union(bottomBarInset))
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        when (state.activeTab) {
                            VoiceStudioTab.STT -> SpeechToTextScreen(component, state)
                            VoiceStudioTab.TTS -> TextToSpeechScreen(component, state)
                            VoiceStudioTab.SETTINGS -> VoiceStudioSettingsScreen(component, state)
                        }
                    }
                }
            }
        }
    }
}
