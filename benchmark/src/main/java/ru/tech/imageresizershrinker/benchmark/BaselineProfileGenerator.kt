/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.shifenmiao.app.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test

/**
 * 生成 OneBox 的 Startup Profile 与 Baseline Profile：
 * 1. 冷启动进入首屏，若弹出首次启动隐私政策对话框则先点击同意
 * 2. 通过 UIAutomator 定位真实可滚动容器并断言存在，再执行上下/横向滑动覆盖列表热路径
 *
 * 注意：需连接真机或 API 33+ 模拟器执行以下命令产出 baseline-prof.txt / startup-prof.txt 后才会产生实际优化收益：
 *   ./gradlew :app:generateOneboxArm64ReleaseBaselineProfile
 *   ./gradlew :app:generateGoogleArm64ReleaseBaselineProfile
 */
class BaselineProfileGenerator {
    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun startupAndHomeScroll() = baselineProfileRule.collect(
        packageName = "com.shifenmiao.app",
        includeInStartupProfile = true,
        profileBlock = {
            pressHome()
            startActivityAndWait()
            device.waitForIdle()

            // 若为首次安装触发隐私协议弹窗，尝试点击同意/确认按钮进入主界面
            val agreeButton = device.findObject(By.textContains("同意"))
                ?: device.findObject(By.textContains("Agree"))
            if (agreeButton != null && agreeButton.isClickable) {
                agreeButton.click()
                device.waitForIdle()
            }

            // 等待主界面可滚动容器就绪并断言存在，避免在弹窗或异常页盲滑
            val scrollableContainer = device.wait(
                Until.findObject(By.scrollable(true)),
                5_000L
            )
            assertNotNull("Expected a scrollable container on the home screen", scrollableContainer)

            // 留出系统手势边缘，覆盖首页 LazyColumn 上下滑动热路径
            scrollableContainer.setGestureMargin(device.displayWidth / 8)
            repeat(2) {
                scrollableContainer.fling(Direction.DOWN)
                device.waitForIdle()
            }
            repeat(2) {
                scrollableContainer.fling(Direction.UP)
                device.waitForIdle()
            }
        }
    )
}
