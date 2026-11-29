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

package com.shifenmiao.lifetime.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wanbaohe.base.ui.icon.IconAvatar
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.lifetime.R
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.lifetime.component.LifeTimeCountdownDetailComponent
import com.shifenmiao.lifetime.domain.CountdownCalculator
import com.shifenmiao.lifetime.domain.model.CountdownStatus
import com.shifenmiao.lifetime.ui.NoteSection
import com.shifenmiao.lifetime.util.countdownStatusLabel
import com.shifenmiao.lifetime.util.localizedPresetEventName
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Edit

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
        actions = {
            IconButton(onClick = { component.editCountdown() }) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Edit,
                    contentDescription = stringResource(CoreR.string.edit),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { showDeleteConfirm = true }) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.lifetime_delete),
                    tint = MaterialTheme.colorScheme.onErrorContainer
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
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(
                        horizontal = OneBoxDesignSystem.screenPadding,
                        vertical = OneBoxDesignSystem.compactSpacing
                    ),
                verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.sectionSpacing)
            ) {
                CountdownHeroCard(status = status)

                if (item.isFromHoliday) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = OneBoxDesignSystem.sectionCardShape,
                    ) {
                        Text(
                            text = stringResource(R.string.lifetime_countdown_holiday_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(OneBoxDesignSystem.cardPadding)
                        )
                    }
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

@Composable
private fun CountdownHeroCard(status: CountdownStatus) {
    val item = status.event
    val accent = when {
        status.isToday -> MaterialTheme.colorScheme.onSecondaryContainer
        status.isPast -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val accentContainer = when {
        status.isToday -> MaterialTheme.colorScheme.secondaryContainer
        status.isPast -> MaterialTheme.colorScheme.surfaceContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = OneBoxDesignSystem.sectionCardShape,
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(OneBoxDesignSystem.cardPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing)
        ) {
            IconAvatar(
                iconName = item.iconKey,
                fallbackName = item.name,
                size = 56.dp,
                containerColor = accentContainer,
                tint = accent,
                shape = ThemeCorners(OneBoxDesignSystem.smallRadius),
                iconSizeRatio = 0.6f,
            )
            Text(
                text = localizedPresetEventName(item.name, item.isPreset),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (status.isToday) "0" else status.daysUntil.toString(),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = androidx.compose.ui.unit.TextUnit(64f, androidx.compose.ui.unit.TextUnitType.Sp)
                    ),
                    color = accent
                )
                Text(
                    text = stringResource(R.string.lifetime_unit_days),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = accent.copy(alpha = 0.7f),
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            Text(
                text = countdownStatusLabel(status),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            if (status.nextOccurrence != null) {
                val next = status.nextOccurrence
                Text(
                    text = stringResource(R.string.lifetime_date_ymd, next.year, next.monthValue, next.dayOfMonth),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
