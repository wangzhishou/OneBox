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

package com.shifenmiao.model.channel

data class OnDeviceAiCapabilities(
    val isLocalChatSupported: Boolean,
    val isLocalTranslationSupported: Boolean,
    val isLocalAsrSupported: Boolean = false,
    val isLocalModelManagementSupported: Boolean =
        isLocalChatSupported || isLocalTranslationSupported || isLocalAsrSupported,
) {
    companion object {
        fun fromFlavor(
            flavorType: FlavorType = FlavorType.fromName(),
        ): OnDeviceAiCapabilities = when (flavorType) {
            FlavorType.GOOGLE, FlavorType.FOSS -> OnDeviceAiCapabilities(
                isLocalChatSupported = true,
                isLocalTranslationSupported = true,
                isLocalAsrSupported = true,
            )

            else -> OnDeviceAiCapabilities(
                isLocalChatSupported = false,
                isLocalTranslationSupported = false,
                isLocalAsrSupported = false,
                // 国内渠道开放本地模型管理 Tab 管理非聊天模型；端侧聊天受监管限制仍关闭
                isLocalModelManagementSupported = true,
            )
        }
    }
}
