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
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.core.ui.widget.glass

import android.content.Context
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.t8rin.imagetoolbox.core.settings.domain.model.GradientBackgroundStyle
import kotlin.math.abs

/**
 * 判断该渐变风格在 Android 13+ 上是否启用 AGSL 3D 光影渲染。
 * 低版本（API < 33）由调用方自动回落至静态 MeshGradientLayer。
 */
internal fun supportsSculpted3DShader(style: GradientBackgroundStyle): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && when (style) {
        GradientBackgroundStyle.Aurora,
        GradientBackgroundStyle.PrismFlow,
        GradientBackgroundStyle.Ethereal,
        GradientBackgroundStyle.AlpineMist -> true
        else -> false
    }

/**
 * AGSL 3D 光影背景层（Android 13+）。
 *
 * 直接运行在 Compose/Skia 同一 GPU 渲染管线内：
 * - 零额外渲染线程、零独立 EGL 上下文、零全屏离屏帧缓冲；
 * - 原生进入 [GlassBackdropFrame] 的 `layerBackdrop`，完美配合液态玻璃模糊与折射；
 * - 曲面法线使用解析求导（单次高度场计算，比 5 点中心差分减少约 3 倍三角函数指令）；
 * - 静止零重绘，倾斜时仅在绘制阶段更新 2 个倾角 uniform（≤ 30Hz 节流、0 重组）。
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
internal fun Sculpted3DBackgroundLayer(
    style: GradientBackgroundStyle,
    scheme: ColorScheme,
    surfaceColor: Color,
    isDark: Boolean,
    opacity: Float,
    modifier: Modifier = Modifier,
) {
    val tiltState = rememberDeviceTiltParallax()
    val shader = remember(style) {
        RuntimeShader(shaderSourceFor(style))
    }
    val nativePaint = remember(shader) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = shader
        }
    }
    val primaryColor = scheme.primary
    val secondaryColor = scheme.secondary
    val tertiaryColor = scheme.tertiary
    val silkPalette = remember(
        style,
        isDark,
        primaryColor,
        secondaryColor,
        tertiaryColor,
    ) {
        when (style) {
            GradientBackgroundStyle.Ethereal -> buildEtherealSoftPalette(
                isDark = isDark,
                primary = primaryColor,
                secondary = secondaryColor,
                tertiary = tertiaryColor,
            )
            GradientBackgroundStyle.AlpineMist -> buildEtherealSilkPalette(
                isDark = isDark,
                primary = primaryColor,
                secondary = secondaryColor,
                tertiary = tertiaryColor,
            )
            else -> null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val width = size.width.coerceAtLeast(1f)
                val height = size.height.coerceAtLeast(1f)
                val darkFlag = if (isDark) 1f else 0f
                val clampedOpacity = opacity.coerceIn(0f, 1f)

                // 静态 uniform 仅在尺寸/主题色/深浅色变化时写入一次，避免每次视差重绘重复 JNI 赋值。
                shader.setFloatUniform("uResolution", width, height)
                shader.setFloatUniform("uIsDark", darkFlag)
                shader.setFloatUniform("uOpacity", clampedOpacity)
                shader.setFloatUniform(
                    "uSurface",
                    surfaceColor.red,
                    surfaceColor.green,
                    surfaceColor.blue,
                )
                if (silkPalette != null) {
                    shader.setFloatUniform(
                        "uPrimary",
                        silkPalette.main.red,
                        silkPalette.main.green,
                        silkPalette.main.blue,
                    )
                    shader.setFloatUniform(
                        "uSecondary",
                        silkPalette.flow.red,
                        silkPalette.flow.green,
                        silkPalette.flow.blue,
                    )
                    shader.setFloatUniform(
                        "uTertiary",
                        silkPalette.accent.red,
                        silkPalette.accent.green,
                        silkPalette.accent.blue,
                    )
                }

                onDrawBehind {
                    // 仅在绘制阶段读取倾角状态：倾斜时完全跳过组合与布局，0 重组。
                    val tilt = tiltState.value
                    shader.setFloatUniform("uTilt", tilt.x, tilt.y)
                    // 通知 RecordingCanvas 捕获最新 uniform 快照。
                    nativePaint.shader = shader
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawRect(0f, 0f, width, height, nativePaint)
                    }
                }
            },
    )
}

// ══════════════════════════════════════════════════════════════
//  进程级共享重力视差追踪器（单传感器实例、前台激活、静止零重绘）
// ══════════════════════════════════════════════════════════════

@Composable
private fun rememberDeviceTiltParallax(): State<Offset> {
    val context = LocalContext.current.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(context, lifecycleOwner) {
        var subscribed = false

        fun updateSubscription(active: Boolean) {
            if (active && !subscribed) {
                subscribed = true
                DeviceTiltTracker.acquire(context)
            } else if (!active && subscribed) {
                subscribed = false
                DeviceTiltTracker.release()
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> updateSubscription(true)
                Lifecycle.Event.ON_PAUSE -> updateSubscription(false)
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            updateSubscription(true)
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            updateSubscription(false)
        }
    }

    return DeviceTiltTracker.tilt
}

private object DeviceTiltTracker : SensorEventListener {
    private val _tilt = mutableStateOf(Offset.Zero)
    val tilt: State<Offset> = _tilt

    private var refCount = 0
    private var sensorManager: SensorManager? = null
    private var activeSensor: Sensor? = null

    private var hasBaseline = false
    private var baseX = 0f
    private var baseY = 0f
    private var smoothX = 0f
    private var smoothY = 0f
    private var lastEmittedX = 0f
    private var lastEmittedY = 0f
    private var lastSampleNanos = 0L
    private var lastEmitNanos = 0L

    // 防部分 OEM 机型 SENSOR_DELAY_UI 实际高频回调（100–200Hz）导致主线程与液态玻璃高频重算。
    private const val MIN_SAMPLE_INTERVAL_NS = 16_000_000L
    private const val MIN_EMIT_INTERVAL_NS = 33_000_000L

    // 约 0.7° 死区：设备平放或稳握时完全不写 State，保证静止 0 重绘。
    private const val DEAD_ZONE = 0.008f
    private const val SMOOTH_ALPHA = 0.14f
    private const val BASELINE_DRIFT = 0.008f
    private const val MAX_TILT_ACCEL = 4.2f

    fun acquire(appContext: Context) {
        refCount++
        if (refCount > 1) return

        val manager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val sensor = manager.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: return

        sensorManager = manager
        activeSensor = sensor
        hasBaseline = false
        lastSampleNanos = 0L
        lastEmitNanos = 0L
        manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    fun release() {
        if (refCount <= 0) return
        refCount--
        if (refCount > 0) return

        sensorManager?.unregisterListener(this)
        sensorManager = null
        activeSensor = null
        hasBaseline = false
        smoothX = 0f
        smoothY = 0f
        lastEmittedX = 0f
        lastEmittedY = 0f
        lastSampleNanos = 0L
        lastEmitNanos = 0L
        if (_tilt.value != Offset.Zero) {
            _tilt.value = Offset.Zero
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val now = event.timestamp
        if (lastSampleNanos != 0L && now - lastSampleNanos < MIN_SAMPLE_INTERVAL_NS) return
        lastSampleNanos = now

        val gx = event.values[0]
        val gy = event.values[1]
        if (!hasBaseline) {
            baseX = gx
            baseY = gy
            hasBaseline = true
            return
        }

        // 缓慢跟踪自然握持姿态基准，无论平放或 45° 手持都以当前姿态为中心。
        baseX += (gx - baseX) * BASELINE_DRIFT
        baseY += (gy - baseY) * BASELINE_DRIFT

        val targetX = (-(gx - baseX) / MAX_TILT_ACCEL).coerceIn(-1f, 1f)
        val targetY = ((gy - baseY) / MAX_TILT_ACCEL).coerceIn(-1f, 1f)

        smoothX += (targetX - smoothX) * SMOOTH_ALPHA
        smoothY += (targetY - smoothY) * SMOOTH_ALPHA

        if (now - lastEmitNanos < MIN_EMIT_INTERVAL_NS) return
        if (abs(smoothX - lastEmittedX) >= DEAD_ZONE || abs(smoothY - lastEmittedY) >= DEAD_ZONE) {
            lastEmitNanos = now
            lastEmittedX = smoothX
            lastEmittedY = smoothY
            _tilt.value = Offset(smoothX, smoothY)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

// ══════════════════════════════════════════════════════════════
//  AGSL 3D 光学着色器源码
// ══════════════════════════════════════════════════════════════

private fun shaderSourceFor(style: GradientBackgroundStyle): String = when (style) {
    GradientBackgroundStyle.Aurora -> AURORA_3D_SHADER
    GradientBackgroundStyle.PrismFlow -> PRISM_FLOW_3D_SHADER
    GradientBackgroundStyle.Ethereal -> ETHEREAL_SILK_3D_SHADER
    GradientBackgroundStyle.AlpineMist -> ALPINE_MIST_SHADER
    else -> error("Unsupported 3D shader style: $style")
}

/**
 * 极光（Aurora）— 3D 体积光帘（Volumetric Aurora Curtains）
 *
 * 三层不同景深的 3D 弧形极光帷幕 + 透视边缘光学加厚（切向掠射增亮）+
 * 垂直磁力线柱状纹理 + 高度驱动光谱色散（翡翠青 → 冰川蓝 → 高空紫玫）。
 */
private const val AURORA_3D_SHADER = """
uniform float2 uResolution;
uniform float2 uTilt;
uniform float uIsDark;
uniform float uOpacity;
uniform float3 uSurface;

float hash12(float2 p) {
    float3 p3 = fract(float3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float noise1D(float x) {
    float i = floor(x);
    float f = fract(x);
    float u = f * f * (3.0 - 2.0 * f);
    float a = fract(sin(i * 127.1) * 43758.5453);
    float b = fract(sin((i + 1.0) * 127.1) * 43758.5453);
    return mix(a, b, u);
}

// 单层 3D 体积极光帘：沿水平弧线计算高度与垂直磁力柱纹理，并在曲率切向掠射处自然加厚增亮。
float4 auroraCurtain(float2 p, float depth, float phase, float yOffset, float scaleX, float heightSpan, float isDark) {
    // 远近景深视差（近层位移更大）
    float parallax = 1.0 / depth;
    float2 q = p + float2(uTilt.x * 0.16, -uTilt.y * 0.11) * parallax;

    float x = q.x * scaleX + phase;
    float a1 = x * 1.45 + 0.6;
    float a2 = x * 2.85 - 1.2 + phase;
    // 3D 丝带主脊曲线及其斜率（斜率小代表侧面切入视线，光学路径更长、更通透立体）
    float wave = 0.20 * sin(a1) + 0.11 * sin(a2) + 0.05 * cos(x * 4.30 + 0.4);

    // 高度坐标 h：0 位于光帘明亮底边，>0 向上升腾消散；远离光帘区域提前返回跳过纹理计算
    float h = (q.y - (yOffset + wave)) / heightSpan;
    if (h < -0.18 || h > 2.60) {
        return float4(0.0);
    }

    float slope = 0.29 * cos(a1) + 0.31 * cos(a2);

    // 真实极光垂向包络：底部收束锐利、顶部轻盈拖尾
    float bottomEdge = smoothstep(-0.18, 0.16, h);
    float upperTail = exp(-max(h, 0.0) * 2.35);
    float verticalProfile = bottomEdge * upperTail;

    // 沿磁力线微微倾斜的垂直光柱条纹
    float rayCoord = x * 5.2 + h * 0.45 + sin(x * 1.9) * 0.8;
    float rays = 0.62
               + 0.24 * noise1D(rayCoord * 2.3)
               + 0.14 * sin(rayCoord * 5.5 + phase * 3.0);

    // 光学折面厚度感：曲面转折处柔和聚光
    float foldGlow = 0.72 + 0.42 / (1.0 + slope * slope * 2.4);
    float density = verticalProfile * rays * foldGlow * (1.15 / (0.45 + depth * 0.55));

    // 高度光谱色散：底缘翡翠青 → 中段极光青蓝 → 顶冠星云紫玫
    float tMid = smoothstep(0.06, 0.52, h);
    float tTop = smoothstep(0.40, 1.15, h);

    float3 cLow = mix(float3(0.18, 0.86, 0.76), float3(0.14, 0.96, 0.72), isDark);
    float3 cMid = mix(float3(0.32, 0.72, 0.98), float3(0.16, 0.68, 0.96), isDark);
    float3 cTop = mix(float3(0.68, 0.48, 0.96), float3(0.64, 0.34, 0.96), isDark);
    float3 cCrown = mix(float3(0.92, 0.52, 0.84), float3(0.88, 0.30, 0.72), isDark);

    float3 col = mix(cLow, cMid, tMid);
    col = mix(col, cTop, tTop * 0.85);
    col = mix(col, cCrown, smoothstep(0.75, 1.35, h) * 0.45);

    // 底缘加一丝高光脊线，增强 3D 体积悬浮边界感
    float rimD = (h - 0.08) * 6.0;
    float rimLine = exp(-rimD * rimD) * 0.35 * rays;
    col += mix(float3(0.16, 0.22, 0.24), float3(0.24, 0.42, 0.38), isDark) * rimLine;

    return float4(col, clamp(density, 0.0, 1.0));
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / uResolution;
    float aspect = clamp(uResolution.x / max(uResolution.y, 1.0), 0.48, 1.85);
    // 竖屏适当展宽水平视窗，保证手机全屏与横向预览卡都能看到完整的 3D S 形光帘折弯。
    float2 p = float2((uv.x - 0.5) * max(aspect, 0.92), 0.5 - uv.y);

    // 1. 3D 穹顶基底氛围（深色北极夜空 / 浅色冰川晨雾）
    float skyGrad = clamp(uv.y, 0.0, 1.0);
    float3 darkSky = mix(
        mix(float3(0.028, 0.045, 0.105), uSurface, 0.28),
        mix(float3(0.048, 0.095, 0.175), uSurface, 0.35),
        smoothstep(0.0, 0.72, skyGrad)
    );
    darkSky = mix(darkSky, float3(0.032, 0.055, 0.115), smoothstep(0.68, 1.0, skyGrad));

    float3 lightSky = mix(
        mix(uSurface, float3(0.935, 0.968, 0.996), 0.52),
        mix(uSurface, float3(0.968, 0.952, 0.994), 0.46),
        smoothstep(0.0, 0.65, skyGrad)
    );
    lightSky = mix(lightSky, mix(uSurface, float3(0.945, 0.984, 0.978), 0.45), smoothstep(0.55, 1.0, skyGrad));

    float3 col = mix(lightSky, darkSky, uIsDark);

    // 2. 深色穹顶微弱高空星尘（放在极光帘后方，形成前后景深；用精细等比网格防止竖屏发虚成大圆点）
    if (uIsDark > 0.5) {
        float2 starUv = (fragCoord / max(min(uResolution.x, uResolution.y), 1.0)) + uTilt * 0.02;
        float2 starGrid = starUv * 54.0;
        float2 starCell = floor(starGrid);
        float2 starFrac = fract(starGrid) - 0.5;
        float rnd = hash12(starCell);
        if (rnd > 0.972) {
            float2 jitter = float2(hash12(starCell + 13.7), hash12(starCell + 29.3)) - 0.5;
            float d = length(starFrac - jitter * 0.45);
            float star = exp(-d * d * 180.0) * smoothstep(0.972, 1.0, rnd);
            float zenithMask = smoothstep(-0.35, 0.35, p.y);
            col += float3(0.78, 0.88, 1.0) * star * 0.36 * zenithMask;
        }
    }

    // 3. 由远到近叠加三层 3D 体积光帘
    float4 farCurtain  = auroraCurtain(p, 2.20, 0.40,  0.08, 1.55, 0.42, uIsDark);
    float4 midCurtain  = auroraCurtain(p, 1.45, 2.15, -0.06, 1.85, 0.38, uIsDark);
    float4 nearCurtain = auroraCurtain(p, 1.00, 4.05, -0.22, 1.35, 0.34, uIsDark);

    if (uIsDark > 0.5) {
        // 深色：光学自发光体积合成 + 空气散射辉光
        col += farCurtain.rgb  * farCurtain.a  * 0.32;
        col += midCurtain.rgb  * midCurtain.a  * 0.44;
        col += nearCurtain.rgb * nearCurtain.a * 0.38;

        // 柔和的底部环境散射回光
        float by = p.y + 0.34;
        float bounce = exp(-by * by * 6.0) * 0.14;
        col += float3(0.10, 0.46, 0.48) * bounce;
        // 电影感柔和肩部压缩，避免高光过曝抢文字
        col = col / (1.0 + col * 0.32);
    } else {
        // 浅色：半透明水彩棱镜极光纱幕，保持高明度通透不发灰
        col = mix(col, farCurtain.rgb,  farCurtain.a  * 0.20);
        col = mix(col, midCurtain.rgb,  midCurtain.a  * 0.26);
        col = mix(col, nearCurtain.rgb, nearCurtain.a * 0.22);

        // 浅色顶脊珠光提亮，塑造空气立体层
        float crest = clamp((midCurtain.a + nearCurtain.a) * 0.5, 0.0, 1.0);
        col += float3(0.055, 0.062, 0.072) * crest * (1.0 - crest) * 2.2;
    }

    // 4. 8-bit 微抖动消除暗部色带
    float dither = (hash12(fragCoord) - 0.5) / 255.0;
    col = clamp(col + dither, 0.0, 1.0);

    return half4(half3(col * uOpacity), half(uOpacity));
}
"""

/**
 * 流光溢彩（PrismFlow）— 3D 雕塑液态棱镜折浪
 *
 * 单次解析求导 3D 曲面高度场 + 精确法线 N →
 * 双瓣 Blinn-Phong 玻璃高光脊 + 菲涅尔边缘折射 + 薄膜干涉虹彩 + 折谷环境光遮蔽（AO）。
 */
private const val PRISM_FLOW_3D_SHADER = """
uniform float2 uResolution;
uniform float2 uTilt;
uniform float uIsDark;
uniform float uOpacity;
uniform float3 uSurface;

float hash12(float2 p) {
    float3 p3 = fract(float3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

// 薄膜干涉棱镜调色板（冰蓝 → 薄荷青 → 薰衣草 → 珊瑚粉 → 暖香槟金，顺滑零脏灰）
float3 prismPalette(float t, float isDark) {
    float a = fract(t) * 6.2831853;
    float3 darkCol = float3(
        0.34 + 0.28 * cos(a + 0.25),
        0.32 + 0.26 * cos(a + 2.25),
        0.48 + 0.30 * cos(a + 4.15)
    );
    float3 lightCol = float3(
        0.84 + 0.13 * cos(a + 0.20),
        0.85 + 0.12 * cos(a + 2.20),
        0.92 + 0.07 * cos(a + 4.15)
    );
    return mix(lightCol, darkCol, isDark);
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / uResolution;
    float aspect = clamp(uResolution.x / max(uResolution.y, 1.0), 0.48, 1.85);
    float2 p = float2((uv.x - 0.5) * max(aspect, 0.88), 0.5 - uv.y);

    // 1. 单次评估 3D 高度场并解析求偏导（无需 5 点差分，减少约 3 倍三角函数指令）
    float2 q = p + float2(uTilt.x * 0.10, -uTilt.y * 0.08);

    float a1 = q.y * 2.4 - q.x * 1.1;
    float cosA1 = cos(a1);
    float u1 = q.x * 2.15 + q.y * 1.45 + 0.35 * sin(a1);
    float w1 = sin(u1) * 0.52 + sin(u1 * 2.0 - 0.7) * 0.14;
    float dw1du1 = cos(u1) * 0.52 + cos(u1 * 2.0 - 0.7) * 0.28;
    float du1dx = 2.15 - 0.385 * cosA1;
    float du1dy = 1.45 + 0.84 * cosA1;

    float a2 = q.x * 2.1 + q.y * 0.9;
    float sinA2 = sin(a2);
    float u2 = -q.x * 1.65 + q.y * 2.35 + 0.38 * cos(a2);
    float w2 = sin(u2 + 1.1) * 0.36 + cos(u2 * 1.7 + 0.4) * 0.10;
    float dw2du2 = cos(u2 + 1.1) * 0.36 - sin(u2 * 1.7 + 0.4) * 0.17;
    float du2dx = -1.65 - 0.798 * sinA2;
    float du2dy =  2.35 - 0.342 * sinA2;

    float h = w1 * 0.62 + w2 * 0.44 - 0.22 * dot(q, q);
    float phase = u1 * 0.42 - u2 * 0.26 + h * 0.85;

    float dHx = 0.62 * dw1du1 * du1dx + 0.44 * dw2du2 * du2dx - 0.44 * q.x;
    float dHy = 0.62 * dw1du1 * du1dy + 0.44 * dw2du2 * du2dy - 0.44 * q.y;
    float3 N = normalize(float3(-dHx * 0.68, -dHy * 0.68, 1.0));

    // 2. 视线与动态双光源（随手机轻倾，3D 脊线高光真实滑动）
    float3 V = normalize(float3(-p.x * 0.28 + uTilt.x * 0.32, -p.y * 0.28 + uTilt.y * 0.32, 1.0));
    float3 L1 = normalize(float3(-0.48 + uTilt.x * 0.45, 0.62 + uTilt.y * 0.38, 0.78));
    float3 L2 = normalize(float3(0.65 - uTilt.x * 0.30, -0.45 - uTilt.y * 0.25, 0.62));

    // 3. 3D 材质光照：包裹次表面漫反射 + 双瓣玻璃高光 + 菲涅尔边缘折射 + 折谷 AO
    float diff1 = clamp((dot(N, L1) + 0.52) / 1.52, 0.0, 1.0);
    float diff2 = clamp((dot(N, L2) + 0.35) / 1.35, 0.0, 1.0);

    float3 H1 = normalize(L1 + V);
    float3 H2 = normalize(L2 + V);
    float ndh1 = max(dot(N, H1), 0.0);
    float ndh2 = max(dot(N, H2), 0.0);

    float satinSpec = pow(max(ndh1, 0.0001), 14.0) * 0.45 + pow(max(ndh2, 0.0001), 18.0) * 0.24;
    float glassCrest = pow(max(ndh1, 0.0001), 60.0) * 0.62;

    float ndv = clamp(dot(N, V), 0.0, 1.0);
    float fresnel = pow(max(1.0 - ndv, 0.0001), 2.6);

    // 折谷环境光遮蔽：谷底柔和沉降、波峰通透挺立
    float foldAO = smoothstep(-0.85, 0.65, h) * 0.55 + 0.45;

    // 薄膜干涉色散相位：与视角夹角联动，形成 3D 彩虹玻璃质感
    float iridPhase = phase * 0.24 + (1.0 - ndv) * 0.58 + p.x * 0.16;
    float3 iridColor = prismPalette(iridPhase, uIsDark);
    float3 rimColor  = prismPalette(iridPhase + 0.22, uIsDark);

    float3 col;
    if (uIsDark > 0.5) {
        float3 obsidian = mix(float3(0.036, 0.040, 0.082), uSurface, 0.35);
        col = mix(obsidian, iridColor, (0.28 + 0.52 * diff1) * foldAO);
        col += rimColor * (fresnel * 0.52 + diff2 * 0.14);
        col += mix(float3(0.76, 0.88, 1.0), rimColor, 0.35) * satinSpec * 0.48;
        col += float3(0.92, 0.96, 1.0) * glassCrest * 0.42;
        // 顶部与底部微压，护住状态栏和导航栏
        col *= 0.88 + 0.12 * smoothstep(0.0, 0.22, uv.y) * smoothstep(1.0, 0.78, uv.y);
    } else {
        float3 pearlBase = mix(uSurface, float3(0.985, 0.978, 0.996), 0.55);
        // 折谷微微染上冷暖琉璃影，波峰由白瓷珠光高光挑起立体感
        float valleyTint = (1.0 - foldAO) * 0.52 + (1.0 - diff1) * 0.34;
        col = mix(pearlBase, iridColor, clamp(0.36 + valleyTint * 0.62, 0.0, 0.88));
        col = mix(col, rimColor, fresnel * 0.44);
        // 亮色雕塑高光脊：让 3D 波峰像透亮水晶丝带一样立体跳出
        col = mix(col, float3(1.0, 0.996, 1.0), clamp(satinSpec * 0.52 + glassCrest * 0.72, 0.0, 0.84));
    }

    float dither = (hash12(fragCoord) - 0.5) / 255.0;
    col = clamp(col + dither, 0.0, 1.0);

    return half4(half3(col * uOpacity), half(uOpacity));
}
"""

// ══════════════════════════════════════════════════════════════
//  丝雾（Ethereal）暗/亮双色 HSL 调色板（规避 M3 暗色 Tone 80 发灰泛白）
// ══════════════════════════════════════════════════════════════

internal data class EtherealSilkPalette(
    val main: Color,
    val flow: Color,
    val accent: Color,
)

internal fun buildEtherealSilkPalette(
    isDark: Boolean,
    primary: Color,
    secondary: Color,
    tertiary: Color,
): EtherealSilkPalette {
    val pHsl = FloatArray(3).also { ColorUtils.colorToHSL(primary.toArgb(), it) }
    val sHsl = FloatArray(3).also { ColorUtils.colorToHSL(secondary.toArgb(), it) }
    val tHsl = FloatArray(3).also { ColorUtils.colorToHSL(tertiary.toArgb(), it) }

    // 极低饱和中性主题回落到清透冰蓝-薄荷-薰衣草三色组，保持高通透度不发灰。
    val isNeutral = pHsl[1] < 0.10f
    val baseHue = if (isNeutral) 204f else pHsl[0]
    val baseSat = if (isNeutral) 0.58f else pHsl[1]

    fun pickDistinctHue(candidate: FloatArray, fallbackOffset: Float, minDist: Float, maxDist: Float): Float {
        if (candidate[1] < 0.12f) return (baseHue + fallbackOffset + 360f) % 360f
        val diff = abs((candidate[0] - baseHue) % 360f).let { if (it > 180f) 360f - it else it }
        return if (diff in minDist..maxDist) candidate[0] else (baseHue + fallbackOffset + 360f) % 360f
    }

    // 刻意拉出清透多色相呼吸感（如默认蓝 → 冰川蓝 + 薄荷青 + 空气薰衣草），避免同色系发闷糊成一片
    val coolHue = pickDistinctHue(sHsl, fallbackOffset = -42f, minDist = 26f, maxDist = 78f)
    val dreamHue = pickDistinctHue(tHsl, fallbackOffset = 58f, minDist = 34f, maxDist = 110f)

    fun silkColor(hue: Float, satFloor: Float, satCeil: Float, lightness: Float): Color {
        val sat = (baseSat * 1.15f).coerceIn(satFloor, satCeil)
        return Color(ColorUtils.HSLToColor(floatArrayOf((hue % 360f + 360f) % 360f, sat, lightness)))
    }

    return if (isDark) {
        // 暗色模式：通透宝石发光丝带（高纯度、适中明度），与深黑曜石底面及暗色卡片清晰分层
        EtherealSilkPalette(
            main = silkColor(baseHue, satFloor = 0.54f, satCeil = 0.80f, lightness = 0.44f),
            flow = silkColor(coolHue, satFloor = 0.58f, satCeil = 0.84f, lightness = 0.48f),
            accent = silkColor(dreamHue, satFloor = 0.54f, satCeil = 0.80f, lightness = 0.50f),
        )
    } else {
        // 亮色模式：极光级高纯度水晶色带，以低不透明度（0.16~0.26）轻叠纯白瓷底，
        // 保证背景明度始终高于浅色卡片，让卡片四周圆角边界极其清晰分明。
        EtherealSilkPalette(
            main = silkColor(baseHue, satFloor = 0.72f, satCeil = 0.92f, lightness = 0.58f),
            flow = silkColor(coolHue, satFloor = 0.76f, satCeil = 0.94f, lightness = 0.56f),
            accent = silkColor(dreamHue, satFloor = 0.70f, satCeil = 0.90f, lightness = 0.64f),
        )
    }
}

internal fun buildEtherealSoftPalette(
    isDark: Boolean,
    primary: Color,
    secondary: Color,
    tertiary: Color,
): EtherealSilkPalette {
    val pHsl = FloatArray(3).also { ColorUtils.colorToHSL(primary.toArgb(), it) }
    val sHsl = FloatArray(3).also { ColorUtils.colorToHSL(secondary.toArgb(), it) }
    val tHsl = FloatArray(3).also { ColorUtils.colorToHSL(tertiary.toArgb(), it) }

    val isNeutral = pHsl[1] < 0.10f
    val baseHue = if (isNeutral) 204f else pHsl[0]
    val baseSat = if (isNeutral) 0.52f else pHsl[1]

    fun pickDistinctHue(candidate: FloatArray, fallbackOffset: Float, minDist: Float, maxDist: Float): Float {
        if (candidate[1] < 0.12f) return (baseHue + fallbackOffset + 360f) % 360f
        val diff = abs((candidate[0] - baseHue) % 360f).let { if (it > 180f) 360f - it else it }
        return if (diff in minDist..maxDist) candidate[0] else (baseHue + fallbackOffset + 360f) % 360f
    }

    val coolHue = pickDistinctHue(sHsl, fallbackOffset = -42f, minDist = 26f, maxDist = 78f)
    val dreamHue = pickDistinctHue(tHsl, fallbackOffset = 58f, minDist = 34f, maxDist = 110f)

    fun hslColor(hue: Float, sat: Float, lightness: Float): Color {
        val h = (hue % 360f + 360f) % 360f
        return Color(ColorUtils.HSLToColor(floatArrayOf(h, sat.coerceIn(0f, 1f), lightness.coerceIn(0f, 1f))))
    }

    // 感知亮度 + 饱和度双约束：
    // 浅色抬升蓝/紫/红等偏暗色相至统一轻雾区间（不压暗黄/绿免发脏）；暗色压平黄/青高亮色相、托住深色相，全色相统一极淡。
    fun normalizedMistColor(
        hue: Float,
        satFloor: Float,
        satCeil: Float,
        baseLightness: Float,
        minLuminance: Float,
        maxLuminance: Float,
    ): Color {
        val sat = (baseSat * 1.02f).coerceIn(satFloor, satCeil)
        val initial = hslColor(hue, sat, baseLightness)
        val initialLum = ColorUtils.calculateLuminance(initial.toArgb()).toFloat()
        if (initialLum in minLuminance..maxLuminance) return initial

        val targetLum = initialLum.coerceIn(minLuminance, maxLuminance)
        var low = if (initialLum < targetLum) baseLightness else 0.08f
        var high = if (initialLum < targetLum) 0.94f else baseLightness
        var best = initial
        repeat(8) {
            val mid = (low + high) * 0.5f
            val candidate = hslColor(hue, sat, mid)
            val lum = ColorUtils.calculateLuminance(candidate.toArgb()).toFloat()
            best = candidate
            if (lum < targetLum) {
                low = mid
            } else {
                high = mid
            }
        }
        return best
    }

    return if (isDark) {
        EtherealSilkPalette(
            main = normalizedMistColor(
                hue = baseHue,
                satFloor = 0.48f,
                satCeil = 0.68f,
                baseLightness = 0.42f,
                minLuminance = 0.10f,
                maxLuminance = 0.22f,
            ),
            flow = normalizedMistColor(
                hue = coolHue,
                satFloor = 0.50f,
                satCeil = 0.72f,
                baseLightness = 0.44f,
                minLuminance = 0.11f,
                maxLuminance = 0.24f,
            ),
            accent = normalizedMistColor(
                hue = dreamHue,
                satFloor = 0.46f,
                satCeil = 0.66f,
                baseLightness = 0.46f,
                minLuminance = 0.11f,
                maxLuminance = 0.24f,
            ),
        )
    } else {
        EtherealSilkPalette(
            main = normalizedMistColor(
                hue = baseHue,
                satFloor = 0.54f,
                satCeil = 0.72f,
                baseLightness = 0.65f,
                minLuminance = 0.40f,
                maxLuminance = 0.74f,
            ),
            flow = normalizedMistColor(
                hue = coolHue,
                satFloor = 0.58f,
                satCeil = 0.76f,
                baseLightness = 0.64f,
                minLuminance = 0.42f,
                maxLuminance = 0.76f,
            ),
            accent = normalizedMistColor(
                hue = dreamHue,
                satFloor = 0.52f,
                satCeil = 0.70f,
                baseLightness = 0.68f,
                minLuminance = 0.44f,
                maxLuminance = 0.78f,
            ),
        )
    }
}

/**
 * 丝雾（Ethereal）— 默认背景：极淡薄雾 3D 丝绸光带（Sculpted 3D Silk Ribbons）
 *
 * - 全色相经感知亮度与饱和度双约束，无论何种主题色都保持克制、通透的极淡薄雾；
 * - 左上角叠加平滑留白衰减，护住状态栏左侧与返回键呼吸感；
 * - 亮色守住纯白瓷底、暗色守住深黑曜石底，让卡片轮廓始终清晰分明。
 */
private const val ETHEREAL_SILK_3D_SHADER = """
uniform float2 uResolution;
uniform float2 uTilt;
uniform float uIsDark;
uniform float uOpacity;
uniform float3 uSurface;
uniform float3 uPrimary;
uniform float3 uSecondary;
uniform float3 uTertiary;

float hash12(float2 p) {
    float3 p3 = fract(float3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

// 单条 3D 悬浮丝绸光带：返回 (rgb 丝绸光色, a 立体包络密度)
// 结合 3D 曲面斜率光学加厚（转折处丝绸折叠变厚发光）+ 顶部柔和珠光高光脊。
float4 silkRibbon(
    float2 p,
    float depth,
    float yCenter,
    float amp,
    float freq,
    float phase,
    float tiltSlope,
    float halfWidth,
    float3 colEdge,
    float3 colCore,
    float isDark
) {
    float parallax = 1.0 / depth;
    float2 q = p + float2(uTilt.x * 0.14, -uTilt.y * 0.09) * parallax;

    float x = q.x * freq + phase;
    float curve = amp * sin(x)
                + amp * 0.42 * sin(x * 1.92 - 0.85)
                + q.x * tiltSlope;
    float dCurve = amp * freq * cos(x)
                 + amp * 0.42 * freq * 1.92 * cos(x * 1.92 - 0.85)
                 + tiltSlope;

    // 丝带中心垂直距（经曲面法线投影修正宽度，呈现真实 3D 拧转丝绸宽窄变化）
    float dist = (q.y - (yCenter + curve)) / (halfWidth * (0.82 + 0.34 / (1.0 + dCurve * dCurve * 1.8)));
    if (abs(dist) > 2.6) {
        return float4(0.0);
    }

    // 丝绸横截面：中心柔润、两侧呈非对称飘逸薄雾拖尾（上缘微锐、下缘轻散）
    float asym = dist < 0.0 ? dist * 0.88 : dist * 1.18;
    float body = exp(-asym * asym * 1.65);

    // 3D 丝绸褶皱表面法线近似与高光脊线（沿丝带中心偏上亮起一道柔滑缎面高光）
    float ridgePos = dist - 0.18 + uTilt.y * 0.16;
    float satinCrest = exp(-ridgePos * ridgePos * 9.5);
    // 丝绸扭转切向加厚感
    float foldThickness = 0.78 + 0.36 / (1.0 + dCurve * dCurve * 2.2);

    // 丝绸内部细微流动丝缕
    float strand = 0.88 + 0.12 * sin(x * 4.5 + dist * 2.2);
    float density = clamp(body * foldThickness * strand, 0.0, 1.0);

    // 丝带内双色过渡 + 缎面高光
    float colorMix = smoothstep(-0.9, 0.9, dist + 0.35 * sin(x * 0.85));
    float3 col = mix(colCore, colEdge, colorMix);
    float3 crestTint = mix(float3(1.0, 0.995, 1.0), mix(colCore, float3(0.88, 0.94, 1.0), 0.55), isDark);
    col = mix(col, crestTint, satinCrest * mix(0.46, 0.34, isDark));

    return float4(col, density);
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / uResolution;
    float aspect = clamp(uResolution.x / max(uResolution.y, 1.0), 0.48, 1.85);
    // y 轴向上为正（顶部 +0.5，底部 -0.5），展宽竖屏水平视窗保证丝带弧度优雅
    float2 p = float2((uv.x - 0.5) * max(aspect, 0.94), 0.5 - uv.y);

    // 1. 干净分明的基底画布：亮色守住通透纯白瓷底（明度高于所有卡片），暗色守住深邃黑曜石底
    float3 lightCanvas = mix(uSurface, float3(0.996, 0.998, 1.0), 0.80);
    float3 darkCanvas  = mix(uSurface, float3(0.022, 0.026, 0.046), 0.56);
    float3 col = mix(lightCanvas, darkCanvas, uIsDark);

    // 2. 顶/中/底三段轻柔氛围光晕（保持同一淡雅浓淡，中下部点缀呼应、留出呼吸隙）
    float2 crownA = float2(0.77 - uTilt.x * 0.04, 0.07 + uTilt.y * 0.02);
    float2 crownB = float2(0.22 - uTilt.x * 0.03, 0.11 + uTilt.y * 0.02);
    float2 midP   = float2(0.84 - uTilt.x * 0.03, 0.48 + uTilt.y * 0.025);
    float2 botPA  = float2(0.18 + uTilt.x * 0.035, 0.86 - uTilt.y * 0.02);
    float2 botPB  = float2(0.82 - uTilt.x * 0.03,  0.91 - uTilt.y * 0.02);
    float2 dA    = (uv - crownA) * float2(1.10, 2.20);
    float2 dB    = (uv - crownB) * float2(1.12, 2.35);
    float2 dMid  = (uv - midP)   * float2(1.18, 2.05);
    float2 dBotA = (uv - botPA)  * float2(1.15, 2.20);
    float2 dBotB = (uv - botPB)  * float2(1.12, 2.25);
    float glowA    = exp(-dot(dA, dA) * 5.8);
    float glowB    = exp(-dot(dB, dB) * 6.8);
    float midGlow  = exp(-dot(dMid, dMid) * 5.6);
    float botGlowA = exp(-dot(dBotA, dBotA) * 5.4);
    float botGlowB = exp(-dot(dBotB, dBotB) * 5.8);

    // 左上角轻微柔化：仅在最角落柔和收一档，保留饱满自然的薄雾衔接
    float2 tlDist = uv * float2(1.90, 2.50);
    float topLeftFade = mix(0.84, 1.0, smoothstep(0.04, 0.72, length(tlDist)));

    // 3. 四条轻盈收窄、带纯底呼吸隙的 3D 丝绸光带（全色相统一极淡薄雾质感）
    // 顶部主丝幕：贴合首页标题与顶部留白区（y ≈ 0.02~0.20），高雅起势
    float4 topSilk = silkRibbon(
        p, 1.05,  0.40, 0.070, 2.45,  0.45,  0.12, 0.135,
        uPrimary, uSecondary, uIsDark
    );
    // 顶部次叠丝带：在顶部右侧至中上交错轻掠，保留第一行卡片周围大片洁净呼吸隙
    float4 crownCross = silkRibbon(
        p, 1.55,  0.29, 0.085, 2.15,  2.55, -0.19, 0.145,
        uTertiary, uPrimary, uIsDark
    );
    // 中段流光薄绸：轻盈穿行在中部卡片缝隙，与顶部柔雾保持同档浓淡
    float4 midSilk = silkRibbon(
        p, 1.30, -0.04, 0.095, 1.95, -0.80,  0.24, 0.165,
        uSecondary, uTertiary, uIsDark
    );
    // 底部余韵轻雾：柔和托住底栏上方与屏幕底部
    float4 lowMist = silkRibbon(
        p, 1.95, -0.36, 0.075, 1.72,  1.45, -0.16, 0.160,
        uPrimary, uSecondary, uIsDark
    );

    // 顶部向下的温和渐隐包络：保持中下部点缀与顶部同档克制可见
    float topToBottom = mix(0.62, 1.0, 1.0 - smoothstep(0.10, 0.90, uv.y));

    if (uIsDark > 0.5) {
        // 暗色模式：深黑曜石底上叠轻柔宝石丝带，全色相统一清透克制
        float3 mistCol = col;
        mistCol += uSecondary * glowA    * 0.15;
        mistCol += uPrimary   * glowB    * 0.100;
        mistCol += uTertiary  * midGlow  * 0.11;
        mistCol += uPrimary   * botGlowA * 0.12;
        mistCol += uSecondary * botGlowB * 0.11;

        mistCol += crownCross.rgb * crownCross.a * 0.23;
        mistCol += topSilk.rgb    * topSilk.a    * 0.30;
        mistCol += midSilk.rgb    * midSilk.a    * 0.24 * topToBottom;
        mistCol += lowMist.rgb    * lowMist.a    * 0.19 * topToBottom;

        float overlap = topSilk.a * crownCross.a;
        mistCol += mix(uSecondary, float3(0.84, 0.94, 1.0), 0.45) * overlap * 0.13;
        mistCol = mistCol / (1.0 + mistCol * 0.28);

        mistCol = mix(mistCol, darkCanvas, smoothstep(0.88, 1.0, uv.y) * 0.18);
        col = mix(darkCanvas, mistCol, topLeftFade);
    } else {
        // 亮色模式：感知亮度归一后的柔雾色轻叠纯白瓷底，
        // 顶、中、底保持统一克制的淡雅丝雾层次。
        float3 mistCol = col;
        mistCol = mix(mistCol, uSecondary, glowA    * 0.115);
        mistCol = mix(mistCol, uPrimary,   glowB    * 0.084);
        mistCol = mix(mistCol, uTertiary,  midGlow  * 0.085);
        mistCol = mix(mistCol, uPrimary,   botGlowA * 0.090);
        mistCol = mix(mistCol, uSecondary, botGlowB * 0.085);

        mistCol = mix(mistCol, crownCross.rgb, crownCross.a * 0.155);
        mistCol = mix(mistCol, topSilk.rgb,    topSilk.a    * 0.215);
        mistCol = mix(mistCol, midSilk.rgb,    midSilk.a    * 0.200 * (0.68 + 0.32 * topToBottom));
        mistCol = mix(mistCol, lowMist.rgb,    lowMist.a    * 0.165);

        // 丝带折脊处轻提一缕纯白珠光，保持轻盈立体感而不增色重
        float crestAir = clamp((topSilk.a + midSilk.a + lowMist.a * 0.7) * 0.45, 0.0, 1.0);
        mistCol = mix(mistCol, float3(1.0, 1.0, 1.0), crestAir * (1.0 - crestAir) * 0.32);
        col = mix(lightCanvas, mistCol, topLeftFade);
    }

    float dither = (hash12(fragCoord) - 0.5) / 255.0;
    col = clamp(col + dither, 0.0, 1.0);

    return half4(half3(col * uOpacity), half(uOpacity));
}
"""
