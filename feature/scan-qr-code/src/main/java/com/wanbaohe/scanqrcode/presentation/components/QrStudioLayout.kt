/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source.
 *
 * Origin: OneBox original work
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

package com.wanbaohe.scanqrcode.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as AppR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineError
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandLess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImageSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQrScanner
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

@Composable
internal fun QrStudioLayout(
    visible: Boolean,
    onBackgroundClick: () -> Unit,
    tools: @Composable () -> Unit,
    preview: @Composable (Modifier) -> Unit,
    controls: @Composable (Dp) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Opening the keyboard must not move the focused editor into another composition.
        val window = LocalWindowInfo.current.containerSize
        val sideBySide = visible && (maxWidth >= 840.dp || (maxWidth >= 680.dp && window.width > window.height))
        val limit = if (sideBySide) (maxHeight - 108.dp).coerceAtLeast(84.dp)
            else (maxHeight * .4f).coerceIn(84.dp, 320.dp)
        val stage: @Composable (Modifier) -> Unit = { modifier ->
            Column(
                modifier.fillMaxSize()
                    .then(if (visible) Modifier else Modifier.statusBarsPadding().navigationBarsPadding())
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null, onClick = onBackgroundClick,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (visible) tools()
                preview(Modifier.weight(1f).fillMaxWidth())
            }
        }
        if (sideBySide) {
            Row(Modifier.fillMaxSize()) {
                stage(Modifier.weight(1f).navigationBarsPadding())
                Box(
                    Modifier
                        .width((this@BoxWithConstraints.maxWidth * .44f).coerceIn(360.dp, 480.dp))
                        .align(Alignment.Bottom)
                ) { controls(limit) }
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                stage(Modifier.weight(1f))
                if (visible) Box(Modifier.widthIn(max = 600.dp)) { controls(limit) }
            }
        }
    }
}

@Composable
internal fun QrFloatingActions(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onScan: () -> Unit,
    onGallery: () -> Unit,
    onZoom: (() -> Unit)?,
    onWarning: (() -> Unit)?,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
        val scan = stringResource(AppR.string.qr_studio_scan)
        val gallery = stringResource(R.string.gallery_picker)
        val showLabels = maxWidth >= 360.dp && LocalDensity.current.fontScale < 1.3f &&
            scan.length + gallery.length <= 16
        CollapsibleFloatingBar(
            expanded = expanded,
            onExpandedChange = onExpandedChange,
            expandContentDescription = stringResource(R.string.options),
            collapseContentDescription = stringResource(R.string.close),
            collapseIcon = Icons.Outlined.LineExpandLess,
            collapseIconSize = OneBoxDesignSystem.chevronSize,
        ) {
            QrAction(Icons.Outlined.LineQrScanner, scan, onScan, showLabels)
            QrAction(Icons.Outlined.LineImageSearch, gallery, onGallery, showLabels)
            if (onZoom != null) QrAction(Icons.Outlined.LineZoomIn, stringResource(R.string.zoom), onZoom, false)
            if (onWarning != null) QrAction(
                Icons.Outlined.LineError, stringResource(R.string.code_may_be_not_scannable),
                onWarning, false, MaterialTheme.colorScheme.error,
            )
        }
    }
}
