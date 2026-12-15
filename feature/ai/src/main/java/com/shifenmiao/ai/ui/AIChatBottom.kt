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

package com.shifenmiao.ai.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.ai.R
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.widget.glass.GlassTonalIconButton
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVerticalAlignBottom

@Composable
fun AIChatBottom(
    showTop: Boolean,
    bottomPadding: Dp = 80.dp,
    goToTop: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                bottom = bottomPadding,
                end = AppTheme.dimens.pageHorizontal
            ),
        contentAlignment = Alignment.BottomEnd
    ) {
        AnimatedGoToTopIcon(
            showTop = showTop,
            goToTop = goToTop
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BoxScope.AnimatedGoToTopIcon(
    showTop: Boolean,
    goToTop: () -> Unit
) {
    val motionScheme = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = showTop,
        enter = fadeIn(animationSpec = motionScheme.defaultEffectsSpec()) +
                slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = motionScheme.defaultSpatialSpec()
                ),
        exit = fadeOut(animationSpec = motionScheme.defaultEffectsSpec()) +
                slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = motionScheme.defaultSpatialSpec()
                )
    ) {
        GlassTonalIconButton(
            onClick = { goToTop.invoke() },
            modifier = Modifier
                .padding(bottom = AppTheme.dimens.paddingNormal)
                .align(Alignment.BottomEnd),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVerticalAlignBottom,
                contentDescription = stringResource(R.string.ai_chat_go_to_top),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}


