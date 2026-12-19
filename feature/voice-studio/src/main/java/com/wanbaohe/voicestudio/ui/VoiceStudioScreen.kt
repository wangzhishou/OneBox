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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.voicestudio.component.VoiceStudioComponent
import com.wanbaohe.voicestudio.component.VoiceStudioTab

@Composable
fun VoiceStudioScreen(component: VoiceStudioComponent) {
    val state by component.uiState.collectAsStateWithLifecycle()
    val holder = rememberSaveableStateHolder()
    LifecycleStartEffect(component) {
        component.resume()
        onStopOrDispose { component.release() }
    }
    BaseScreen(
        title = stringResource(R.string.voice_studio_title),
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        actions = {
            // 顶部设置只对应 TTS 设置, 识别页不展示, 避免误导
            if (state.activeTab == VoiceStudioTab.TTS) GlassIconButton(onClick = component::openSettings) {
                Icon(Icons.Outlined.LineSettings, stringResource(R.string.profile_item_tts_settings))
            }
        },
        bottomBar = {
            BottomNavigationBar(
                items = listOf(
                    BottomNavItem("stt", stringResource(R.string.voice_studio_tab_stt), Icons.Outlined.LineMic),
                    BottomNavItem("tts", stringResource(R.string.voice_studio_tab_tts), Icons.Outlined.LineVolumeUp),
                ),
                selectedItemId = state.activeTab.key,
                onItemClick = { component.selectTab(VoiceStudioTab.fromKey(it.id)) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        holder.SaveableStateProvider(state.activeTab.key) {
            Column(
                Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (state.activeTab) {
                    VoiceStudioTab.STT -> SpeechToTextScreen(component, state)
                    VoiceStudioTab.TTS -> TextToSpeechScreen(component, state)
                }
            }
        }
    }
}

@Composable
internal fun StudioError(message: Int?) {
    if (message != null) Text(stringResource(message), color = MaterialTheme.colorScheme.error)
}
