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
import androidx.compose.ui.platform.LocalContext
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
        GradientBackgroundStyle.Ethereal -> true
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
                if (style == GradientBackgroundStyle.Ethereal) {
                    shader.setFloatUniform(
                        "uPrimary",
                        primaryColor.red,
                        primaryColor.green,
                        primaryColor.blue,
                    )
                    shader.setFloatUniform(
                        "uSecondary",
                        secondaryColor.red,
                        secondaryColor.green,
                        secondaryColor.blue,
                    )
                    shader.setFloatUniform(
                        "uTertiary",
                        tertiaryColor.red,
                        tertiaryColor.green,
                        tertiaryColor.blue,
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

/**
 * 丝雾（Ethereal）— 3D 跟随主题色的起伏真丝曲面（3D Draped Silk）
 *
 * 读取 MaterialTheme 的 surface / primary / secondary / tertiary，
 * 单次解析求导渲染柔和起伏的 3D 丝绸帷幔 + 各向异性绸面光泽 + 柔雾景深，
 * 中央保留舒朗呼吸感，兼顾立体质感与文字可读性。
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

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / uResolution;
    float aspect = clamp(uResolution.x / max(uResolution.y, 1.0), 0.48, 1.85);
    float2 p = float2((uv.x - 0.5) * max(aspect, 0.88), 0.5 - uv.y);

    // 1. 单次评估 3D 丝绸帷幔高度场并解析求精确法线
    float2 q = p + float2(uTilt.x * 0.09, -uTilt.y * 0.07);

    float sA = q.y * 1.9 + 0.5;
    float uA = q.x * 2.30 - q.y * 1.35 + 0.45 * sin(sA);
    float foldA = sin(uA);
    float cosUA = cos(uA);
    float dfAdx = cosUA * 2.30;
    float dfAdy = cosUA * (-1.35 + 0.855 * cos(sA));

    float sB = q.x * 1.7 - 0.8;
    float uB = q.x * 1.40 + q.y * 2.15 + 0.35 * sin(sB);
    float foldB = cos(uB);
    float negSinUB = -sin(uB);
    float dfBdx = negSinUB * (1.40 + 0.595 * cos(sB));
    float dfBdy = negSinUB * 2.15;

    float uR = q.x * 3.8 - q.y * 2.4 + foldA * 0.85;
    float ripple = sin(uR) * 0.16;
    float dRdu = 0.16 * cos(uR);
    float dRdx = dRdu * (3.8 + 0.85 * dfAdx);
    float dRdy = dRdu * (-2.4 + 0.85 * dfAdy);

    float h = foldA * 0.48 + foldB * 0.34 + ripple;
    float dHx = 0.48 * dfAdx + 0.34 * dfBdx + dRdx;
    float dHy = 0.48 * dfAdy + 0.34 * dfBdy + dRdy;
    float3 N = normalize(float3(-dHx * 0.52, -dHy * 0.52, 1.0));

    // 2. 视线、柔光侧打主光与各向异性真丝切向（拉长绸面反光带）
    float3 V = normalize(float3(-p.x * 0.22 + uTilt.x * 0.28, -p.y * 0.22 + uTilt.y * 0.28, 1.0));
    float3 L = normalize(float3(-0.52 + uTilt.x * 0.42, 0.58 + uTilt.y * 0.36, 0.76));
    float3 H = normalize(L + V);

    // 沿丝绸折痕方向的各向异性高光（Kajiya-Kay 近似）
    float3 T = normalize(cross(N, float3(0.45, 0.89, 0.0)));
    float tdh = dot(T, H);
    float sinTH = sqrt(max(1.0 - tdh * tdh, 0.0001));
    float silkSheen = pow(max(sinTH, 0.0001), 16.0) * max(dot(N, L) * 0.5 + 0.5, 0.0);

    float ndl = clamp((dot(N, L) + 0.65) / 1.65, 0.0, 1.0);
    float ndv = clamp(dot(N, V), 0.0, 1.0);
    float fresnel = pow(max(1.0 - ndv, 0.0001), 2.4);
    float foldAO = smoothstep(-0.95, 0.75, h) * 0.50 + 0.50;

    // 3. 动态主题色混合（浅色下把 M3 Tone 40 主色抬升至清透粉彩，避免折谷偏灰）
    float3 pCol = mix(mix(uPrimary, float3(1.0), 0.50), uPrimary, uIsDark);
    float3 sCol = mix(mix(uSecondary, float3(1.0), 0.46), uSecondary, uIsDark);
    float3 tCol = mix(mix(uTertiary, float3(1.0), 0.44), uTertiary, uIsDark);

    float sweep = smoothstep(-0.75, 0.75, p.x * 0.75 + p.y * 0.55 + h * 0.30);
    float3 silkTint = mix(pCol, sCol, sweep);
    silkTint = mix(silkTint, tCol, smoothstep(0.15, 0.95, fresnel + (0.5 - uv.y) * 0.35) * 0.52);

    // 中央轻微留白呼吸感，四周丝绸层次更丰富
    float edgeRichness = 0.72 + 0.28 * smoothstep(0.12, 0.72, length(p));

    float3 col;
    if (uIsDark > 0.5) {
        float3 baseDark = mix(uSurface, float3(0.03, 0.035, 0.055), 0.38);
        float3 dyedSilk = mix(baseDark, silkTint, 0.28 * edgeRichness);
        // 折皱明暗雕塑 + 真丝柔润光泽
        col = dyedSilk * (0.68 + 0.48 * ndl * foldAO);
        col += mix(silkTint, float3(0.88, 0.92, 0.98), 0.38) * silkSheen * 0.26;
        col += mix(tCol, sCol, 0.5) * fresnel * 0.18;
    } else {
        float3 baseLight = mix(uSurface, float3(0.992, 0.994, 0.998), 0.48);
        // 浅色丝绸：波谷透出清透粉彩主题影，波峰泛起温润珍珠丝光
        float shadeWeight = clamp((1.0 - ndl * foldAO) * 0.52 + 0.16, 0.0, 0.62) * edgeRichness;
        col = mix(baseLight, silkTint, shadeWeight);
        col = mix(col, mix(baseLight, tCol, 0.42), fresnel * 0.38);
        // 珍珠白丝绸反光带
        col = mix(col, float3(1.0, 0.998, 1.0), clamp(silkSheen * 0.58, 0.0, 0.68));
    }

    float dither = (hash12(fragCoord) - 0.5) / 255.0;
    col = clamp(col + dither, 0.0, 1.0);

    return half4(half3(col * uOpacity), half(uOpacity));
}
"""
