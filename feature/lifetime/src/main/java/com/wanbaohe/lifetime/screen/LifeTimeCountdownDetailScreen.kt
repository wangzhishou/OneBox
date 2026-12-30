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

package com.wanbaohe.lifetime.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.lifetime.R
import com.shifenmiao.lifetime.component.LifeTimeCountdownDetailComponent
import com.shifenmiao.lifetime.domain.CountdownCalculator
import com.shifenmiao.lifetime.util.countdownStatusLabel
import com.shifenmiao.lifetime.util.localizedPresetEventName
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.lifetime.ui.EventHeading
import com.wanbaohe.lifetime.ui.NoteSection

@Composable
fun LifeTimeCountdownDetailScreen(
    component: LifeTimeCountdownDetailComponent
) {
    val uiState by component.uiState.collectAsState()
    val item = uiState.countdown

    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        ExitWithoutSavingDialog(
            title = stringResource(R.string.lifetime_delete_confirm_title),
            text = stringResource(R.string.lifetime_delete_confirm_message),
            onExit = {
                showDeleteConfirm = false
                component.deleteCountdown()
            },
            onDismiss = { showDeleteConfirm = false },
            visible = showDeleteConfirm
        )
    }

    BaseScreen(
        title = item?.let { localizedPresetEventName(it.name, it.isPreset) }
            ?: stringResource(R.string.lifetime_countdown_detail_title),
        onGoBack = { component.onGoBack() },
        consumeImeInsets = true,
        actions = {
            GlassIconButton(onClick = { component.editCountdown() }) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Edit,
                    contentDescription = stringResource(CoreR.string.edit),
                )
            }
            GlassIconButton(onClick = { showDeleteConfirm = true }) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.lifetime_delete),
                )
            }
        }
    ) {
        if (item == null) {
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(R.string.lifetime_loading),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val status = remember(item) {
                CountdownCalculator().calculate(item, java.time.LocalDate.now())
            }

            Column(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = OneBoxDesignSystem.screenPadding,
                        vertical = OneBoxDesignSystem.compactSpacing
                    ),
                verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.sectionSpacing)
            ) {
                EventHeading(item.iconKey, item.name, countdownStatusLabel(status), status.nextOccurrence)
                if (item.isFromHoliday) {
                    Text(
                        text = stringResource(R.string.lifetime_countdown_holiday_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                NoteSection(
                    note = item.note,
                    onSave = { component.updateNote(it) },
                    onDelete = { component.updateNote("") },
                    placeholder = stringResource(R.string.lifetime_countdown_note_placeholder),
                )
            }
        }
    }
}
