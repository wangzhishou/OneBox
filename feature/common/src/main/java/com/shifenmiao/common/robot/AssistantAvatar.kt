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

package com.shifenmiao.common.robot

import androidx.annotation.StringRes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.utils.appContext
import com.tencent.mmkv.MMKV

/**
 * 助手形象渲染器抽象接口。
 *
 * 将“助手皮肤/角色绘制”与“拖拽物理、气泡插件、App 内/全局悬浮窗宿主”彻底解耦。
 * 以后新增小猫、太空人、像素龙等角色，只需实现本接口并注册到 [AssistantAvatarRegistry]，
 * 无需改动拖拽、甩动反弹、气泡或系统级悬浮窗服务代码。
 */
@Stable
interface AssistantAvatarRenderer {
    /** 角色唯一标识（用于持久化用户选择的皮肤） */
    val id: String

    /** 角色展示名称多语言资源 ID */
    @get:StringRes
    val displayNameRes: Int

    /** 角色当前语言展示名称 */
    val displayName: String
        get() = appContext.getString(displayNameRes)

    /** 渲染角色本体（需响应 [motion] 驱动的待机、行走、招手、跳跃、撞边反弹、充电等状态） */
    @Composable
    fun Render(
        motion: RobotMotion,
        modifier: Modifier,
        colorScheme: ColorScheme,
        poseModifier: ((RobotPose) -> RobotPose)?,
    )
}

/** 默认万宝盒小机器人形象实现 */
object DefaultRobotAvatarRenderer : AssistantAvatarRenderer {
    override val id: String = "onebox_robot_default"
    override val displayNameRes: Int = CoreR.string.avatar_name_robot

    @Composable
    override fun Render(
        motion: RobotMotion,
        modifier: Modifier,
        colorScheme: ColorScheme,
        poseModifier: ((RobotPose) -> RobotPose)?,
    ) {
        ModularRobotCanvas(
            motion = motion,
            modifier = modifier,
            colorScheme = colorScheme,
            poseModifier = poseModifier,
        )
    }
}

/**
 * 全局角色皮肤注册表（支持运行时热切换与 MMKV 持久化，App 内与全局悬浮窗 Service 共用同一套形象）。
 */
object AssistantAvatarRegistry {
    private const val MMKV_ID = "onebox_assistant_prefs"
    private const val KEY_ACTIVE_AVATAR_ID = "active_avatar_id"

    private val renderers = LinkedHashMap<String, AssistantAvatarRenderer>().apply {
        put(DefaultRobotAvatarRenderer.id, DefaultRobotAvatarRenderer)
        put(CatAvatarRenderer.id, CatAvatarRenderer)
    }

    var activeRenderer: AssistantAvatarRenderer by mutableStateOf(loadSavedRenderer())
        private set

    fun register(renderer: AssistantAvatarRenderer) {
        renderers[renderer.id] = renderer
    }

    fun select(id: String): Boolean {
        val target = renderers[id] ?: return false
        activeRenderer = target
        saveRendererId(id)
        return true
    }

    /** 循环切换到下一个已注册角色皮肤（方便快捷按钮或悬浮窗一键换肤） */
    fun cycleNext(): AssistantAvatarRenderer {
        val list = all()
        if (list.size <= 1) return activeRenderer
        val idx = list.indexOfFirst { it.id == activeRenderer.id }
        val next = list[(idx + 1) % list.size]
        activeRenderer = next
        saveRendererId(next.id)
        return next
    }

    fun all(): List<AssistantAvatarRenderer> = renderers.values.toList()

    private fun loadSavedRenderer(): AssistantAvatarRenderer {
        val savedId = runCatching {
            MMKV.mmkvWithID(MMKV_ID).decodeString(KEY_ACTIVE_AVATAR_ID)
        }.getOrNull()
        return if (!savedId.isNullOrBlank()) {
            renderers[savedId] ?: DefaultRobotAvatarRenderer
        } else {
            DefaultRobotAvatarRenderer
        }
    }

    private fun saveRendererId(id: String) {
        runCatching {
            MMKV.mmkvWithID(MMKV_ID).encode(KEY_ACTIVE_AVATAR_ID, id)
        }
    }
}

/** 便捷入口：使用当前激活的 [AssistantAvatarRenderer] 渲染助手 */
@Composable
fun ActiveAssistantAvatar(
    motion: RobotMotion,
    modifier: Modifier = Modifier,
    renderer: AssistantAvatarRenderer = AssistantAvatarRegistry.activeRenderer,
    colorScheme: ColorScheme = MaterialTheme.colorScheme,
    poseModifier: ((RobotPose) -> RobotPose)? = null,
) {
    renderer.Render(
        motion = motion,
        modifier = modifier,
        colorScheme = colorScheme,
        poseModifier = poseModifier,
    )
}
