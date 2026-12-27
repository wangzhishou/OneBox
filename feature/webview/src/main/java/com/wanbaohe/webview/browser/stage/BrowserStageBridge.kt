/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.webview.browser.stage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.engine.android.surface.GameSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

@Immutable
data class BrowserStageCardSpec(
    val tabId: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val width: Float,
    val height: Float,
    val rotX: Float,
    val rotY: Float,
    val rotZ: Float,
    val scale: Float = 1f,
    val alpha: Float = 1f,
    val activeGlow: Float = 0f,
    val thumbSlot: Int = -1,
    val accentColor: Color,
)

/**
 * 浏览器 OpenGL ES 3.0 舞台（`browser_stage_3d`）Kotlin ↔ C++ 协议桥。
 */
object BrowserStageProtocol {
    const val GAME_ID = "browser_stage_3d"

    const val CMD_SET_THEME = 256
    const val CMD_SET_STAGE_STATE = 257
    const val CMD_TRIGGER_RIPPLE = 258
    const val CMD_TRIGGER_FOCUS_PULSE = 259
    const val CMD_SET_TAB_CARDS = 260
    const val CMD_SPAWN_DISMISS_MOTES = 261
    const val CMD_UPLOAD_GRAIN_R8 = 262
    const val CMD_UPLOAD_CAUSTIC_R8 = 263
    const val CMD_UPLOAD_THUMB_ATLAS = 264

    const val ATLAS_COLS = 4
    const val ATLAS_ROWS = 3
    const val MAX_ATLAS_SLOTS = ATLAS_COLS * ATLAS_ROWS

    private const val ASSET_GRAIN = "browser/browser_optical_grain_tile.webp"
    private const val ASSET_CAUSTIC = "browser/browser_caustic_lut_atlas.webp"

    fun sendTheme(controller: EngineController, scheme: ColorScheme, isGlass: Boolean) {
        val isDark = scheme.surface.luminance() < 0.5f
        val buf = ByteBuffer.allocate(17 * 4).order(ByteOrder.LITTLE_ENDIAN)
        fun putRgb(c: Color) {
            buf.putFloat(c.red)
            buf.putFloat(c.green)
            buf.putFloat(c.blue)
        }
        putRgb(scheme.primary)
        putRgb(scheme.secondary)
        putRgb(scheme.tertiary)
        putRgb(scheme.surface)
        putRgb(scheme.onSurface)
        buf.putFloat(if (isDark) 1f else 0f)
        buf.putFloat(if (isGlass) 1f else 0f)
        controller.dispatchPayload(CMD_SET_THEME, buf.array())
    }

    fun sendStageState(
        controller: EngineController,
        mode: Float,
        privacy: Boolean,
        timeOfDay: Float,
        tiltX: Float,
        tiltY: Float,
        staticMode: Boolean,
    ) {
        val buf = ByteBuffer.allocate(6 * 4).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(mode.coerceIn(0f, 1f))
        buf.putFloat(if (privacy) 1f else 0f)
        buf.putFloat(timeOfDay.coerceIn(0f, 1f))
        buf.putFloat(tiltX.coerceIn(-1f, 1f))
        buf.putFloat(tiltY.coerceIn(-1f, 1f))
        buf.putFloat(if (staticMode) 1f else 0f)
        controller.dispatchPayload(CMD_SET_STAGE_STATE, buf.array())
    }

    fun triggerRipple(controller: EngineController, normX: Float, normYFromBottom: Float, strength: Float = 1f) {
        val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(normX.coerceIn(0f, 1f))
        buf.putFloat(normYFromBottom.coerceIn(0f, 1f))
        buf.putFloat(strength.coerceIn(0.1f, 1.5f))
        controller.dispatchPayload(CMD_TRIGGER_RIPPLE, buf.array())
    }

    fun triggerFocusPulse(controller: EngineController, strength: Float = 1f) {
        val buf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(strength.coerceIn(0f, 1f))
        controller.dispatchPayload(CMD_TRIGGER_FOCUS_PULSE, buf.array())
    }

    fun sendTabCards(controller: EngineController, cards: List<BrowserStageCardSpec>) {
        val count = cards.size.coerceAtMost(16)
        val buf = ByteBuffer.allocate(4 + count * 16 * 4).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(count)
        for (i in 0 until count) {
            val c = cards[i]
            buf.putFloat(c.x)
            buf.putFloat(c.y)
            buf.putFloat(c.z)
            buf.putFloat(c.width)
            buf.putFloat(c.height)
            buf.putFloat(c.rotX)
            buf.putFloat(c.rotY)
            buf.putFloat(c.rotZ)
            buf.putFloat(c.scale)
            buf.putFloat(c.alpha)
            buf.putFloat(c.activeGlow)
            buf.putFloat(c.thumbSlot.toFloat())
            buf.putFloat(c.accentColor.red)
            buf.putFloat(c.accentColor.green)
            buf.putFloat(c.accentColor.blue)
            buf.putFloat(c.accentColor.alpha)
        }
        controller.dispatchPayload(CMD_SET_TAB_CARDS, buf.array())
    }

    fun spawnDismissMotes(
        controller: EngineController,
        ndcX: Float,
        ndcY: Float,
        vx: Float,
        vy: Float,
        color: Color,
        count: Int = 18,
    ) {
        val buf = ByteBuffer.allocate(7 * 4 + 4).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(ndcX)
        buf.putFloat(ndcY)
        buf.putFloat(vx)
        buf.putFloat(vy)
        buf.putFloat(color.red)
        buf.putFloat(color.green)
        buf.putFloat(color.blue)
        buf.putInt(count.coerceIn(4, 28))
        controller.dispatchPayload(CMD_SPAWN_DISMISS_MOTES, buf.array())
    }

    fun uploadMicroTextures(context: Context, controller: EngineController) {
        decodeAssetToR8(context, ASSET_GRAIN)?.let {
            controller.dispatchPayload(CMD_UPLOAD_GRAIN_R8, it)
        }
        decodeAssetToR8(context, ASSET_CAUSTIC)?.let {
            controller.dispatchPayload(CMD_UPLOAD_CAUSTIC_R8, it)
        }
    }

    /**
     * 把最多 12 张标签缩略图烘焙进 4×3 RGBA 图集上传给 OpenGL ES 3.0，返回 `tabId -> slotIndex` 映射。
     */
    fun uploadThumbnailAtlas(
        controller: EngineController,
        tabIds: List<String>,
        store: BrowserThumbnailStore,
    ): Map<String, Int> {
        val cellW = 256
        val cellH = 384
        val atlasW = cellW * ATLAS_COLS
        val atlasH = cellH * ATLAS_ROWS
        val slotMap = LinkedHashMap<String, Int>()
        val bitmaps = ArrayList<Pair<Int, Bitmap>>()

        for (id in tabIds) {
            if (slotMap.size >= MAX_ATLAS_SLOTS) break
            val bmp = store.get(id) ?: continue
            if (bmp.isRecycled) continue
            val slot = slotMap.size
            slotMap[id] = slot
            bitmaps.add(slot to bmp)
        }
        if (bitmaps.isEmpty()) return emptyMap()

        val atlasBmp = Bitmap.createBitmap(atlasW, atlasH, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(atlasBmp)
            val dst = Rect()
            for ((slot, bmp) in bitmaps) {
                val col = slot % ATLAS_COLS
                val row = slot / ATLAS_COLS
                dst.set(col * cellW, row * cellH, (col + 1) * cellW, (row + 1) * cellH)
                canvas.drawBitmap(bmp, null, dst, null)
            }
            val pixelBytes = atlasW * atlasH * 4
            val payload = ByteArray(16 + pixelBytes)
            ByteBuffer.wrap(payload, 0, 16).order(ByteOrder.LITTLE_ENDIAN).apply {
                putInt(atlasW)
                putInt(atlasH)
                putInt(ATLAS_COLS)
                putInt(ATLAS_ROWS)
            }
            val rgbaBuf = ByteBuffer.wrap(payload, 16, pixelBytes)
            atlasBmp.copyPixelsToBuffer(rgbaBuf)
            controller.dispatchPayload(CMD_UPLOAD_THUMB_ATLAS, payload)
        } finally {
            atlasBmp.recycle()
        }
        return slotMap
    }

    fun currentTimeOfDayNormalized(): Float {
        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60f
        // Map 0..24h smoothly: dawn(6)=0.1, noon(12)=0.5, dusk(18)=0.8, night=0.95
        return when {
            hour < 6f -> 0.95f - (hour / 6f) * 0.10f
            hour < 12f -> 0.10f + ((hour - 6f) / 6f) * 0.40f
            hour < 18f -> 0.50f + ((hour - 12f) / 6f) * 0.30f
            else -> 0.80f + ((hour - 18f) / 6f) * 0.15f
        }.coerceIn(0f, 1f)
    }

    /**
     * 与 `GlBrowserStageRenderer.cpp` (`perspectiveMat4(34°) + zOffset = -2.95`) 1:1 对齐的 3D→2D 屏幕坐标投影，
     * 供 Compose 层在 3D 玻璃卡顶部叠加锐利 Favicon/标题/关闭按钮。
     */
    fun projectCardTopRectToNormalizedScreen(
        card: BrowserStageCardSpec,
        viewportAspect: Float,
    ): ProjectedCardBounds {
        val fovRad = 34.0 * Math.PI / 180.0
        val f = (1.0 / tan(fovRad * 0.5)).toFloat()
        val safeAspect = viewportAspect.coerceAtLeast(0.35f)
        val sx = card.width * card.scale
        val sy = card.height * card.scale
        val cx = cos(card.rotX)
        val sxr = sin(card.rotX)
        val cy = cos(card.rotY)
        val syr = sin(card.rotY)
        val cz = cos(card.rotZ)
        val szr = sin(card.rotZ)

        val r00 = cz * cy
        val r01 = cz * syr * sxr - szr * cx
        val r10 = szr * cy
        val r11 = szr * syr * sxr + cz * cx
        val r20 = -syr
        val r21 = cy * sxr

        fun projectCorner(lx: Float, ly: Float): Pair<Float, Float> {
            val px = lx * sx
            val py = ly * sy
            val wx = r00 * px + r01 * py + card.x
            val wy = r10 * px + r11 * py + card.y
            val wz = r20 * px + r21 * py + (card.z - 2.95f)
            val depth = (-wz).coerceAtLeast(0.2f)
            val ndcX = (wx * (f / safeAspect)) / depth
            val ndcY = (wy * f) / depth
            return ((ndcX + 1f) * 0.5f) to ((1f - ndcY) * 0.5f)
        }

        val (tlX, tlY) = projectCorner(-0.5f, 0.5f)
        val (trX, trY) = projectCorner(0.5f, 0.5f)
        val (blX, blY) = projectCorner(-0.5f, -0.5f)
        val (brX, brY) = projectCorner(0.5f, -0.5f)

        val left = minOf(tlX, blX)
        val right = maxOf(trX, brX)
        val top = minOf(tlY, trY)
        val bottom = maxOf(blY, brY)
        return ProjectedCardBounds(
            left = left,
            top = top,
            width = (right - left).coerceAtLeast(0.05f),
            height = (bottom - top).coerceAtLeast(0.05f),
        )
    }

    private fun decodeAssetToR8(context: Context, path: String): ByteArray? = runCatching {
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        }
        val bmp = context.assets.open(path).use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return@runCatching null
        try {
            val w = bmp.width
            val h = bmp.height
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            val out = ByteArray(8 + w * h)
            ByteBuffer.wrap(out, 0, 8).order(ByteOrder.LITTLE_ENDIAN).apply {
                putInt(w)
                putInt(h)
            }
            for (i in pixels.indices) {
                val argb = pixels[i]
                val r = (argb ushr 16) and 0xFF
                val g = (argb ushr 8) and 0xFF
                val b = argb and 0xFF
                out[8 + i] = ((r * 77 + g * 150 + b * 29) ushr 8).toByte()
            }
            out
        } finally {
            bmp.recycle()
        }
    }.getOrNull()
}

@Immutable
data class ProjectedCardBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

/**
 * 浏览器 OpenGL ES 3.0 光学舞台容器。
 *
 * - [controller] 传 null 表示原生引擎尚未按需创建（起始页/非 3D 标签态），此处不触发引擎初始化；
 * - 微纹理仅在控制器创建后上传一次；仅在 3D 标签画廊激活时挂载 GameSurface。
 */
@Composable
fun BrowserOpticalStageSurface(
    controller: EngineController?,
    isActive: Boolean,
    mode: Float,
    privacyMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val settings = LocalSettingsState.current
    val scheme = MaterialTheme.colorScheme
    val lifecycleOwner = LocalLifecycleOwner.current

    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }
    val timeOfDay = remember { BrowserStageProtocol.currentTimeOfDayNormalized() }

    // 仅舞台激活时注册低频陀螺仪/重力视差
    DisposableEffect(context, isActive) {
        if (!isActive) {
            tiltX = 0f
            tiltY = 0f
            return@DisposableEffect onDispose { }
        }
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val gravity = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sm == null || gravity == null) {
            return@DisposableEffect onDispose { }
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val gx = (event.values[0] / 9.81f).coerceIn(-1f, 1f)
                val gy = ((event.values[1] - 5.0f) / 9.81f).coerceIn(-1f, 1f)
                tiltX += (gx - tiltX) * 0.14f
                tiltY += (gy - tiltY) * 0.14f
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sm.registerListener(listener, gravity, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }

    // 生命周期与可见性联动暂停，网页浏览/切后台时 0% GL GPU 占用
    DisposableEffect(lifecycleOwner, controller, isActive) {
        val ctrl = controller
        if (ctrl == null) {
            onDispose { }
        } else {
            ctrl.setPaused(!isActive)
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> ctrl.setPaused(!isActive)
                    Lifecycle.Event.ON_PAUSE -> ctrl.setPaused(true)
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                ctrl.setPaused(true)
            }
        }
    }

    LaunchedEffect(controller) {
        val ctrl = controller ?: return@LaunchedEffect
        withContext(Dispatchers.IO) {
            BrowserStageProtocol.uploadMicroTextures(context, ctrl)
        }
    }

    LaunchedEffect(controller, scheme, settings.isGlassAlphaEnabled) {
        val ctrl = controller ?: return@LaunchedEffect
        BrowserStageProtocol.sendTheme(ctrl, scheme, isGlass = settings.isGlassAlphaEnabled)
    }

    LaunchedEffect(controller, mode, privacyMode, timeOfDay, tiltX, tiltY) {
        val ctrl = controller ?: return@LaunchedEffect
        BrowserStageProtocol.sendStageState(
            controller = ctrl,
            mode = mode,
            privacy = privacyMode,
            timeOfDay = timeOfDay,
            tiltX = tiltX,
            tiltY = tiltY,
            staticMode = false,
        )
    }

    if (isActive && controller != null) {
        GameSurface(
            controller = controller,
            modifier = modifier.fillMaxSize(),
            onSnapshot = {},
            translucent = true,
            hapticsStrength = 0,
            handleTouchInView = false,
        )
    }
}
