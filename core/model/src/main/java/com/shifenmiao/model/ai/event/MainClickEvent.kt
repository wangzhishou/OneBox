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

package com.shifenmiao.model.ai.event

data class MainClickEvent(
    val from: MainClickEventFrom = MainClickEventFrom.HOME,
    val type:MainShowType = MainShowType.ROBOT,
)

enum class MainShowType {
    ROBOT,
    AI_SETTING,
    QUICK_DRAWER,
    BUY_COFFEE,
}

enum class MainClickEventFrom(val value: String) {
    HOME("HomeRobotClickEvent"),
    TOP_APP_BAR("TopAppBar"),
    AI_ACTION_MENU("AIActionMenu"),
    AI_START_CHAT("AIStartChat"),
    OCR_TASK_LIST("OcrTaskList"),
    POEM("Poem"),
    ICHING("IChing"),
    AI_DETECT("AiDetect"),
    MARKUP_AI("MarkupAi"),
    ID_PHOTO("IdPhoto"),
    AI_AGENT_CREATE("AiAgentCreate"),
    AI_PROMPT_CREATE("AiPromptCreate"),
    VOICE_STUDIO("VoiceStudio"),
    DECISION_WHEEL("DecisionWheel"),
    WEIQI("Weiqi"),
    BROWSER("Browser"),
}
