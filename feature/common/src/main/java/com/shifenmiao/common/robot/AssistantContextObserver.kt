/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.shifenmiao.common.robot

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * 监听设备充电状态（无需任何额外权限）。
 * 当插上电源充电时返回 true，供悬浮助手自动展示充能绿色脉冲表情。
 */
@Composable
fun rememberBatteryChargingState(): State<Boolean> {
    val context = LocalContext.current
    val isCharging = remember { mutableStateOf(queryIsCharging(context)) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                isCharging.value = isChargingIntent(intent)
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val stickyIntent = runCatching { context.registerReceiver(receiver, filter) }.getOrNull()
        if (stickyIntent != null) {
            isCharging.value = isChargingIntent(stickyIntent)
        }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    return isCharging
}

private fun queryIsCharging(context: Context): Boolean {
    val sticky = runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()
    return isChargingIntent(sticky)
}

private fun isChargingIntent(intent: Intent?): Boolean {
    if (intent == null) return false
    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
    return plugged != 0 && (
        status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        )
}
