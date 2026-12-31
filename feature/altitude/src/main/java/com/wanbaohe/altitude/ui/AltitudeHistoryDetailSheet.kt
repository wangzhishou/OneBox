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

package com.wanbaohe.altitude.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.wanbaohe.core.ui.widget.glass.GlassButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanbaohe.core.ui.utils.capturable.capturable
import com.wanbaohe.core.ui.utils.capturable.rememberCaptureController
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.altitude.component.AltitudeUiState
import com.wanbaohe.altitude.domain.AltitudeRecord
import com.wanbaohe.altitude.domain.AltitudeUnit
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNote

private val detailDateFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

/**
 * 海拔历史记录详情底部弹窗 — 复用仪表盘卡片组件
 */
@Composable
fun AltitudeHistoryDetailSheet(
    record: AltitudeRecord?,
    unit: AltitudeUnit,
    onDismiss: () -> Unit,
    onShareBitmap: (Bitmap) -> Unit = {}
) {
    EnhancedModalBottomSheet(
        visible = record != null,
        onDismiss = { onDismiss() },
        dragHandle = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .padding(vertical = 10.dp)
                        .align(Alignment.CenterHorizontally)
                        .size(width = 32.dp, height = 4.dp)
                        .clip(ThemeCorners(2.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                )
                Text(
                    text = stringResource(CoreR.string.altitude_detail_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )
            }
        },
        sheetContent = {
            record ?: return@EnhancedModalBottomSheet

            val captureController = rememberCaptureController()
            val scope = rememberCoroutineScope()

            // 从历史记录构造 AltitudeUiState，供 ElevationGaugeSection 复用
            val gaugeState = remember(record, unit) {
                AltitudeUiState(
                    currentAltitudeMeters = record.altitudeMeters,
                    accuracyMeters = record.accuracyMeters,
                    unit = unit,
                    altitudeSource = record.source,
                    isAcquiring = false
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // ── 可截图区域 ────────────────────────────────────────
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .capturable(captureController)
                        .background(MaterialTheme.colorScheme.surface, ThemeCorners(28.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // ── 1. 海拔仪表盘（复用 ElevationGaugeSection）──────
                    ElevationGaugeSection(state = gaugeState)

                    // ── 3. 位置信息卡片（复用 LocationInfoCard）─────────
                    record.citySnapshot?.let { snapshot ->
                        val cityInfo = snapshot.toCityInfo(
                            lat = record.latitude ?: 0.0,
                            lon = record.longitude ?: 0.0
                        )
                        LocationInfoCard(cityInfo = cityInfo)
                    }

                    // ── 4. 天气卡片（复用 WeatherCard + WeatherDetailsCard）
                    record.weatherSnapshot?.let { snapshot ->
                        if (snapshot.temp.isNotBlank() || snapshot.text.isNotBlank()) {
                            val weatherInfo = snapshot.toWeatherInfo()
                            WeatherCard(weather = weatherInfo)
                            WeatherDetailsCard(weather = weatherInfo)
                            if (snapshot.aqi.isNotBlank() || snapshot.aqiCategory.isNotBlank()) {
                                Text(
                                    text = listOf(
                                        snapshot.aqi.takeIf { it.isNotBlank() }?.let {
                                            stringResource(CoreR.string.altitude_aqi_value, it)
                                        },
                                        snapshot.aqiCategory.takeIf { it.isNotBlank() },
                                    ).filterNotNull().joinToString(" · "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            // ── 5. 观测时间（复用 ObservationTimeBar）────
                            ObservationTimeBar(weather = weatherInfo)
                        }
                    }

                    // ── 6. 备注 ──────────────────────────────────────────
                    if (record.note.isNotBlank()) {
                        DetailItem(
                            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNote,
                            label = stringResource(CoreR.string.altitude_detail_note),
                            value = record.note
                        )
                    }
                }

                // ── 分享按钮（不参与截图）────────────────────────────────
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    GlassButton(
                        onClick = {
                            scope.launch {
                                onShareBitmap(captureController.bitmap())
                            }
                        },
                        shape = ThemeCorners(50),
                        borderWidth = 0.dp,
                        containerAlpha = 0.55f,
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShare,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(CoreR.string.altitude_share),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    )
}

// ─── 私有子组件 ─────────────────────────────────────────────────────────

/** 单行详情条目（数据来源/精度/备注/时间等） */
@Composable
private fun DetailItem(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                letterSpacing = 0.3.sp
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
