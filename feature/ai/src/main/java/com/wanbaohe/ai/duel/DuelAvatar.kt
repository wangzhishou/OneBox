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

package com.wanbaohe.ai.duel

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.shifenmiao.ai.model.DuelSpeaker
import com.wanbaohe.core.resources.illustration.AvatarPreset
import com.wanbaohe.core.ui.widget.avatar.AvatarStyle
import com.wanbaohe.core.ui.widget.avatar.PresetAvatar

@Composable
internal fun duelAvatarStyle(role: DuelSpeaker): AvatarStyle {
    val colors = MaterialTheme.colorScheme
    return if (role == DuelSpeaker.A) {
        AvatarStyle(colors.primaryContainer, colors.onPrimaryContainer)
    } else {
        AvatarStyle(colors.tertiaryContainer, colors.onTertiaryContainer, facesEnd = false)
    }
}

internal fun duelAvatarPreset(value: String): AvatarPreset? = when {
    value.isEmpty() -> AvatarPreset.Dialogue
    value.startsWith('/') -> null
    else -> AvatarPreset.fromId(value) ?: AvatarPreset.Dialogue
}

@Composable
internal fun DuelAvatar(
    role: DuelSpeaker,
    value: String,
    modifier: Modifier,
    messageFallback: (@Composable () -> Unit)? = null,
) {
    val preset = remember(value) { duelAvatarPreset(value) }
    var failed by remember(value) { mutableStateOf(false) }
    Box(modifier, contentAlignment = Alignment.Center) {
        when {
            preset == null && !failed -> AsyncImage(
                model = value, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(if (messageFallback == null) .86f else 1f).clip(CircleShape),
                onError = { failed = true },
            )
            (value.isEmpty() || failed) && messageFallback != null -> messageFallback()
            else -> PresetAvatar(preset ?: AvatarPreset.Dialogue, Modifier.fillMaxSize(), duelAvatarStyle(role))
        }
    }
}
