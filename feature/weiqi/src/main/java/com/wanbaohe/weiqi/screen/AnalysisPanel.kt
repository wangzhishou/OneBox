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

package com.wanbaohe.weiqi.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.shifenmiao.model.ai.event.MainClickEvent
import com.shifenmiao.model.ai.event.MainClickEventFrom
import com.shifenmiao.model.ai.event.MainShowType
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.model.user.event.VerifyContactEvent
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.network.GatewayHttpException
import com.wanbaohe.network.ParsedHttpError
import com.wanbaohe.weiqi.data.Analysis
import com.wanbaohe.weiqi.data.largestDrop
import com.wanbaohe.weiqi.domain.*
import com.wanbaohe.weiqi.router.WeiqiRouterComponent
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt

/** 仅在用户点选后请求。全局复盘串行运行，退出页面即取消，手动浏览不产生请求。 */
@Composable
internal fun AnalysisPanel(
    component: WeiqiRouterComponent,
    match: Match,
    results: MutableMap<Int, Analysis>,
    seek: (Int) -> Unit,
) {
    val ply = component.ply
    var request by remember(match) { mutableStateOf<IntRange?>(null) }
    var gatewayError by remember(match) { mutableStateOf<ParsedHttpError?>(null) }
    var failed by remember(match) { mutableStateOf(false) }
    val range = request
    LaunchedEffect(range, component.active) {
        if (range == null) return@LaunchedEffect
        if (component.active) {
            failed = false
            gatewayError = null
            for (index in range) {
                val full = range.first != range.last
                if (full && index in results) continue
                val value = try {
                    component.analysis(match, index, quick = full)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: GatewayHttpException) {
                    gatewayError = e.error
                    break
                } catch (_: Exception) {
                    failed = true
                    break
                }
                if (value == null) {
                    failed = true
                    break
                }
                results[index] = value
            }
        }
        request = null
    }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.weiqi_katago) + " · " + stringResource(R.string.weiqi_cloud),
            style = MaterialTheme.typography.labelMedium)
        if (range != null) {
            GlassFilterChip(true, { request = null }, label = {
                val count = if (range.first == range.last) "#"+range.first else results.size.toString() + "/" + (match.cursor + 1)
                Text(stringResource(R.string.button_cancel) + " · " + count)
            })
        } else {
            GlassFilterChip(false, { request = ply..ply }, label = { Text(stringResource(R.string.weiqi_analyze_point)) })
            if (match.cursor > 0 && results.size <= match.cursor) {
                GlassFilterChip(false, { request = 0..match.cursor }, label = { Text(stringResource(R.string.weiqi_analyze_all)) })
            }
        }
    }
    if (failed || gatewayError != null) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val error = gatewayError
            val message = when {
                error == null -> stringResource(R.string.weiqi_analysis_failed)
                error.isPointsInsufficient -> stringResource(R.string.no_points)
                error.isContactVerificationRequired -> stringResource(R.string.verify_contact_ai_desc)
                error.hasServerMessage -> error.message
                else -> stringResource(R.string.weiqi_analysis_failed)
            }
            Text(message, color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall)
            if (error != null && error.isPointsInsufficient) {
                GlassFilterChip(false, {
                    AppEventBus.emit(MainClickEvent(from = MainClickEventFrom.WEIQI, type = MainShowType.BUY_COFFEE))
                }, label = { Text(stringResource(R.string.buy_coffee_title)) })
            }
            if (error != null && error.isContactVerificationRequired) {
                GlassFilterChip(false, {
                    AppEventBus.emit(VerifyContactEvent(source = "WeiqiAnalysis"))
                }, label = { Text(stringResource(R.string.identity_verification)) })
            }
        }
    }
    if (results.size > 1) {
        WinRateChart(results, match.cursor, ply, seek)
    }
    val result = results[ply]
    val drop = remember(range, results.size, match) {
        if (range == null) largestDrop(match, results) else null
    }
    if (result != null || drop != null) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (result != null) {
                val rate = (result.blackWinRate * 1000).roundToInt() / 10.0
                val lead = (result.blackLead * 10).roundToInt() / 10.0
                val label = colorName(BLACK) + " · " + stringResource(R.string.weiqi_win_rate) + " " + rate + "%  " +
                    stringResource(R.string.weiqi_lead) + " " + (if (lead > 0) "+" else "") + lead
                Text(label, style = MaterialTheme.typography.labelLarge)
            }
            if (drop != null) {
                GlassFilterChip(drop.ply == ply, { seek(drop.ply) }, label = {
                    Text(stringResource(R.string.weiqi_loss) + " #" + drop.ply + " −" +
                        (drop.loss * 1000).roundToInt() / 10.0 + "%")
                })
            }
            if (result != null) {
                val pass = stringResource(R.string.weiqi_pass)
                val moves = result.candidates.joinToString(" · ") { if (it == PASS) pass else match.frames[ply].coordinate(it) }
                Text(moves, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun WinRateChart(results: Map<Int, Analysis>, end: Int, ply: Int, seek: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val onSeek by rememberUpdatedState(seek)
    Canvas(Modifier.fillMaxWidth().height(44.dp).pointerInput(end) {
        detectTapGestures { onSeek((it.x / size.width * end).roundToInt().coerceIn(0, end)) }
    }) {
        fun x(index: Int) = size.width * index / end
        drawLine(scheme.outlineVariant, Offset(0f, center.y), Offset(size.width, center.y), 1.dp.toPx())
        drawLine(scheme.tertiary, Offset(x(ply), 0f), Offset(x(ply), size.height), 1.dp.toPx())
        var last: Offset? = null
        for (index in 0..end) {
            val rate = results[index]?.blackWinRate
            val point = rate?.let { Offset(x(index), size.height * (1 - it.toFloat())) }
            if (point != null) {
                val start = last
                if (start != null) drawLine(scheme.primary, start, point, 2.dp.toPx())
                if (start == null || index == ply) drawCircle(scheme.primary, 3.dp.toPx(), point)
            }
            last = point
        }
    }
}
